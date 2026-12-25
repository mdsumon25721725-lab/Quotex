package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.IndicatorBias
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MiniRsiPane(
    rsiSeries: List<Double?>,
    currentRsi: Double?,
    modifier: Modifier = Modifier
) {
    val rsiColor = when {
        currentRsi == null -> TextSecondary
        currentRsi >= 70.0 -> BearRed
        currentRsi <= 30.0 -> BullGreen
        else -> ElectricCyan
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0C1018))
            .border(1.dp, ObsidianBorder.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topY = 4.dp.toPx()
            val h = size.height - 8.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            val y70 = topY + h * 0.30f
            val y30 = topY + h * 0.70f

            drawLine(BearRed.copy(alpha = 0.38f), Offset(0f, y70), Offset(size.width - 42.dp.toPx(), y70), 1.dp.toPx(), pathEffect = dash)
            drawLine(BullGreen.copy(alpha = 0.38f), Offset(0f, y30), Offset(size.width - 42.dp.toPx(), y30), 1.dp.toPx(), pathEffect = dash)

            val recent = rsiSeries.takeLast(46)
            val validPts = recent.mapIndexedNotNull { idx, v -> v?.let { idx to it } }
            if (validPts.size >= 2) {
                val plotW = size.width - 46.dp.toPx()
                val step = plotW / (recent.size - 1).coerceAtLeast(1)
                val path = Path()
                validPts.forEachIndexed { i, (idx, v) ->
                    val x = idx * step
                    val y = topY + ((100.0 - v.coerceIn(0.0, 100.0)) / 100.0).toFloat() * h
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color = rsiColor, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text("RSI 14", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(
                    text = currentRsi?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--",
                    style = NumericSmallStyle.copy(fontWeight = FontWeight.Bold),
                    color = rsiColor
                )
            }
        }
    }
}

