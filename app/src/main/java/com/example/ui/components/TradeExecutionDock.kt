package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.TradeEntity
import com.example.data.model.FormatUtils
import com.example.data.model.TradeDirection
import com.example.data.model.TradeDurationOption
import com.example.ui.theme.AmberGold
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
fun TradeExecutionDock(
    selectedDuration: TradeDurationOption,
    stakeAmount: Double,
    payoutPercent: Int,
    onSelectDuration: (TradeDurationOption) -> Unit,
    onAdjustStake: (Double) -> Unit,
    onSetStake: (Double) -> Unit,
    onTradeUp: () -> Unit,
    onTradeDown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profit = stakeAmount * (payoutPercent / 100.0)
    val totalReturn = stakeAmount + profit
    val quickAmounts = listOf(10.0, 25.0, 50.0, 100.0, 250.0)

    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Row 1: Duration & Stake Steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Duration Box
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.duration_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianSurfaceHigh)
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TradeDurationOption.entries.forEach { opt ->
                            val selected = opt == selectedDuration
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) ElectricBlueContainer else ObsidianSurfaceHigh)
                                    .clickable { onSelectDuration(opt) }
                                    .padding(vertical = 8.dp)
                                    .testTag("duration_${opt.label}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) ElectricCyan else TextSecondary
                                )
                            }
                        }
                    }
                }

                // Investment Box
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${stringResource(R.string.investment_label)} ($)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianSurfaceHigh),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onAdjustStake(if (stakeAmount > 50) -25.0 else -5.0) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("stake_minus"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Remove,
                                contentDescription = "বিনিয়োগ কমান",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "$${stakeAmount.toInt()}",
                            style = NumericPriceStyle.copy(fontSize = 16.sp),
                            color = TextPrimary
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onAdjustStake(if (stakeAmount >= 50) 25.0 else 5.0) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("stake_plus"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "বিনিয়োগ বাড়ান",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Quick amount chips + potential payout line
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickAmounts.forEach { amt ->
                        val active = stakeAmount.toInt() == amt.toInt()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) ElectricBlueContainer else ObsidianBg,
                            border = BorderStroke(
                                1.dp,
                                if (active) ElectricCyan.copy(alpha = 0.6f) else ObsidianBorder.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSetStake(amt) }
                        ) {
                            Text(
                                text = "$${amt.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ElectricCyan else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${stringResource(R.string.potential_payout)} ($payoutPercent%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = FormatUtils.formatSignedCurrency(profit),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = BullGreen
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Iconic UP / DOWN buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTradeUp,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BullGreen,
                        contentColor = ObsidianBg
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("trade_up_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = stringResource(R.string.action_up),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ObsidianBg
                            )
                            Text(
                                text = "CALL • ${FormatUtils.formatCurrency(totalReturn)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianBg.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = "উপরে ট্রেড",
                            tint = ObsidianBg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Button(
                    onClick = onTradeDown,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BearRed,
                        contentColor = TextPrimary
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("trade_down_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = stringResource(R.string.action_down),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "PUT • ${FormatUtils.formatCurrency(totalReturn)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = "নিচে ট্রেড",
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.demo_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
fun ActiveTradesStrip(
    trades: List<TradeEntity>,
    currentSymbol: String,
    livePrice: Double,
    nowMs: Long,
    modifier: Modifier = Modifier
) {
    if (trades.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        trades.forEach { trade ->
            val isUp = trade.direction == TradeDirection.UP.name
            val comparePrice = if (trade.symbol == currentSymbol && livePrice > 0.0) livePrice else trade.entryPrice
            val winning = if (isUp) comparePrice > trade.entryPrice else comparePrice < trade.entryPrice
            val accent = if (winning) BullGreen else BearRed
            val remMs = (trade.expiresAtMs - nowMs).coerceAtLeast(0L)

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isUp) "▲" else "▼",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    Text(
                        text = trade.displayPair,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "$${trade.stakeAmount.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = FormatUtils.formatCountdown(remMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = AmberGold
                    )
                }
            }
        }
    }
}
