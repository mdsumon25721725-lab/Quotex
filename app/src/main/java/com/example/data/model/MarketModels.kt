package com.example.data.model

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class AssetCategory(val labelBn: String) {
    CRYPTO("ক্রিপ্টো"),
    COMMODITY_FX("গোল্ড ও FX")
}

data class MarketAsset(
    val symbol: String,
    val displayPair: String,
    val name: String,
    val badgeCode: String,
    val category: AssetCategory,
    val payoutPercent: Int,
    val decimals: Int
)

val SUPPORTED_ASSETS = listOf(
    MarketAsset("BTCUSDT", "BTC/USDT", "Bitcoin", "₿", AssetCategory.CRYPTO, 88, 2),
    MarketAsset("ETHUSDT", "ETH/USDT", "Ethereum", "Ξ", AssetCategory.CRYPTO, 86, 2),
    MarketAsset("SOLUSDT", "SOL/USDT", "Solana", "◎", AssetCategory.CRYPTO, 84, 2),
    MarketAsset("PAXGUSDT", "GOLD/USD", "Gold Spot (PAXG)", "Au", AssetCategory.COMMODITY_FX, 89, 2),
    MarketAsset("EURUSDT", "EUR/USD*", "Euro / USDT", "€", AssetCategory.COMMODITY_FX, 90, 4),
    MarketAsset("BNBUSDT", "BNB/USDT", "BNB", "B", AssetCategory.CRYPTO, 83, 2),
    MarketAsset("XRPUSDT", "XRP/USDT", "XRP", "X", AssetCategory.CRYPTO, 82, 4),
    MarketAsset("DOGEUSDT", "DOGE/USDT", "Dogecoin", "Ð", AssetCategory.CRYPTO, 80, 5),
    MarketAsset("ADAUSDT", "ADA/USDT", "Cardano", "₳", AssetCategory.CRYPTO, 81, 4)
)

enum class Timeframe(val apiValue: String, val label: String, val durationMs: Long) {
    M1("1m", "1m", 60_000L),
    M5("5m", "5m", 300_000L),
    M15("15m", "15m", 900_000L),
    H1("1h", "1h", 3_600_000L)
}

enum class TradeDurationOption(val seconds: Int, val label: String) {
    S30(30, "30s"),
    M1(60, "1m"),
    M2(120, "2m"),
    M5(300, "5m")
}

enum class ChartMode { CANDLES, AREA }

enum class ConnectionMode { CONNECTING, LIVE_WS, LIVE_REST, ERROR }

enum class TradeDirection(val labelBn: String, val shortCode: String) {
    UP("উপরে", "CALL"),
    DOWN("নিচে", "PUT")
}

data class Candle(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closeTimeMs: Long,
    val isClosed: Boolean = true
) {
    val isBullish: Boolean get() = close >= open
}

data class AssetTicker(
    val symbol: String,
    val lastPrice: Double,
    val changePercent24h: Double,
    val high24h: Double,
    val low24h: Double,
    val quoteVolume24h: Double
)

enum class SignalVerdict(val labelBn: String, val shortBn: String, val scoreRange: Int) {
    STRONG_UP("শক্তিশালী আপ (CALL)", "▲ শক্তিশালী আপ", 2),
    UP("আপ সম্ভাবনা (CALL)", "▲ আপ", 1),
    NEUTRAL("নিরপেক্ষ / অপেক্ষা", "◆ অপেক্ষা", 0),
    DOWN("ডাউন সম্ভাবনা (PUT)", "▼ ডাউন", -1),
    STRONG_DOWN("শক্তিশালী ডাউন (PUT)", "▼ শক্তিশালী ডাউন", -2)
}

enum class IndicatorBias(val labelBn: String) {
    BULLISH("আপ"),
    NEUTRAL("নিরপেক্ষ"),
    BEARISH("ডাউন")
}

data class IndicatorReading(
    val name: String,
    val valueText: String,
    val statusTextBn: String,
    val bias: IndicatorBias,
    val normalizedGauge: Float // 0f = bearish extreme, 0.5f = neutral, 1f = bullish extreme
)

data class CandlePattern(
    val nameEn: String,
    val nameBn: String,
    val descriptionBn: String,
    val bias: IndicatorBias,
    val candleCount: Int
)

data class MarketAnalysis(
    val verdict: SignalVerdict,
    val confidencePercent: Int,
    val sentimentScore: Float, // -1f (strong down) to +1f (strong up)
    val upVotes: Int,
    val neutralVotes: Int,
    val downVotes: Int,
    val summaryBn: String,
    val ema9Series: List<Double?>,
    val ema21Series: List<Double?>,
    val bbUpperSeries: List<Double?>,
    val bbMiddleSeries: List<Double?>,
    val bbLowerSeries: List<Double?>,
    val rsi14Series: List<Double?>,
    val currentRsi: Double?,
    val currentMacd: Double?,
    val currentMacdSignal: Double?,
    val macdHistogramSeries: List<Double>,
    val currentStochK: Double?,
    val currentStochD: Double?,
    val supportLevel: Double?,
    val resistanceLevel: Double?,
    val indicators: List<IndicatorReading>,
    val patterns: List<CandlePattern>,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ScannerItem(
    val asset: MarketAsset,
    val price: Double,
    val changePercent24h: Double,
    val verdict: SignalVerdict,
    val confidencePercent: Int,
    val rsi: Double?
)

object FormatUtils {
    private val usdFormat = DecimalFormat("#,##0.00")
    private val timeSecFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val timeMinFmt = SimpleDateFormat("HH:mm", Locale.US)
    private val dateTimeFmt = SimpleDateFormat("dd MMM, HH:mm:ss", Locale.US)

    fun formatPrice(price: Double, decimals: Int): String {
        val pattern = if (decimals <= 0) "#,##0" else "#,##0.${"0".repeat(decimals)}"
        return DecimalFormat(pattern).format(price)
    }

    fun formatCurrency(amount: Double): String {
        val sign = if (amount < 0) "-" else ""
        return "$sign$${usdFormat.format(abs(amount))}"
    }

    fun formatSignedCurrency(amount: Double): String {
        val sign = if (amount > 0) "+" else if (amount < 0) "-" else ""
        return "$sign$${usdFormat.format(abs(amount))}"
    }

    fun formatSignedPercent(pct: Double): String {
        val sign = if (pct > 0) "+" else ""
        return String.format(Locale.US, "%s%.2f%%", sign, pct)
    }

    fun formatTimeMin(ms: Long): String = timeMinFmt.format(Date(ms))
    fun formatTimeSec(ms: Long): String = timeSecFmt.format(Date(ms))
    fun formatDateTime(ms: Long): String = dateTimeFmt.format(Date(ms))

    fun formatCountdown(remainingMs: Long): String {
        val totalSeconds = (remainingMs.coerceAtLeast(0L) / 1000L)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun formatVolume(vol: Double): String = when {
        vol >= 1_000_000_000 -> String.format(Locale.US, "%.2fB", vol / 1_000_000_000)
        vol >= 1_000_000 -> String.format(Locale.US, "%.2fM", vol / 1_000_000)
        vol >= 1_000 -> String.format(Locale.US, "%.1fK", vol / 1_000)
        else -> String.format(Locale.US, "%.1f", vol)
    }
}
