package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.analysis.TechnicalAnalysisEngine
import com.example.data.local.TradeEntity
import com.example.data.local.TradeRepository
import com.example.data.model.AssetTicker
import com.example.data.model.ChartMode
import com.example.data.model.Candle
import com.example.data.model.ConnectionMode
import com.example.data.model.FormatUtils
import com.example.data.model.MarketAnalysis
import com.example.data.model.MarketAsset
import com.example.data.model.SUPPORTED_ASSETS
import com.example.data.model.ScannerItem
import com.example.data.model.Timeframe
import com.example.data.model.TradeDirection
import com.example.data.model.TradeDurationOption
import com.example.data.remote.BinanceMarketClient
import com.example.data.remote.WsStreamEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

data class ChartOverlays(
    val showEma: Boolean = true,
    val showBollinger: Boolean = false,
    val showSrLevels: Boolean = true,
    val showRsiPane: Boolean = true,
    val chartMode: ChartMode = ChartMode.CANDLES
)

data class TradeToast(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val isPositive: Boolean
)

data class TerminalUiState(
    val selectedAsset: MarketAsset = SUPPORTED_ASSETS.first(),
    val selectedTimeframe: Timeframe = Timeframe.M1,
    val selectedDuration: TradeDurationOption = TradeDurationOption.M1,
    val stakeAmount: Double = 50.0,
    val candles: List<Candle> = emptyList(),
    val livePrice: Double = 0.0,
    val previousPrice: Double = 0.0,
    val candleCloseRemainingMs: Long = 0L,
    val connectionMode: ConnectionMode = ConnectionMode.CONNECTING,
    val errorMessage: String? = null,
    val isLoadingChart: Boolean = true,
    val analysis: MarketAnalysis? = null,
    val overlays: ChartOverlays = ChartOverlays(),
    val tickers: Map<String, AssetTicker> = emptyMap(),
    val scannerItems: List<ScannerItem> = emptyList(),
    val isScanningMarket: Boolean = false,
    val allTrades: List<TradeEntity> = emptyList(),
    val demoBalance: Double = TradeRepository.INITIAL_DEMO_BALANCE,
    val nowMs: Long = System.currentTimeMillis(),
    val toast: TradeToast? = null,
    val activeTab: Int = 0
) {
    val activeTradesForAsset: List<TradeEntity>
        get() = allTrades.filter { it.status == "ACTIVE" && it.symbol == selectedAsset.symbol }

    val activeTrades: List<TradeEntity>
        get() = allTrades.filter { it.status == "ACTIVE" }

    val currentTicker: AssetTicker?
        get() = tickers[selectedAsset.symbol]
}

