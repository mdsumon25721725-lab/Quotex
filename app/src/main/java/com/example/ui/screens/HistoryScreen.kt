package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TradeEntity
import com.example.data.local.TradeRepository
import com.example.data.model.FormatUtils
import com.example.data.model.SignalVerdict
import com.example.data.model.TradeDirection
import com.example.ui.TerminalUiState
import com.example.ui.components.EquityCurveChart
import com.example.ui.theme.AmberGold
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

private enum class HistoryFilter(val labelBn: String) {
    ALL("সব"),
    ACTIVE("চলমান"),
    WIN("WIN"),
    LOSS("LOSS")
}

@Composable
fun HistoryScreen(
    state: TerminalUiState,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val settled = remember(state.allTrades) { state.allTrades.filter { it.status != "ACTIVE" } }
    val wins = remember(settled) { settled.count { it.status == "WIN" } }
    val netPnl = remember(settled) { settled.sumOf { it.profitLoss } }
    val winRate = if (settled.isNotEmpty()) (wins * 100.0 / settled.size) else 0.0

    val equityPoints = remember(settled) {
        val sortedAsc = settled.sortedBy { it.openedAtMs }
        val pts = mutableListOf(TradeRepository.INITIAL_DEMO_BALANCE)
        var running = TradeRepository.INITIAL_DEMO_BALANCE
        sortedAsc.forEach { t ->
            running += t.profitLoss
            pts.add(running)
        }
        pts
    }

    val filteredTrades = remember(state.allTrades, filter) {
        when (filter) {
            HistoryFilter.ALL -> state.allTrades
            HistoryFilter.ACTIVE -> state.allTrades.filter { it.status == "ACTIVE" }
            HistoryFilter.WIN -> state.allTrades.filter { it.status == "WIN" }
            HistoryFilter.LOSS -> state.allTrades.filter { it.status == "LOSS" }
        }
    }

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
                        text = "ডেমো ট্রেড ইতিহাস",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "ব্যালেন্স: ${FormatUtils.formatCurrency(state.demoBalance)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberGold
                    )
                }
                IconButton(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.testTag("reset_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.reset_data),
                        tint = BearRed
                    )
                }
            }
        }

        // KPI Summary Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard("মোট ট্রেড", "${state.allTrades.size}", ElectricCyan, Modifier.weight(1f))
                KpiCard(
                    "উইন রেট",
                    String.format(java.util.Locale.US, "%.0f%%", winRate),
                    if (winRate >= 50.0) BullGreen else BearRed,
                    Modifier.weight(1f)
                )
                KpiCard(
                    "নিট P&L",
                    FormatUtils.formatSignedCurrency(netPnl),
                    if (netPnl >= 0) BullGreen else BearRed,
                    Modifier.weight(1f)
                )
            }
        }

        // Equity Curve
        item {
            Column {
                Text(
                    text = stringResource(R.string.equity_curve),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                EquityCurveChart(points = equityPoints)
            }
        }

        // Filters
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.labelBn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlueContainer,
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }
        }

        // Empty State or Trades List
        if (filteredTrades.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.no_trades_yet),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.no_trades_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredTrades, key = { it.id }) { trade ->
                TradeHistoryCard(trade = trade, nowMs = state.nowMs)
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = ObsidianSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(stringResource(R.string.reset_confirm_title)) },
            text = { Text(stringResource(R.string.reset_confirm_body)) },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.cancel), color = TextSecondary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAll()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BearRed, contentColor = TextPrimary)
                ) {
                    Text(stringResource(R.string.confirm))
                }
            }
        )
    }
}

@Composable
private fun KpiCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(value, style = NumericPriceStyle, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun TradeHistoryCard(trade: TradeEntity, nowMs: Long) {
    val isUp = trade.direction == TradeDirection.UP.name
    val statusColor = when (trade.status) {
        "WIN" -> BullGreen
        "LOSS" -> BearRed
        "ACTIVE" -> AmberGold
        else -> TextSecondary
    }
    val statusBg = when (trade.status) {
        "WIN" -> BullGreenContainer
        "LOSS" -> BearRedContainer
        "ACTIVE" -> ObsidianSurfaceHigh
        else -> ObsidianSurfaceHigh
    }
    val signalVerdict = runCatching { SignalVerdict.valueOf(trade.signalAtEntry) }.getOrNull()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(if (isUp) BullGreenContainer else BearRedContainer, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = if (isUp) "উপরে" else "নিচে",
                    tint = if (isUp) BullGreen else BearRed,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(trade.displayPair, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = FormatUtils.formatDateTime(trade.openedAtMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Text(
                    text = "${FormatUtils.formatPrice(trade.entryPrice, trade.decimals)} → ${
                        trade.closePrice?.let { FormatUtils.formatPrice(it, trade.decimals) } ?: "…"
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                if (signalVerdict != null) {
                    Text(
                        text = "এন্ট্রি সিগন্যাল: ${signalVerdict.shortBn}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan.copy(alpha = 0.85f)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusBg
                ) {
                    val label = if (trade.status == "ACTIVE") {
                        FormatUtils.formatCountdown((trade.expiresAtMs - nowMs).coerceAtLeast(0L))
                    } else {
                        trade.status
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (trade.status == "ACTIVE") {
                        "$${trade.stakeAmount.toInt()}"
                    } else {
                        FormatUtils.formatSignedCurrency(trade.profitLoss)
                    },
                    style = NumericPriceStyle.copy(fontWeight = FontWeight.Bold),
                    color = if (trade.status == "ACTIVE") TextPrimary else statusColor
                )
            }
        }
    }
}
