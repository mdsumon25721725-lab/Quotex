package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TradeEntity
import com.example.data.model.Candle
import com.example.data.model.ChartMode
import com.example.data.model.FormatUtils
import com.example.data.model.MarketAnalysis
import com.example.data.model.TradeDirection
import com.example.ui.ChartOverlays
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BandViolet
import com.example.ui.theme.BandVioletFill
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullGreen
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianGridLine
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun LiveCandlestickChart(
    candles: List<Candle>,
    analysis: MarketAnalysis?,
    overlays: ChartOverlays,
    decimals: Int,
    candleCloseRemainingMs: Long,
    activeTrades: List<TradeEntity>,
    nowMs: Long,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    var visibleCount by remember { mutableFloatStateOf(46f) }
    var panOffsetCandles by remember { mutableFloatStateOf(0f) }
    var selectedCandleIndex by remember { mutableStateOf<Int?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "live_price_pulse")
    val pulseRadius by pulseTransition.animateFloat(
        initialValue = 5f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_radius"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    val axisStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = TextMuted,
            fontFeatureSettings = "tnum"
        )
    }
    val pillStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            fontFeatureSettings = "tnum"
        )
    }
    val countdownStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = AmberGold,
            fontFeatureSettings = "tnum"
        )
    }

    var latestChartWidth by remember { mutableIntStateOf(1) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0C1018), Color(0xFF101622), Color(0xFF0C1018))
                )
            )
            .border(1.dp, ObsidianBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .testTag("live_candlestick_chart")
    ) {
        if (candles.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "লাইভ ক্যান্ডেলস্টিক ডেটা লোড হচ্ছে…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            return@Box
        }

        val count = visibleCount.roundToInt().coerceIn(18, min(candles.size, 120))
        val maxPan = (candles.size - count).coerceAtLeast(0).toFloat()
        val effectivePan = panOffsetCandles.coerceIn(0f, maxPan)
        val endIndex = candles.size - effectivePan.roundToInt()
        val startIndex = (endIndex - count).coerceAtLeast(0)
        val visibleCandles = candles.subList(startIndex, endIndex)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(candles.size) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (zoom != 1f) {
                            visibleCount = (visibleCount / zoom).coerceIn(18f, min(candles.size, 120).toFloat())
                        }
                        if (pan.x != 0f && size.width > 0) {
                            val stepPx = (size.width * 0.8f) / visibleCount.coerceAtLeast(18f)
                            panOffsetCandles = (panOffsetCandles + pan.x / stepPx).coerceIn(
                                0f,
                                (candles.size - visibleCount.roundToInt()).coerceAtLeast(0).toFloat()
                            )
                        }
                        selectedCandleIndex = null
                    }
                }
                .pointerInput(candles.size, startIndex, endIndex) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            latestChartWidth = size.width
                            val plotWidth = size.width - 68.dp.toPx()
                            val rightFuturePad = if (effectivePan < 0.5f) plotWidth * 0.14f else 0f
                            val drawableWidth = (plotWidth - rightFuturePad).coerceAtLeast(1f)
                            val slotWidth = drawableWidth / visibleCandles.size.coerceAtLeast(1)
                            val tapped = (tapOffset.x / slotWidth).toInt()
                            val globalIdx = startIndex + tapped
                            selectedCandleIndex = if (globalIdx in startIndex until endIndex) {
                                if (selectedCandleIndex == globalIdx) null else globalIdx
                            } else {
                                null
                            }
                        },
                        onDoubleTap = {
                            panOffsetCandles = 0f
                            visibleCount = 46f
                            selectedCandleIndex = null
                        }
                    )
                }
        ) {
            val axisWidth = 68.dp.toPx()
            val topPad = 14.dp.toPx()
            val bottomAxisHeight = 20.dp.toPx()
            val plotWidth = (size.width - axisWidth).coerceAtLeast(1f)
            val plotHeight = (size.height - topPad - bottomAxisHeight).coerceAtLeast(1f)
            val plotBottom = topPad + plotHeight

            val rightGapPx = if (effectivePan < 0.5f) plotWidth * 0.14f else 8.dp.toPx()
            val drawableWidth = (plotWidth - rightGapPx).coerceAtLeast(1f)
            val stepX = drawableWidth / visibleCandles.size.coerceAtLeast(1)

            // Price bounds including overlays & active trade entry lines
            var minP = visibleCandles.minOf { it.low }
            var maxP = visibleCandles.maxOf { it.high }

            if (overlays.showBollinger && analysis != null) {
                for (i in startIndex until endIndex) {
                    analysis.bbUpperSeries.getOrNull(i)?.let { maxP = max(maxP, it) }
                    analysis.bbLowerSeries.getOrNull(i)?.let { minP = min(minP, it) }
                }
            }
            activeTrades.forEach { t ->
                minP = min(minP, t.entryPrice)
                maxP = max(maxP, t.entryPrice)
            }
            val rawSpan = (maxP - minP).coerceAtLeast(maxP * 0.0005)
            val padSpan = rawSpan * 0.12
            val lowBound = minP - padSpan
            val highBound = maxP + padSpan
            val totalSpan = (highBound - lowBound).coerceAtLeast(1e-9)

            fun priceToY(price: Double): Float {
                val ratio = ((price - lowBound) / totalSpan).toFloat().coerceIn(0f, 1f)
                return plotBottom - (ratio * plotHeight * 0.88f) - plotHeight * 0.06f
            }

            fun localX(localIdx: Int): Float = localIdx * stepX + stepX * 0.5f

            // 1. Grid lines (horizontal dashed + price axis labels)
            val hSteps = 5
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            for (s in 0..hSteps) {
                val frac = s.toFloat() / hSteps
                val y = topPad + frac * plotHeight
                drawLine(
                    color = ObsidianGridLine,
                    start = Offset(0f, y),
                    end = Offset(plotWidth, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                val priceAtY = highBound - (frac.toDouble() * totalSpan)
                val label = FormatUtils.formatPrice(priceAtY, decimals)
                val measured = textMeasurer.measure(label, axisStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(plotWidth + 6.dp.toPx(), y - measured.size.height / 2f)
                )
            }

            // Vertical grid lines & time labels
            val vInterval = max(visibleCandles.size / 4, 6)
            for (i in 0 until visibleCandles.size step vInterval) {
                val x = localX(i)
                drawLine(
                    color = ObsidianGridLine.copy(alpha = 0.65f),
                    start = Offset(x, topPad),
                    end = Offset(x, plotBottom),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                val tLabel = FormatUtils.formatTimeMin(visibleCandles[i].openTimeMs)
                val measured = textMeasurer.measure(tLabel, axisStyle)
                val tx = (x - measured.size.width / 2f).coerceIn(2f, plotWidth - measured.size.width)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(tx, plotBottom + 4.dp.toPx())
                )
            }

            // 2. Volume histogram along bottom
            val maxVol = visibleCandles.maxOf { it.volume }.coerceAtLeast(1e-9)
            val volMaxHeight = plotHeight * 0.16f
            val barWidth = (stepX * 0.56f).coerceAtLeast(2f)
            visibleCandles.forEachIndexed { idx, c ->
                val x = localX(idx)
                val h = ((c.volume / maxVol) * volMaxHeight).toFloat().coerceAtLeast(2f)
                drawRect(
                    color = if (c.isBullish) BullGreen.copy(alpha = 0.16f) else BearRed.copy(alpha = 0.16f),
                    topLeft = Offset(x - barWidth / 2f, plotBottom - h),
                    size = Size(barWidth, h)
                )
            }

            // 3. Support & Resistance lines
            if (overlays.showSrLevels && analysis != null) {
                analysis.supportLevel?.let { sup ->
                    if (sup in lowBound..highBound) {
                        val y = priceToY(sup)
                        drawLine(
                            color = BullGreen.copy(alpha = 0.48f),
                            start = Offset(0f, y),
                            end = Offset(plotWidth, y),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                        val tag = textMeasurer.measure("S", TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = BullGreen))
                        drawRoundRect(
                            color = BullGreen.copy(alpha = 0.16f),
                            topLeft = Offset(6.dp.toPx(), y - 14.dp.toPx()),
                            size = Size(tag.size.width + 8.dp.toPx(), tag.size.height + 2.dp.toPx()),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        drawText(tag, topLeft = Offset(10.dp.toPx(), y - 13.dp.toPx()))
                    }
                }
                analysis.resistanceLevel?.let { res ->
                    if (res in lowBound..highBound) {
                        val y = priceToY(res)
                        drawLine(
                            color = BearRed.copy(alpha = 0.48f),
                            start = Offset(0f, y),
                            end = Offset(plotWidth, y),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                        val tag = textMeasurer.measure("R", TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = BearRed))
                        drawRoundRect(
                            color = BearRed.copy(alpha = 0.16f),
                            topLeft = Offset(6.dp.toPx(), y + 2.dp.toPx()),
                            size = Size(tag.size.width + 8.dp.toPx(), tag.size.height + 2.dp.toPx()),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        drawText(tag, topLeft = Offset(10.dp.toPx(), y + 3.dp.toPx()))
                    }
                }
            }

            // 4. Bollinger Bands fill + lines
            if (overlays.showBollinger && analysis != null) {
                drawBollingerBands(
                    startIndex = startIndex,
                    endIndex = endIndex,
                    upper = analysis.bbUpperSeries,
                    middle = analysis.bbMiddleSeries,
                    lower = analysis.bbLowerSeries,
                    localX = ::localX,
                    priceToY = ::priceToY
                )
            }

            // 5. Candles OR Area Line Chart
            if (overlays.chartMode == ChartMode.CANDLES) {
                val candleBodyWidth = (stepX * 0.64f).coerceIn(2.5f, 18.dp.toPx())
                visibleCandles.forEachIndexed { idx, c ->
                    val x = localX(idx)
                    val color = if (c.isBullish) BullGreen else BearRed
                    val highY = priceToY(c.high)
                    val lowY = priceToY(c.low)
                    val openY = priceToY(c.open)
                    val closeY = priceToY(c.close)

                    // Wick
                    drawLine(
                        color = color.copy(alpha = 0.92f),
                        start = Offset(x, highY),
                        end = Offset(x, lowY),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Body
                    val topY = min(openY, closeY)
                    val bodyH = max(kotlin.math.abs(closeY - openY), 2.dp.toPx())
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x - candleBodyWidth / 2f, topY),
                        size = Size(candleBodyWidth, bodyH),
                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                    )
                }
            } else {
                // Smooth glowing area line chart (classic Quotex look!)
                val linePath = Path()
                val fillPath = Path()
                visibleCandles.forEachIndexed { idx, c ->
                    val x = localX(idx)
                    val y = priceToY(c.close)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, plotBottom)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                val lastX = localX(visibleCandles.lastIndex)
                fillPath.lineTo(lastX, plotBottom)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(ElectricBlue.copy(alpha = 0.36f), ElectricBlue.copy(alpha = 0.0f)),
                        startY = topPad,
                        endY = plotBottom
                    )
                )
                drawPath(
                    path = linePath,
                    color = ElectricCyan,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 6. EMA 9 & EMA 21 overlay lines
            if (overlays.showEma && analysis != null) {
                drawSeriesLine(
                    startIndex = startIndex,
                    endIndex = endIndex,
                    series = analysis.ema9Series,
                    color = ElectricCyan,
                    strokeWidth = 1.6.dp.toPx(),
                    localX = ::localX,
                    priceToY = ::priceToY
                )
                drawSeriesLine(
                    startIndex = startIndex,
                    endIndex = endIndex,
                    series = analysis.ema21Series,
                    color = AmberGold,
                    strokeWidth = 1.6.dp.toPx(),
                    localX = ::localX,
                    priceToY = ::priceToY
                )
            }

            // 7. Active Demo Trade Entry Lines
            val latestClose = candles.last().close
            activeTrades.forEach { trade ->
                val y = priceToY(trade.entryPrice).coerceIn(topPad + 6f, plotBottom - 6f)
                val isUp = trade.direction == TradeDirection.UP.name
                val winning = if (isUp) latestClose > trade.entryPrice else latestClose < trade.entryPrice
                val tColor = if (winning) BullGreen else BearRed

                drawLine(
                    color = tColor.copy(alpha = 0.9f),
                    start = Offset(0f, y),
                    end = Offset(plotWidth, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )

                val remSec = ((trade.expiresAtMs - nowMs).coerceAtLeast(0L) / 1000L)
                val arrow = if (isUp) "▲" else "▼"
                val labelText = "$arrow $${trade.stakeAmount.toInt()} • ${remSec}s"
                val measured = textMeasurer.measure(
                    labelText,
                    TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianBg
                    )
                )
                val badgeW = measured.size.width + 12.dp.toPx()
                val badgeH = measured.size.height + 6.dp.toPx()
                drawRoundRect(
                    color = tColor,
                    topLeft = Offset(10.dp.toPx(), y - badgeH / 2f),
                    size = Size(badgeW, badgeH),
                    cornerRadius = CornerRadius(badgeH / 2f, badgeH / 2f)
                )
                drawText(
                    measured,
                    topLeft = Offset(16.dp.toPx(), y - measured.size.height / 2f)
                )
            }

            // 8. Live current price line + pulsing dot + glowing price pill + candle countdown
            val lastCandle = visibleCandles.last()
            val livePrice = candles.last().close
            val liveY = priceToY(livePrice).coerceIn(topPad + 12f, plotBottom - 12f)
            val liveColor = if (candles.last().isBullish) BullGreen else BearRed
            val lastVisibleX = localX(visibleCandles.lastIndex)

            drawLine(
                color = liveColor.copy(alpha = 0.72f),
                start = Offset(0f, liveY),
                end = Offset(plotWidth, liveY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
            )

            if (effectivePan < 0.5f) {
                drawCircle(
                    color = liveColor.copy(alpha = pulseAlpha),
                    radius = pulseRadius.dp.toPx(),
                    center = Offset(lastVisibleX, liveY)
                )
                drawCircle(
                    color = TextPrimary,
                    radius = 4.dp.toPx(),
                    center = Offset(lastVisibleX, liveY)
                )
                drawCircle(
                    color = liveColor,
                    radius = 2.5.dp.toPx(),
                    center = Offset(lastVisibleX, liveY)
                )
            }

            // Right-axis price pill
            val livePriceLabel = FormatUtils.formatPrice(livePrice, decimals)
            val measuredLive = textMeasurer.measure(livePriceLabel, pillStyle)
            val pillW = (axisWidth - 6.dp.toPx()).coerceAtLeast(measuredLive.size.width + 10.dp.toPx())
            val pillH = measuredLive.size.height + 6.dp.toPx()
            drawRoundRect(
                color = liveColor,
                topLeft = Offset(plotWidth + 2.dp.toPx(), liveY - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )
            drawText(
                measuredLive,
                topLeft = Offset(
                    plotWidth + 2.dp.toPx() + (pillW - measuredLive.size.width) / 2f,
                    liveY - measuredLive.size.height / 2f
                )
            )

            // Candle close countdown right beneath live price pill
            if (candleCloseRemainingMs > 0L) {
                val cdText = FormatUtils.formatCountdown(candleCloseRemainingMs)
                val measuredCd = textMeasurer.measure(cdText, countdownStyle)
                val cdTop = (liveY + pillH / 2f + 3.dp.toPx()).coerceAtMost(plotBottom - measuredCd.size.height)
                drawRoundRect(
                    color = ObsidianSurfaceHigh,
                    topLeft = Offset(plotWidth + 4.dp.toPx(), cdTop),
                    size = Size(measuredCd.size.width + 10.dp.toPx(), measuredCd.size.height + 3.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawText(
                    measuredCd,
                    topLeft = Offset(plotWidth + 9.dp.toPx(), cdTop + 1.5.dp.toPx())
                )
            }

            // 9. Vertical divider between plot and price axis
            drawLine(
                color = ObsidianBorder.copy(alpha = 0.7f),
                start = Offset(plotWidth, 0f),
                end = Offset(plotWidth, plotBottom),
                strokeWidth = 1.dp.toPx()
            )

            // 10. Crosshair for tapped candle
            val selIdx = selectedCandleIndex
            if (selIdx != null && selIdx in startIndex until endIndex) {
                val localIdx = selIdx - startIndex
                val cx = localX(localIdx)
                val cy = priceToY(visibleCandles[localIdx].close)
                drawLine(
                    color = TextSecondary.copy(alpha = 0.55f),
                    start = Offset(cx, topPad),
                    end = Offset(cx, plotBottom),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                )
                drawLine(
                    color = TextSecondary.copy(alpha = 0.55f),
                    start = Offset(0f, cy),
                    end = Offset(plotWidth, cy),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                )
                drawCircle(
                    color = ElectricCyan,
                    radius = 4.5.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }

        // Crosshair OHLCV Tooltip Overlay
        val inspected = selectedCandleIndex?.let { candles.getOrNull(it) }
        if (inspected != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianSurface.copy(alpha = 0.94f),
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        text = FormatUtils.formatTimeSec(inspected.openTimeMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("O ${FormatUtils.formatPrice(inspected.open, decimals)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("H ${FormatUtils.formatPrice(inspected.high, decimals)}", style = MaterialTheme.typography.labelSmall, color = BullGreen)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("L ${FormatUtils.formatPrice(inspected.low, decimals)}", style = MaterialTheme.typography.labelSmall, color = BearRed)
                        Text("C ${FormatUtils.formatPrice(inspected.close, decimals)}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                    Text(
                        text = "Vol ${FormatUtils.formatVolume(inspected.volume)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        } else if (overlays.showEma) {
            // Subtle legend chips top-left
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot("EMA 9", ElectricCyan)
                LegendDot("EMA 21", AmberGold)
                if (overlays.showBollinger) {
                    LegendDot("BB 20", BandViolet)
                }
            }
        }

        // Floating "Snap to Live" button when user pans left
        if (panOffsetCandles > 2f) {
            Surface(
                onClick = {
                    panOffsetCandles = 0f
                    selectedCandleIndex = null
                },
                shape = CircleShape,
                color = ObsidianSurfaceHigh.copy(alpha = 0.92f),
                border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 74.dp, bottom = 28.dp)
                    .testTag("snap_live_button")
            ) {
                Box(
                    modifier = Modifier.padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = "লাইভ ক্যান্ডেলে ফিরুন",
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

private fun DrawScope.drawSeriesLine(
    startIndex: Int,
    endIndex: Int,
    series: List<Double?>,
    color: Color,
    strokeWidth: Float,
    localX: (Int) -> Float,
    priceToY: (Double) -> Float
) {
    val path = Path()
    var started = false
    for (i in startIndex until endIndex) {
        val value = series.getOrNull(i) ?: continue
        val x = localX(i - startIndex)
        val y = priceToY(value)
        if (!started) {
            path.moveTo(x, y)
            started = true
        } else {
            path.lineTo(x, y)
        }
    }
    if (started) {
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun DrawScope.drawBollingerBands(
    startIndex: Int,
    endIndex: Int,
    upper: List<Double?>,
    middle: List<Double?>,
    lower: List<Double?>,
    localX: (Int) -> Float,
    priceToY: (Double) -> Float
) {
    val upperPts = mutableListOf<Offset>()
    val lowerPts = mutableListOf<Offset>()
    for (i in startIndex until endIndex) {
        val u = upper.getOrNull(i) ?: continue
        val l = lower.getOrNull(i) ?: continue
        val x = localX(i - startIndex)
        upperPts.add(Offset(x, priceToY(u)))
        lowerPts.add(Offset(x, priceToY(l)))
    }
    if (upperPts.size >= 2) {
        val fillPath = Path()
        fillPath.moveTo(upperPts.first().x, upperPts.first().y)
        for (p in upperPts.drop(1)) fillPath.lineTo(p.x, p.y)
        for (p in lowerPts.asReversed()) fillPath.lineTo(p.x, p.y)
        fillPath.close()
        drawPath(fillPath, color = BandVioletFill)

        drawSeriesLine(startIndex, endIndex, upper, BandViolet.copy(alpha = 0.72f), 1.1.dp.toPx(), localX, priceToY)
        drawSeriesLine(startIndex, endIndex, middle, BandViolet.copy(alpha = 0.42f), 1.dp.toPx(), localX, priceToY)
        drawSeriesLine(startIndex, endIndex, lower, BandViolet.copy(alpha = 0.72f), 1.1.dp.toPx(), localX, priceToY)
    }
}
