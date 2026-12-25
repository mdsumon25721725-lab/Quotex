package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.TradeDirection
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OverlayControlScreen
import com.example.ui.screens.TradeTerminalScreen
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullGreen
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay

private data class NavTab(
    val index: Int,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_TABS = listOf(
    NavTab(0, R.string.tab_overlay, Icons.Filled.Layers, Icons.Outlined.Layers, "nav_overlay"),
    NavTab(1, R.string.tab_trade, Icons.Filled.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_trade"),
    NavTab(2, R.string.tab_analysis, Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_analysis"),
    NavTab(3, R.string.tab_history, Icons.Filled.History, Icons.Outlined.History, "nav_history")
)

@Composable
fun MainScreen(viewModel: TerminalViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Auto-dismiss trade toast after 2.6 seconds
    LaunchedEffect(state.toast?.id) {
        if (state.toast != null) {
            delay(2600L)
            viewModel.dismissToast()
        }
    }

    // Handle back button on secondary tabs cleanly
    BackHandler(enabled = state.activeTab != 0) {
        viewModel.selectTab(0)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 600.dp
        val activeCount = state.activeTrades.size

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    NAV_TABS.forEach { tab ->
                        val selected = state.activeTab == tab.index
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab.index) },
                            icon = {
                                NavIconWithBadge(
                                    icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDesc = stringResource(tab.labelRes),
                                    badgeCount = if (tab.index == 3) activeCount else 0
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = ElectricCyan,
                                selectedTextColor = ElectricCyan,
                                indicatorColor = ElectricBlueContainer,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ScreenHost(state = state, viewModel = viewModel)
                    ToastOverlay(toast = state.toast, modifier = Modifier.align(Alignment.TopCenter))
                }
            }
        } else {
            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        tonalElevation = 0.dp
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = state.activeTab == tab.index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab.index) },
                                icon = {
                                    NavIconWithBadge(
                                        icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDesc = stringResource(tab.labelRes),
                                        badgeCount = if (tab.index == 3) activeCount else 0
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricBlueContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    ScreenHost(state = state, viewModel = viewModel)
                    ToastOverlay(
                        toast = state.toast,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenHost(
    state: TerminalUiState,
    viewModel: TerminalViewModel
) {
    when (state.activeTab) {
        0 -> OverlayControlScreen(
            onOpenLiveChart = { viewModel.selectTab(1) }
        )
        1 -> TradeTerminalScreen(
            state = state,
            onSelectAsset = viewModel::selectAsset,
            onSelectTimeframe = viewModel::selectTimeframe,
            onSelectDuration = viewModel::selectDuration,
            onAdjustStake = viewModel::adjustStake,
            onSetStake = viewModel::setStake,
            onToggleEma = viewModel::toggleEma,
            onToggleBollinger = viewModel::toggleBollinger,
            onToggleSrLevels = viewModel::toggleSrLevels,
            onToggleRsiPane = viewModel::toggleRsiPane,
            onToggleChartMode = viewModel::toggleChartMode,
            onTradeUp = { viewModel.placeDemoTrade(TradeDirection.UP) },
            onTradeDown = { viewModel.placeDemoTrade(TradeDirection.DOWN) },
            onRetry = viewModel::retryConnection,
            onRefillBalance = viewModel::refillDemoBalance,
            onOpenAnalysis = { viewModel.selectTab(2) }
        )
        2 -> AnalysisScreen(
            state = state,
            onRefreshScanner = viewModel::refreshMarketScanner,
            onSelectAssetForTrade = { asset ->
                viewModel.selectAsset(asset)
                viewModel.selectTab(1)
            }
        )
        3 -> HistoryScreen(
            state = state,
            onResetAll = viewModel::resetAllDemoData
        )
    }
}

@Composable
private fun NavIconWithBadge(
    icon: ImageVector,
    contentDesc: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = BullGreen, contentColor = ObsidianBg) {
                    Text(badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = contentDesc)
        }
    } else {
        Icon(imageVector = icon, contentDescription = contentDesc)
    }
}

@Composable
private fun ToastOverlay(toast: TradeToast?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp)
    ) {
        toast?.let { t ->
            val accent = if (t.isPositive) BullGreen else BearRed
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianSurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, accent),
                shadowElevation = 6.dp
            ) {
                Text(
                    text = t.message,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (t.isPositive) BullGreen else TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}
