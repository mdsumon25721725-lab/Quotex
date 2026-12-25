package com.example.overlay

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.SignalVerdict
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure on-device computer-vision analyzer for candlestick charts visible on screen
 * (e.g., Quotex, Pocket Option, Binomo, TradingView screenshots).
 *
 * Scans the chart region of interest (excluding top app bar, right price axis, and bottom buttons)
 * to measure:
 *  - Overall bullish (green) vs bearish (red) candle pixel ratio
 *  - Recent live candles pressure (rightmost active slice of the chart)
 *  - Vertical price centroid slope across horizontal slices (rising vs falling trend)
 *  - Latest candle position relative to recent high/low range
 */
object ScreenChartAnalyzer {

    fun analyzeBitmap(
        source: Bitmap,
        sourceLabel: String = "স্ক্রিন স্ক্যান"
    ): Pair<ScreenScanResult, Bitmap> {
        val width = source.width
        val height = source.height

        // Crop chart ROI (skip top chrome, bottom CALL/PUT buttons, and right price axis)
        val roiLeft = (width * 0.05f).toInt().coerceIn(0, width - 1)
        val roiTop = (height * 0.16f).toInt().coerceIn(0, height - 1)
        val roiRight = (width * 0.87f).toInt().coerceIn(roiLeft + 1, width)
        val roiBottom = (height * 0.78f).toInt().coerceIn(roiTop + 1, height)
        val roiW = (roiRight - roiLeft).coerceAtLeast(1)
        val roiH = (roiBottom - roiTop).coerceAtLeast(1)

        val cropped = Bitmap.createBitmap(source, roiLeft, roiTop, roiW, roiH)
        // Downscale for fast, clean sampling (~180 x 140)
        val sampleW = 180
        val sampleH = 140
        val sampled = Bitmap.createScaledBitmap(cropped, sampleW, sampleH, true)
        if (cropped !== sampled && cropped !== source) {
            cropped.recycle()
        }

        val pixels = IntArray(sampleW * sampleH)
        sampled.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)

        var totalGreen = 0
        var totalRed = 0
        var recentGreen = 0
        var recentRed = 0
        val recentStartX = (sampleW * 0.72f).toInt()

        val colGreen = IntArray(sampleW)
        val colRed = IntArray(sampleW)
        val colYWeighted = DoubleArray(sampleW)
        val colCandleCount = IntArray(sampleW)

        val hsv = FloatArray(3)
        var minCandleY = sampleH
        var maxCandleY = 0

        for (y in 0 until sampleH) {
            val rowOffset = y * sampleW
            for (x in 0 until sampleW) {
                val color = pixels[rowOffset + x]
                Color.colorToHSV(color, hsv)
                val hue = hsv[0]
                val sat = hsv[1]
                val value = hsv[2]

                val isGreen = hue in 92f..176f && sat >= 0.28f && value >= 0.24f
                val isRed = (hue >= 332f || hue <= 24f) && sat >= 0.30f && value >= 0.24f

                if (isGreen) {
                    totalGreen++
                    colGreen[x]++
                    colYWeighted[x] += y.toDouble()
                    colCandleCount[x]++
                    if (x >= recentStartX) recentGreen++
                    if (y < minCandleY) minCandleY = y
                    if (y > maxCandleY) maxCandleY = y
                } else if (isRed) {
                    totalRed++
                    colRed[x]++
                    colYWeighted[x] += y.toDouble()
                    colCandleCount[x]++
                    if (x >= recentStartX) recentRed++
                    if (y < minCandleY) minCandleY = y
                    if (y > maxCandleY) maxCandleY = y
                }
            }
        }

        val activeColumns = colCandleCount.count { it >= 2 }
        val totalCandlePixels = totalGreen + totalRed

        // Not enough candlestick pixels on screen -> avoid guessing!
        if (totalCandlePixels < 65 || activeColumns < 8) {
            val notFound = ScreenScanResult(
                chartDetected = false,
                verdict = SignalVerdict.NEUTRAL,
                confidencePercent = 0,
                greenRatioPercent = 0,
                redRatioPercent = 0,
                recentGreenPercent = 0,
                recentRedPercent = 0,
                trendSlopeScore = 0f,
                trendLabelBn = "চার্ট শনাক্ত হয়নি",
                momentumNoteBn = "স্ক্রিনে ক্যান্ডেলস্টিক চার্ট (সবুজ/লাল ক্যান্ডেল) পরিষ্কারভাবে রেখে আবার START চাপুন।",
                sourceLabel = sourceLabel,
                candleColumnsDetected = activeColumns
            )
            return notFound to sampled
        }

        val greenPct = ((totalGreen * 100.0) / totalCandlePixels).roundToInt().coerceIn(0, 100)
        val redPct = 100 - greenPct

        val recentTotal = max(recentGreen + recentRed, 1)
        val recentGreenPct = ((recentGreen * 100.0) / recentTotal).roundToInt().coerceIn(0, 100)
        val recentRedPct = 100 - recentGreenPct