@Composable
fun SentimentGauge(
    sentimentScore: Float, // -1f .. +1f
    verdictLabel: String,
    confidencePercent: Int,
    modifier: Modifier = Modifier
) {
    val animatedScore by animateFloatAsState(
        targetValue = sentimentScore.coerceIn(-1f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "gauge_needle"
    )
    val accent = when {
        sentimentScore >= 0.16f -> BullGreen
        sentimentScore <= -0.16f -> BearRed
        else -> AmberGold
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(width = 230.dp, height = 128.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 16.dp.toPx()
                val arcSize = minOf(size.width - strokeW * 2, (size.height - strokeW) * 2)
                val topLeft = Offset((size.width - arcSize) / 2f, size.height - arcSize / 2f - 8.dp.toPx())
                val rectSize = Size(arcSize, arcSize)

                val sweepColors = listOf(BearRed, BearRed.copy(alpha = 0.7f), AmberGold, BullGreen.copy(alpha = 0.7f), BullGreen)
                val segSweep = 34f
                val gap = 2.5f
                sweepColors.forEachIndexed { idx, col ->
                    val startAngle = 180f + idx * (segSweep + gap)
                    drawArc(
                        color = col.copy(alpha = 0.25f),
                        startAngle = startAngle,
                        sweepAngle = segSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = rectSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = col,
                        startAngle = startAngle,
                        sweepAngle = segSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = rectSize,
                        style = Stroke(width = strokeW * 0.42f, cap = StrokeCap.Round)
                    )
                }

                // Needle
                val cx = topLeft.x + arcSize / 2f
                val cy = topLeft.y + arcSize / 2f
                val angleRad = ((180.0 + ((animatedScore + 1f) / 2f) * 180.0) * PI / 180.0)
                val needleLen = arcSize / 2f - 18.dp.toPx()
                val endX = cx + (cos(angleRad) * needleLen).toFloat()
                val endY = cy + (sin(angleRad) * needleLen).toFloat()

                drawLine(
                    color = accent,
                    start = Offset(cx, cy),
                    end = Offset(endX, endY),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(color = ObsidianSurface, radius = 10.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = accent, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = verdictLabel,
            style = MaterialTheme.typography.titleMedium,
            color = accent
        )
        Text(
            text = "টেকনিক্যাল কনফিডেন্স: $confidencePercent% (সম্ভাবনাভিত্তিক)",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

@Composable
fun MacdHistogramMini(
    histogram: List<Double>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.height(34.dp).fillMaxWidth()) {
        if (histogram.isEmpty()) return@Canvas
        val maxAbs = histogram.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-9)
        val midY = size.height / 2f
        val barSlot = size.width / histogram.size.coerceAtLeast(1)
        val barW = (barSlot * 0.62f).coerceAtLeast(2f)

        drawLine(ObsidianBorder, Offset(0f, midY), Offset(size.width, midY), 1.dp.toPx())
        histogram.forEachIndexed { idx, v ->
            val x = idx * barSlot + (barSlot - barW) / 2f
            val h = ((kotlin.math.abs(v) / maxAbs) * (size.height * 0.44f)).toFloat().coerceAtLeast(2f)
            val color = if (v >= 0) BullGreen else BearRed
            val top = if (v >= 0) midY - h else midY
            drawRoundRect(
                color = color.copy(alpha = 0.85f),
                topLeft = Offset(x, top),
                size = Size(barW, h),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}

@Composable
fun EquityCurveChart(
    points: List<Double>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0C1018))
            .border(1.dp, ObsidianBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        if (points.size < 2) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "কমপক্ষে ১টি সম্পন্ন ট্রেডের পর ইকুইটি কার্ভ দেখা যাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            return@Box
        }

        val last = points.last()
        val start = points.first()
        val lineColor = if (last >= start) BullGreen else BearRed

        Canvas(modifier = Modifier.fillMaxSize()) {
            val minV = points.minOrNull() ?: 0.0
            val maxV = points.maxOrNull() ?: 1.0
            val span = (maxV - minV).coerceAtLeast(10.0)
            val pad = span * 0.12
            val low = minV - pad
            val high = maxV + pad
            val range = (high - low).coerceAtLeast(1.0)
            val step = size.width / (points.size - 1).coerceAtLeast(1)

            val linePath = Path()
            val fillPath = Path()
            points.forEachIndexed { i, v ->
                val x = i * step
                val y = size.height - (((v - low) / range).toFloat() * size.height)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()

            drawPath(
                fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.3f), lineColor.copy(alpha = 0f))
                )
            )
            drawPath(
                linePath,
                color = lineColor,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Final point glow
            val endY = size.height - (((last - low) / range).toFloat() * size.height)
            drawCircle(color = lineColor.copy(alpha = 0.35f), radius = 7.dp.toPx(), center = Offset(size.width, endY))
            drawCircle(color = TextPrimary, radius = 3.dp.toPx(), center = Offset(size.width, endY))
        }
    }
}

@Composable
fun MiniCandlePatternIcon(bias: IndicatorBias, modifier: Modifier = Modifier) {
    val color = when (bias) {
        IndicatorBias.BULLISH -> BullGreen
        IndicatorBias.BEARISH -> BearRed
        IndicatorBias.NEUTRAL -> AmberGold
    }
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val cx = size.width / 2f
            drawLine(color, Offset(cx, 2f), Offset(cx, size.height - 2f), 2.dp.toPx(), cap = StrokeCap.Round)
            val bodyTop = when (bias) {
                IndicatorBias.BULLISH -> size.height * 0.25f
                IndicatorBias.BEARISH -> size.height * 0.40f
                IndicatorBias.NEUTRAL -> size.height * 0.46f
            }
            val bodyH = when (bias) {
                IndicatorBias.NEUTRAL -> 3.dp.toPx()
                else -> size.height * 0.36f
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - 5.dp.toPx(), bodyTop),
                size = Size(10.dp.toPx(), bodyH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
fun SignalVoteBar(
    upVotes: Int,
    neutralVotes: Int,
    downVotes: Int,
    modifier: Modifier = Modifier
) {
    val total = (upVotes + neutralVotes + downVotes).coerceAtLeast(1).toFloat()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ObsidianSurface),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (upVotes > 0) {
                Box(Modifier.weight(upVotes / total).fillMaxSize().background(BullGreen))
            }
            if (neutralVotes > 0) {
                Box(Modifier.weight(neutralVotes / total).fillMaxSize().background(AmberGold))
            }
            if (downVotes > 0) {
                Box(Modifier.weight(downVotes / total).fillMaxSize().background(BearRed))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("আপ: $upVotes", style = MaterialTheme.typography.labelSmall, color = BullGreen)
            Text("নিরপেক্ষ: $neutralVotes", style = MaterialTheme.typography.labelSmall, color = AmberGold)
            Text("ডাউন: $downVotes", style = MaterialTheme.typography.labelSmall, color = BearRed)
        }
    }
}
