package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ChartMode
import com.example.data.model.ConnectionMode
import com.example.data.model.FormatUtils
import com.example.data.model.MarketAsset
import com.example.data.model.SignalVerdict
import com.example.data.model.Timeframe
import com.example.data.model.TradeDirection
import com.example.data.model.TradeDurationOption
import com.example.ui.TerminalUiState
import com.example.ui.components.ActiveTradesStrip
import com.example.ui.components.AssetPickerSheet
import com.example.ui.components.LiveCandlestickChart
import com.example.ui.components.MiniRsiPane
import com.example.ui.components.TradeExecutionDock
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.BearRed
import com.example.ui.theme.BearRedContainer
import com.example.ui.theme.BullGreen
import com.example.ui.theme.BullGreenContainer
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NumericPriceStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TradeTerminalScreen(
    state: TerminalUiState,
    onSelectAsset: (MarketAsset) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onSelectDuration: (TradeDurationOption) -> Unit,
    onAdjustStake: (Double) -> Unit,
    onSetStake: (Double) -> Unit,
    onToggleEma: () -> Unit,
    onToggleBollinger: () -> Unit,
    onToggleSrLevels: () -> Unit,
    onToggleRsiPane: () -> Unit,
    onToggleChartMode: () -> Unit,
    onTradeUp: () -> Unit,
    onTradeDown: () -> Unit,
    onRetry: () -> Unit,
    onRefillBalance: () -> Unit,
    onOpenAnalysis: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAssetSheet by remember { mutableStateOf(false) }
    var showBalanceDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // 1. Top Terminal Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Asset Selector Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAssetSheet = true }
                    .testTag("asset_selector_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ElectricBlueContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.selectedAsset.badgeCode,
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricCyan
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.selectedAsset.displayPair,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${state.selectedAsset.payoutPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                        }
                        val ticker = state.currentTicker
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (state.livePrice > 0.0) FormatUtils.formatPrice(state.livePrice, state.selectedAsset.decimals) else "--",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (state.livePrice >= state.previousPrice) BullGreen else BearRed
                            )
                            if (ticker != null) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = FormatUtils.formatSignedPercent(ticker.changePercent24h),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ticker.changePercent24h >= 0) BullGreen else BearRed
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = "অ্যাসেট পরিবর্তন করুন",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // Demo Balance Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AmberGoldContainer,
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showBalanceDialog = true }
                    .testTag("demo_balance_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = "ডেমো ব্যালেন্স",
                        tint = AmberGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "ডেমো",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = AmberGold
                        )
                        Text(
                            text = FormatUtils.formatCurrency(state.demoBalance),
                            style = NumericPriceStyle.copy(fontSize = 13.sp),
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // 2. Live Signal + Connection Bar
        val analysis = state.analysis
        val signalColor = when (analysis?.verdict) {
            SignalVerdict.STRONG_UP, SignalVerdict.UP -> BullGreen
            SignalVerdict.STRONG_DOWN, SignalVerdict.DOWN -> BearRed
            else -> AmberGold
        }
        val signalBg = when (analysis?.verdict) {
            SignalVerdict.STRONG_UP, SignalVerdict.UP -> BullGreenContainer
            SignalVerdict.STRONG_DOWN, SignalVerdict.DOWN -> BearRedContainer
            else -> ObsidianSurface
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = signalBg,
                border = BorderStroke(1.dp, signalColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenAnalysis() }
                    .testTag("signal_summary_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            text = analysis?.verdict?.shortBn ?: "বিশ্লেষণ হচ্ছে…",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                            color = signalColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (analysis != null) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${analysis.confidencePercent}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = signalColor
                            )
                            analysis.currentRsi?.let { rsi ->
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "RSI ${String.format(java.util.Locale.US, "%.0f", rsi)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = "বিস্তারিত বিশ্লেষণ",
                        tint = signalColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Live connection indicator badge
            ConnectionStatusBadge(state.connectionMode)
        }

        Spacer(Modifier.height(6.dp))

        // 3. Timeframes & Indicator Overlays Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Timeframe.entries.forEach { tf ->
                val selected = tf == state.selectedTimeframe
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) ElectricBlueContainer else ObsidianSurface,
                    border = BorderStroke(1.dp, if (selected) ElectricCyan.copy(alpha = 0.7f) else ObsidianBorder.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectTimeframe(tf) }
                        .testTag("tf_${tf.apiValue}")
                ) {
                    Text(
                        text = tf.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) ElectricCyan else TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Chart Type Toggle
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.6f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleChartMode() }
                    .testTag("chart_mode_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (state.overlays.chartMode == ChartMode.CANDLES) Icons.Filled.CandlestickChart else Icons.Filled.ShowChart,
                        contentDescription = "চার্ট স্টাইল পরিবর্তন",
                        tint = ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (state.overlays.chartMode == ChartMode.CANDLES) "ক্যান্ডেল" else "লাইন",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }

            OverlayChip("EMA", state.overlays.showEma, onToggleEma, "toggle_ema")
            OverlayChip("BB", state.overlays.showBollinger, onToggleBollinger, "toggle_bb")
            OverlayChip("S/R", state.overlays.showSrLevels, onToggleSrLevels, "toggle_sr")
            OverlayChip("RSI", state.overlays.showRsiPane, onToggleRsiPane, "toggle_rsi")
        }

        Spacer(Modifier.height(6.dp))

        // 4. Main Interactive Chart Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        ) {
            when {
                state.isLoadingChart && state.candles.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0C1018)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = ElectricCyan, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "রিয়েল মার্কেট ডেটা আসছে…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
                state.errorMessage != null && state.candles.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WifiOff,
                                contentDescription = null,
                                tint = BearRed,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlueContainer),
                                modifier = Modifier.testTag("retry_connection_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.retry), color = ElectricCyan)
                            }
                        }
                    }
                }
                else -> {
                    LiveCandlestickChart(
                        candles = state.candles,
                        analysis = state.analysis,
                        overlays = state.overlays,
                        decimals = state.selectedAsset.decimals,
                        candleCloseRemainingMs = state.candleCloseRemainingMs,
                        activeTrades = state.activeTradesForAsset,
                        nowMs = state.nowMs,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // 5. Mini RSI Pane
        AnimatedVisibility(
            visible = state.overlays.showRsiPane && state.analysis != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            MiniRsiPane(
                rsiSeries = state.analysis?.rsi14Series.orEmpty(),
                currentRsi = state.analysis?.currentRsi,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // 6. Active Trades Strip (if running)
        if (state.activeTrades.isNotEmpty()) {
            ActiveTradesStrip(
                trades = state.activeTrades,
                currentSymbol = state.selectedAsset.symbol,
                livePrice = state.livePrice,
                nowMs = state.nowMs,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        } else {
            Spacer(Modifier.height(4.dp))
        }

        // 7. Bottom Quotex-Style Execution Dock
        TradeExecutionDock(
            selectedDuration = state.selectedDuration,
            stakeAmount = state.stakeAmount,
            payoutPercent = state.selectedAsset.payoutPercent,
            onSelectDuration = onSelectDuration,
            onAdjustStake = onAdjustStake,
            onSetStake = onSetStake,
            onTradeUp = onTradeUp,
            onTradeDown = onTradeDown
        )
    }

    if (showAssetSheet) {
        AssetPickerSheet(
            selectedAsset = state.selectedAsset,
            tickers = state.tickers,
            onSelectAsset = onSelectAsset,
            onDismiss = { showAssetSheet = false }
        )
    }

    if (showBalanceDialog) {
        AlertDialog(
            onDismissRequest = { showBalanceDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(stringResource(R.string.demo_account)) },
            text = {
                Column {
                    Text(
                        text = "বর্তমান ডেমো ব্যালেন্স: ${FormatUtils.formatCurrency(state.demoBalance)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = AmberGold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "এটি সম্পূর্ণ অনুশীলন ও বিশ্লেষণমূলক ডেমো সিমুলেটর। এখানে কোনো প্রকৃত টাকা জমা বা তোলা হয় না।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBalanceDialog = false }) {
                    Text(stringResource(R.string.cancel), color = TextSecondary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRefillBalance()
                        showBalanceDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BullGreen, contentColor = ObsidianBg)
                ) {
                    Text(stringResource(R.string.refill_demo))
                }
            }
        )
    }
}

@Composable
private fun OverlayChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) ElectricBlueContainer else ObsidianSurface,
        border = BorderStroke(
            1.dp,
            if (active) ElectricCyan.copy(alpha = 0.65f) else ObsidianBorder.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (active) ElectricCyan else TextMuted,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ConnectionStatusBadge(mode: ConnectionMode) {
    val (color, label) = when (mode) {
        ConnectionMode.LIVE_WS -> BullGreen to stringResource(R.string.status_live_ws)
        ConnectionMode.LIVE_REST -> ElectricCyan to stringResource(R.string.status_rest_live)
        ConnectionMode.CONNECTING -> AmberGold to stringResource(R.string.status_connecting)
        ConnectionMode.ERROR -> BearRed to stringResource(R.string.status_offline)
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}
