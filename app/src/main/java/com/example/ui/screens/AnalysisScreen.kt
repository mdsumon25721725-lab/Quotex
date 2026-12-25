package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FormatUtils
import com.example.data.model.IndicatorBias
import com.example.data.model.IndicatorReading
import com.example.data.model.MarketAsset
import com.example.data.model.ScannerItem
import com.example.data.model.SignalVerdict
import com.example.ui.TerminalUiState
import com.example.ui.components.MacdHistogramMini
import com.example.ui.components.MiniCandlePatternIcon
import com.example.ui.components.SentimentGauge
import com.example.ui.components.SignalVoteBar
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullGreen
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
fun AnalysisScreen(
    state: TerminalUiState,
    onRefreshScanner: () -> Unit,
    onSelectAssetForTrade: (MarketAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    val analysis = state.analysis

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${state.selectedAsset.displayPair} (${state.selectedTimeframe.label})",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.signal_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (state.livePrice > 0.0) {
                    Text(
                        text = FormatUtils.formatPrice(state.livePrice, state.selectedAsset.decimals),
                        style = NumericPriceStyle,
                        color = if (state.livePrice >= state.previousPrice) BullGreen else BearRed
                    )
                }
            }
        }

        // Main Sentiment Gauge Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (analysis == null) {
                        CircularProgressIndicator(color = ElectricCyan, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("রিয়েল-টাইম বিশ্লেষণ তৈরি হচ্ছে…", color = TextSecondary)
                    } else {
                        SentimentGauge(
                            sentimentScore = analysis.sentimentScore,
                            verdictLabel = analysis.verdict.labelBn,
                            confidencePercent = analysis.confidencePercent
                        )
                        Spacer(Modifier.height(14.dp))
                        SignalVoteBar(
                            upVotes = analysis.upVotes,
                            neutralVotes = analysis.neutralVotes,
                            downVotes = analysis.downVotes
                        )
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianSurfaceHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = analysis.summaryBn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Support & Resistance levels
        if (analysis?.supportLevel != null && analysis.resistanceLevel != null) {
            item {
                val sup = analysis.supportLevel
                val res = analysis.resistanceLevel
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.support_resistance),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LevelBox(
                                label = "সাপোর্ট (S)",
                                price = FormatUtils.formatPrice(sup, state.selectedAsset.decimals),
                                color = BullGreen,
                                modifier = Modifier.weight(1f)
                            )
                            LevelBox(
                                label = "রেজিস্ট্যান্স (R)",
                                price = FormatUtils.formatPrice(res, state.selectedAsset.decimals),
                                color = BearRed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Technical Indicators Breakdown
        if (analysis != null && analysis.indicators.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.technical_indicators),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(analysis.indicators) { indicator ->
                IndicatorCard(
                    indicator = indicator,
                    histogram = if (indicator.name.startsWith("MACD")) analysis.macdHistogramSeries else null
                )
            }
        }

        // Candlestick Patterns
        item {
            Text(
                text = stringResource(R.string.candlestick_patterns),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (analysis == null || analysis.patterns.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "সর্বশেষ বন্ধ হওয়া ক্যান্ডেলে বড় কোনো রিভার্সাল প্যাটার্ন শনাক্ত হয়নি।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(analysis.patterns) { pat ->
                val accent = when (pat.bias) {
                    IndicatorBias.BULLISH -> BullGreen
                    IndicatorBias.BEARISH -> BearRed
                    IndicatorBias.NEUTRAL -> AmberGold
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniCandlePatternIcon(pat.bias)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(pat.nameBn, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(pat.bias.labelBn, style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(pat.descriptionBn, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }

        // Live Multi-Asset Market Scanner
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.market_scanner),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                IconButton(
                    onClick = onRefreshScanner,
                    enabled = !state.isScanningMarket,
                    modifier = Modifier.testTag("refresh_scanner_button")
                ) {
                    if (state.isScanningMarket) {
                        CircularProgressIndicator(color = ElectricCyan, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "স্ক্যানার রিফ্রেশ", tint = ElectricCyan)
                    }
                }
            }
        }

        if (state.scannerItems.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = ElectricCyan, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Text("সব লাইভ মার্কেট স্ক্যান হচ্ছে…", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        } else {
            items(state.scannerItems, key = { it.asset.symbol }) { item ->
                ScannerRow(item = item, onClick = { onSelectAssetForTrade(item.asset) })
            }
        }

        // Honest Risk Disclaimer
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AmberGoldContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp).padding(top = 2.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "সতর্কতা: কোনো টেকনিক্যাল বিশ্লেষণই ১০০% নিশ্চিত নয়। মার্কেট হঠাৎ নিউজ বা বড় অর্ডারের কারণে যেকোনো দিকে যেতে পারে। এটি রিয়েল-টাইম ডেটা বিশ্লেষণ ও ডেমো অনুশীলনের জন্য তৈরি।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary.copy(alpha = 0.9f)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LevelBox(label: String, price: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = color)
            Spacer(Modifier.height(2.dp))
            Text(price, style = NumericPriceStyle, color = TextPrimary)
        }
    }
}

@Composable
private fun IndicatorCard(
    indicator: IndicatorReading,
    histogram: List<Double>?
) {
    val accent = when (indicator.bias) {
        IndicatorBias.BULLISH -> BullGreen
        IndicatorBias.BEARISH -> BearRed
        IndicatorBias.NEUTRAL -> AmberGold
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(indicator.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(indicator.statusTextBn, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = indicator.valueText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = indicator.bias.labelBn,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (histogram != null && histogram.isNotEmpty()) {
                MacdHistogramMini(histogram = histogram)
            } else {
                LinearProgressIndicator(
                    progress = { indicator.normalizedGauge },
                    color = accent,
                    trackColor = ObsidianSurfaceHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
private fun ScannerRow(item: ScannerItem, onClick: () -> Unit) {
    val accent = when (item.verdict) {
        SignalVerdict.STRONG_UP, SignalVerdict.UP -> BullGreen
        SignalVerdict.STRONG_DOWN, SignalVerdict.DOWN -> BearRed
        SignalVerdict.NEUTRAL -> AmberGold
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("scanner_${item.asset.symbol.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ElectricBlueContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(item.asset.badgeCode, style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.asset.displayPair, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = FormatUtils.formatPrice(item.price, item.asset.decimals),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = FormatUtils.formatSignedPercent(item.changePercent24h),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.changePercent24h >= 0) BullGreen else BearRed
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${item.verdict.shortBn} ${item.confidencePercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                item.rsi?.let { rsi ->
                    Text(
                        text = "RSI ${String.format(java.util.Locale.US, "%.0f", rsi)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }
    }
}