        // Compute horizontal price centroid progression (remember: smaller Y = higher price!)
        val slicePoints = mutableListOf<Pair<Double, Double>>() // (normalizedX, normalizedPriceHeight)
        val priceRange = (maxCandleY - minCandleY).coerceAtLeast(10).toDouble()
        for (x in 0 until sampleW) {
            if (colCandleCount[x] >= 2) {
                val avgY = colYWeighted[x] / colCandleCount[x].toDouble()
                // Invert Y so higher value means higher price on chart
                val normPrice = ((maxCandleY - avgY) / priceRange).coerceIn(0.0, 1.0)
                slicePoints.add((x.toDouble() / sampleW.toDouble()) to normPrice)
            }
        }

        // Split into 2 halves + focus on slope of the rightmost 60%
        val rightHalfPts = slicePoints.filter { it.first >= 0.40 }
        val slopePts = if (rightHalfPts.size >= 5) rightHalfPts else slicePoints
        val slopeScore = computeLinearSlopeScore(slopePts)

        // Check where latest candle cluster sits inside the visible high/low range (0..1)
        val tailPrice = slicePoints.takeLast(max(slicePoints.size / 6, 2))
            .map { it.second }
            .average()

        // Weighted score (-1f bearish .. +1f bullish)
        val recentPressure = ((recentGreenPct - recentRedPct) / 100.0) // -1..+1
        val overallPressure = ((greenPct - redPct) / 100.0)            // -1..+1
        val breakoutBoost = when {
            tailPrice >= 0.80 && recentPressure > 0.1 -> 0.25
            tailPrice <= 0.20 && recentPressure < -0.1 -> -0.25
            tailPrice >= 0.88 && recentPressure < -0.15 -> -0.35 // reversal rejection near top
            tailPrice <= 0.12 && recentPressure > 0.15 -> 0.35   // bounce near bottom
            else -> 0.0
        }

        val combined = (
            slopeScore * 0.45 +
                recentPressure * 0.35 +
                overallPressure * 0.15 +
                breakoutBoost * 0.25
            ).coerceIn(-1.0, 1.0)

        val verdict = when {
            combined >= 0.42 -> SignalVerdict.STRONG_UP
            combined >= 0.14 -> SignalVerdict.UP
            combined <= -0.42 -> SignalVerdict.STRONG_DOWN
            combined <= -0.14 -> SignalVerdict.DOWN
            else -> SignalVerdict.NEUTRAL
        }

        // Honest statistical confidence (never claims 100%!)
        val confidence = (50 + (abs(combined) * 34.0)).roundToInt().coerceIn(50, 84)

        val trendLabelBn = when {
            slopeScore >= 0.20 -> "ঊর্ধ্বমুখী ট্রেন্ড (Uptrend)"
            slopeScore <= -0.20 -> "নিম্নমুখী ট্রেন্ড (Downtrend)"
            else -> "সাইডওয়েজ / রেঞ্জিং"
        }

        val note = when (verdict) {
            SignalVerdict.STRONG_UP, SignalVerdict.UP ->
                "স্ক্রিনের সর্বশেষ অংশে সবুজ ক্যান্ডেলের চাপ $recentGreenPct% ও চার্ট $trendLabelBn দেখাচ্ছে। উপরে যাওয়ার সম্ভাবনা বেশি (১০০% নিশ্চিত নয়)।"
            SignalVerdict.STRONG_DOWN, SignalVerdict.DOWN ->
                "স্ক্রিনের সর্বশেষ অংশে লাল ক্যান্ডেলের চাপ $recentRedPct% ও চার্ট $trendLabelBn দেখাচ্ছে। নিচে যাওয়ার সম্ভাবনা বেশি (১০০% নিশ্চিত নয়)।"
            SignalVerdict.NEUTRAL ->
                "স্ক্রিনে সবুজ ($recentGreenPct%) ও লাল ($recentRedPct%) ক্যান্ডেল প্রায় সমান। পরিষ্কার দিকের জন্য অপেক্ষা করুন।"
        }

        val result = ScreenScanResult(
            chartDetected = true,
            verdict = verdict,
            confidencePercent = confidence,
            greenRatioPercent = greenPct,
            redRatioPercent = redPct,
            recentGreenPercent = recentGreenPct,
            recentRedPercent = recentRedPct,
            trendSlopeScore = slopeScore.toFloat(),
            trendLabelBn = trendLabelBn,
            momentumNoteBn = note,
            sourceLabel = sourceLabel,
            candleColumnsDetected = activeColumns
        )
        return result to sampled
    }

    private fun computeLinearSlopeScore(points: List<Pair<Double, Double>>): Double {
        if (points.size < 3) return 0.0
        val meanX = points.sumOf { it.first } / points.size
        val meanY = points.sumOf { it.second } / points.size
        var num = 0.0
        var den = 0.0
        for ((x, y) in points) {
            val dx = x - meanX
            num += dx * (y - meanY)
            den += dx * dx
        }
        if (den < 1e-6) return 0.0
        val slope = num / den
        // Normalize slope into roughly -1..+1 range
        return (slope / 1.15).coerceIn(-1.0, 1.0)
    }
}