class TerminalViewModel(
    private val marketClient: BinanceMarketClient,
    private val tradeRepository: TradeRepository
) : ViewModel() {

    companion object {
        private const val TAG = "TerminalViewModel"
        private const val MAX_CANDLES = 150
    }

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var restFallbackJob: Job? = null
    private var wsReconnectAttempt = 0
    private var lastScannerRunMs = 0L

    init {
        observeTrades()
        startClockAndSettlementLoop()
        startTickerPolling()
        connectMarketFeed(_uiState.value.selectedAsset, _uiState.value.selectedTimeframe)
        refreshMarketScanner()
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(activeTab = index) }
        if (index == 2 && System.currentTimeMillis() - lastScannerRunMs > 20_000L) {
            refreshMarketScanner()
        }
    }

    fun selectAsset(asset: MarketAsset) {
        if (asset.symbol == _uiState.value.selectedAsset.symbol) return
        _uiState.update {
            it.copy(
                selectedAsset = asset,
                candles = emptyList(),
                livePrice = it.tickers[asset.symbol]?.lastPrice ?: 0.0,
                previousPrice = it.tickers[asset.symbol]?.lastPrice ?: 0.0,
                isLoadingChart = true,
                errorMessage = null,
                analysis = null
            )
        }
        connectMarketFeed(asset, _uiState.value.selectedTimeframe)
    }

    fun selectTimeframe(timeframe: Timeframe) {
        if (timeframe == _uiState.value.selectedTimeframe) return
        _uiState.update {
            it.copy(
                selectedTimeframe = timeframe,
                candles = emptyList(),
                isLoadingChart = true,
                errorMessage = null,
                analysis = null
            )
        }
        connectMarketFeed(_uiState.value.selectedAsset, timeframe)
    }

    fun selectDuration(duration: TradeDurationOption) {
        _uiState.update { it.copy(selectedDuration = duration) }
    }

    fun adjustStake(delta: Double) {
        _uiState.update { state ->
            val next = (state.stakeAmount + delta).coerceIn(5.0, 5000.0)
            state.copy(stakeAmount = next)
        }
    }

    fun setStake(amount: Double) {
        _uiState.update { it.copy(stakeAmount = amount.coerceIn(5.0, 5000.0)) }
    }

    fun toggleEma() = _uiState.update { it.copy(overlays = it.overlays.copy(showEma = !it.overlays.showEma)) }
    fun toggleBollinger() = _uiState.update { it.copy(overlays = it.overlays.copy(showBollinger = !it.overlays.showBollinger)) }
    fun toggleSrLevels() = _uiState.update { it.copy(overlays = it.overlays.copy(showSrLevels = !it.overlays.showSrLevels)) }
    fun toggleRsiPane() = _uiState.update { it.copy(overlays = it.overlays.copy(showRsiPane = !it.overlays.showRsiPane)) }
    fun toggleChartMode() = _uiState.update {
        val next = if (it.overlays.chartMode == ChartMode.CANDLES) ChartMode.AREA else ChartMode.CANDLES
        it.copy(overlays = it.overlays.copy(chartMode = next))
    }

    fun retryConnection() {
        connectMarketFeed(_uiState.value.selectedAsset, _uiState.value.selectedTimeframe)
        refreshMarketScanner()
    }

    fun dismissToast() {
        _uiState.update { it.copy(toast = null) }
    }

    fun placeDemoTrade(direction: TradeDirection) {
        val state = _uiState.value
        val price = state.livePrice
        if (price <= 0.0) {
            showToast("লাইভ মার্কেট প্রাইস লোড হচ্ছে, একটু অপেক্ষা করুন।", false)
            return
        }
        if (state.stakeAmount > state.demoBalance) {
            showToast("পর্যাপ্ত ডেমো ব্যালেন্স নেই! রিফিল করুন।", false)
            return
        }

        val now = System.currentTimeMillis()
        val expiresAt = now + state.selectedDuration.seconds * 1000L
        val entity = TradeEntity(
            symbol = state.selectedAsset.symbol,
            displayPair = state.selectedAsset.displayPair,
            direction = direction.name,
            stakeAmount = state.stakeAmount,
            payoutPercent = state.selectedAsset.payoutPercent,
            entryPrice = price,
            decimals = state.selectedAsset.decimals,
            openedAtMs = now,
            expiresAtMs = expiresAt,
            status = "ACTIVE",
            profitLoss = 0.0,
            signalAtEntry = state.analysis?.verdict?.name ?: "NEUTRAL"
        )
        viewModelScope.launch {
            tradeRepository.openTrade(entity)
            val arrow = if (direction == TradeDirection.UP) "▲ উপরে" else "▼ নিচে"
            showToast(
                "${state.selectedAsset.displayPair} $arrow @ ${FormatUtils.formatPrice(price, state.selectedAsset.decimals)}",
                direction == TradeDirection.UP
            )
        }
    }

    fun refillDemoBalance() {
        val current = _uiState.value.demoBalance
        tradeRepository.addRefillToReachMinimum(current)
        recomputeBalance(_uiState.value.allTrades)
        showToast("ডেমো ব্যালেন্স $10,000.00-এ রিফিল করা হয়েছে!", true)
    }

    fun resetAllDemoData() {
        viewModelScope.launch {
            tradeRepository.resetAll()
            _uiState.update { it.copy(demoBalance = TradeRepository.INITIAL_DEMO_BALANCE) }
            showToast("সব ডেমো ট্রেড রিসেট করা হয়েছে।", true)
        }
    }

    private fun showToast(message: String, isPositive: Boolean) {
        _uiState.update { it.copy(toast = TradeToast(message = message, isPositive = isPositive)) }
    }

    private fun observeTrades() {
        viewModelScope.launch {
            tradeRepository.allTrades.collect { trades ->
                recomputeBalance(trades)
            }
        }
    }

    private fun recomputeBalance(trades: List<TradeEntity>) {
        val settledPnl = trades.filter { it.status != "ACTIVE" }.sumOf { it.profitLoss }
        val activeLocked = trades.filter { it.status == "ACTIVE" }.sumOf { it.stakeAmount }
        val bonus = tradeRepository.getTopUpBonus()
        val balance = (TradeRepository.INITIAL_DEMO_BALANCE + bonus + settledPnl - activeLocked)
            .coerceAtLeast(0.0)
        _uiState.update { it.copy(allTrades = trades, demoBalance = balance) }
    }

    private fun startClockAndSettlementLoop() {
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val state = _uiState.value
                val lastCloseMs = state.candles.lastOrNull()?.closeTimeMs ?: 0L
                val remainingCandleMs = if (lastCloseMs > now) lastCloseMs - now else 0L

                _uiState.update {
                    it.copy(nowMs = now, candleCloseRemainingMs = remainingCandleMs)
                }

                // Settle expired active demo trades against live real price
                val expired = state.allTrades.filter { it.status == "ACTIVE" && now >= it.expiresAtMs }
                for (trade in expired) {
                    val closePrice = if (trade.symbol == state.selectedAsset.symbol && state.livePrice > 0.0) {
                        state.livePrice
                    } else {
                        state.tickers[trade.symbol]?.lastPrice ?: trade.entryPrice
                    }
                    val priceDiff = closePrice - trade.entryPrice
                    val isDraw = abs(priceDiff) < 1e-10
                    val isWin = when {
                        isDraw -> false
                        trade.direction == TradeDirection.UP.name -> closePrice > trade.entryPrice
                        else -> closePrice < trade.entryPrice
                    }
                    val status = when {
                        isDraw -> "DRAW"
                        isWin -> "WIN"
                        else -> "LOSS"
                    }
                    val pnl = when (status) {
                        "WIN" -> trade.stakeAmount * (trade.payoutPercent / 100.0)
                        "LOSS" -> -trade.stakeAmount
                        else -> 0.0
                    }
                    tradeRepository.settleTrade(
                        trade.copy(
                            closePrice = closePrice,
                            status = status,
                            profitLoss = pnl
                        )
                    )
                    val msg = when (status) {
                        "WIN" -> "WIN! ${trade.displayPair} ${FormatUtils.formatSignedCurrency(pnl)}"
                        "LOSS" -> "LOSS! ${trade.displayPair} ${FormatUtils.formatSignedCurrency(pnl)}"
                        else -> "DRAW! ${trade.displayPair} $0.00"
                    }
                    showToast(msg, status == "WIN")
                }

                delay(500L)
            }
        }
    }

    private fun startTickerPolling() {
        viewModelScope.launch {
            while (true) {
                marketClient.fetchTickers().onSuccess { map ->
                    _uiState.update { it.copy(tickers = map) }
                }.onFailure { err ->
                    Log.w(TAG, "Ticker fetch failed: ${err.message}")
                }
                delay(10_000L)
            }
        }
    }

    fun refreshMarketScanner() {
        if (_uiState.value.isScanningMarket) return
        lastScannerRunMs = System.currentTimeMillis()
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningMarket = true) }
            try {
                val tickers = _uiState.value.tickers.ifEmpty {
                    marketClient.fetchTickers().getOrDefault(emptyMap())
                }
                val results = mutableListOf<ScannerItem>()
                for (asset in SUPPORTED_ASSETS) {
                    val klines = marketClient.fetchKlines(asset.symbol, Timeframe.M1, limit = 60)
                    val candles = klines.getOrNull() ?: continue
                    val analysis = TechnicalAnalysisEngine.analyze(candles, asset.decimals)
                    val ticker = tickers[asset.symbol]
                    results.add(
                        ScannerItem(
                            asset = asset,
                            price = candles.lastOrNull()?.close ?: ticker?.lastPrice ?: 0.0,
                            changePercent24h = ticker?.changePercent24h ?: 0.0,
                            verdict = analysis.verdict,
                            confidencePercent = analysis.confidencePercent,
                            rsi = analysis.currentRsi
                        )
                    )
                }
                if (results.isNotEmpty()) {
                    _uiState.update { it.copy(scannerItems = results) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Scanner failed: ${e.message}")
            } finally {
                _uiState.update { it.copy(isScanningMarket = false) }
            }
        }
    }

    private fun connectMarketFeed(asset: MarketAsset, timeframe: Timeframe) {
        streamJob?.cancel()
        restFallbackJob?.cancel()
        wsReconnectAttempt = 0

        streamJob = viewModelScope.launch {
            _uiState.update { it.copy(connectionMode = ConnectionMode.CONNECTING, errorMessage = null) }

            // 1. Load initial real historical klines via REST
            val initial = marketClient.fetchKlines(asset.symbol, timeframe, limit = 120)
            initial.onSuccess { candles ->
                applyCandleSnapshot(asset, candles)
            }.onFailure { err ->
                Log.w(TAG, "Initial kline load failed: ${err.message}")
                _uiState.update {
                    it.copy(
                        isLoadingChart = false,
                        connectionMode = ConnectionMode.ERROR,
                        errorMessage = "রিয়েল মার্কেট ডেটা লোড করা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।"
                    )
                }
            }

            // 2. Connect real-time WebSocket stream with automatic failover + REST fallback
            while (true) {
                var gotDisconnect = false
                marketClient.streamKline(asset.symbol, timeframe, wsReconnectAttempt).collect { event ->
                    when (event) {
                        is WsStreamEvent.Connected -> {
                            wsReconnectAttempt = 0
                            restFallbackJob?.cancel()
                            _uiState.update { it.copy(connectionMode = ConnectionMode.LIVE_WS, errorMessage = null) }
                        }
                        is WsStreamEvent.CandleUpdate -> {
                            applyLiveCandle(asset, event.candle)
                        }
                        is WsStreamEvent.Disconnected -> {
                            gotDisconnect = true
                            startRestPollingFallback(asset, timeframe)
                        }
                    }
                    if (gotDisconnect) {
                        return@collect
                    }
                }
                wsReconnectAttempt++
                delay(minOf(3000L * wsReconnectAttempt, 12_000L))
            }
        }
    }

    private fun startRestPollingFallback(asset: MarketAsset, timeframe: Timeframe) {
        if (restFallbackJob?.isActive == true) return
        restFallbackJob = viewModelScope.launch {
            while (true) {
                val res = marketClient.fetchKlines(asset.symbol, timeframe, limit = 120)
                res.onSuccess { candles ->
                    applyCandleSnapshot(asset, candles)
                    if (_uiState.value.connectionMode != ConnectionMode.LIVE_WS) {
                        _uiState.update { it.copy(connectionMode = ConnectionMode.LIVE_REST, errorMessage = null) }
                    }
                }.onFailure {
                    if (_uiState.value.candles.isEmpty()) {
                        _uiState.update { it.copy(connectionMode = ConnectionMode.ERROR) }
                    }
                }
                delay(3_000L)
            }
        }
    }

    private fun applyCandleSnapshot(asset: MarketAsset, candles: List<Candle>) {
        if (candles.isEmpty()) return
        val analysis = TechnicalAnalysisEngine.analyze(candles, asset.decimals)
        val latestPrice = candles.last().close
        _uiState.update { state ->
            if (state.selectedAsset.symbol != asset.symbol) return@update state
            state.copy(
                candles = candles.takeLast(MAX_CANDLES),
                previousPrice = if (state.livePrice > 0.0) state.livePrice else latestPrice,
                livePrice = latestPrice,
                isLoadingChart = false,
                errorMessage = null,
                analysis = analysis
            )
        }
    }

    private fun applyLiveCandle(asset: MarketAsset, live: Candle) {
        _uiState.update { state ->
            if (state.selectedAsset.symbol != asset.symbol) return@update state
            val list = state.candles.toMutableList()
            if (list.isEmpty()) {
                list.add(live)
            } else {
                val last = list.last()
                if (live.openTimeMs == last.openTimeMs) {
                    list[list.lastIndex] = live
                } else if (live.openTimeMs > last.openTimeMs) {
                    list[list.lastIndex] = last.copy(isClosed = true)
                    list.add(live)
                    if (list.size > MAX_CANDLES) {
                        list.removeAt(0)
                    }
                } else {
                    return@update state
                }
            }
            val analysis = TechnicalAnalysisEngine.analyze(list, asset.decimals)
            state.copy(
                candles = list,
                previousPrice = if (state.livePrice > 0.0) state.livePrice else live.close,
                livePrice = live.close,
                isLoadingChart = false,
                connectionMode = ConnectionMode.LIVE_WS,
                analysis = analysis
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        streamJob?.cancel()
        restFallbackJob?.cancel()
    }

    class Factory(
        private val marketClient: BinanceMarketClient,
        private val tradeRepository: TradeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TerminalViewModel(marketClient, tradeRepository) as T
        }
    }
}
