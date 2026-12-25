package com.example.data.analysis

import com.example.data.model.Candle
import com.example.data.model.CandlePattern
import com.example.data.model.FormatUtils
import com.example.data.model.IndicatorBias
import com.example.data.model.IndicatorReading
import com.example.data.model.MarketAnalysis
import com.example.data.model.SignalVerdict
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object TechnicalAnalysisEngine {

    fun analyze(candles: List<Candle>, decimals: Int): MarketAnalysis {
        if (candles.size < 30) {
            return neutralPlaceholder(candles.size)
        }

        val closes = candles.map { it.close }
        val lastPrice = closes.last()

        val ema9 = calculateEma(closes, 9)
        val ema21 = calculateEma(closes, 21)
        val (bbUpper, bbMiddle, bbLower) = calculateBollingerBands(closes, 20, 2.0)
        val rsi14 = calculateRsi(closes, 14)
        val (macdLine, signalLine, histogram) = calculateMacd(closes)
        val (stochK, stochD) = calculateStochastic(candles, 14, 3)
        val (support, resistance) = findSupportResistance(candles)
        val patterns = detectCandlePatterns(candles)

        val indicators = mutableListOf<IndicatorReading>()
        var weightedScore = 0.0
        var totalWeight = 0.0
        var upVotes = 0
        var neutralVotes = 0
        var downVotes = 0

        fun addVote(bias: IndicatorBias, weight: Double, value: Double) {
            when (bias) {
                IndicatorBias.BULLISH -> upVotes++
                IndicatorBias.NEUTRAL -> neutralVotes++
                IndicatorBias.BEARISH -> downVotes++
            }
            weightedScore += value * weight
            totalWeight += weight
        }

        // 1. EMA Trend & Cross (Weight 2.0)
        val lastEma9 = ema9.lastOrNull()
        val lastEma21 = ema21.lastOrNull()
        val prevEma9 = ema9.getOrNull(ema9.lastIndex - 1)
        val prevEma21 = ema21.getOrNull(ema21.lastIndex - 1)
        if (lastEma9 != null && lastEma21 != null && lastEma21 != 0.0) {
            val spreadPct = ((lastEma9 - lastEma21) / lastEma21) * 100.0
            val goldenCross = prevEma9 != null && prevEma21 != null && prevEma9 <= prevEma21 && lastEma9 > lastEma21
            val deathCross = prevEma9 != null && prevEma21 != null && prevEma9 >= prevEma21 && lastEma9 < lastEma21
            val (bias, status, score) = when {
                goldenCross -> Triple(IndicatorBias.BULLISH, "গোল্ডেন ক্রস (আপ)", 1.0)
                deathCross -> Triple(IndicatorBias.BEARISH, "ডেথ ক্রস (ডাউন)", -1.0)
                spreadPct > 0.03 -> Triple(IndicatorBias.BULLISH, "বুলিশ ট্রেন্ড", 0.75)
                spreadPct < -0.03 -> Triple(IndicatorBias.BEARISH, "বেয়ারিশ ট্রেন্ড", -0.75)
                else -> Triple(IndicatorBias.NEUTRAL, "সাইডওয়েজ", 0.0)
            }
            addVote(bias, 2.0, score)
            indicators.add(
                IndicatorReading(
                    name = "EMA (9 / 21)",
                    valueText = "${FormatUtils.formatPrice(lastEma9, decimals)} / ${FormatUtils.formatPrice(lastEma21, decimals)}",
                    statusTextBn = status,
                    bias = bias,
                    normalizedGauge = ((score + 1.0) / 2.0).toFloat().coerceIn(0f, 1f)
                )
            )
        }

        // 2. RSI (14) (Weight 1.8)
        val currentRsi = rsi14.lastOrNull()
        val prevRsi = rsi14.getOrNull(rsi14.lastIndex - 1)
        if (currentRsi != null) {
            val rising = prevRsi != null && currentRsi > prevRsi
            val (bias, status, score) = when {
                currentRsi <= 30.0 -> Triple(IndicatorBias.BULLISH, "ওভারসোল্ড (রিবাউন্ড সম্ভাবনা)", 0.9)
                currentRsi >= 70.0 -> Triple(IndicatorBias.BEARISH, "ওভারবট (পুলব্যাক সম্ভাবনা)", -0.9)
                currentRsi in 52.0..66.0 && rising -> Triple(IndicatorBias.BULLISH, "বুলিশ মোমেন্টাম", 0.55)
                currentRsi in 34.0..48.0 && !rising -> Triple(IndicatorBias.BEARISH, "বেয়ারিশ মোমেন্টাম", -0.55)
                currentRsi < 40.0 && rising -> Triple(IndicatorBias.BULLISH, "নিচে থেকে উপরে উঠছে", 0.45)
                currentRsi > 60.0 && !rising -> Triple(IndicatorBias.BEARISH, "উপর থেকে নিচে নামছে", -0.45)
                else -> Triple(IndicatorBias.NEUTRAL, "নিরপেক্ষ জোন", 0.0)
            }
            addVote(bias, 1.8, score)
            indicators.add(
                IndicatorReading(
                    name = "RSI (14)",
                    valueText = String.format(java.util.Locale.US, "%.1f", currentRsi),
                    statusTextBn = status,
                    bias = bias,
                    normalizedGauge = (currentRsi / 100.0).toFloat().coerceIn(0f, 1f)
                )
            )
        }

        // 3. MACD (12, 26, 9) (Weight 1.8)
        val curMacd = macdLine.lastOrNull()
        val curSignal = signalLine.lastOrNull()
        val curHist = histogram.lastOrNull()
        val prevHist = histogram.getOrNull(histogram.lastIndex - 1)
        if (curMacd != null && curSignal != null && curHist != null) {
            val growing = prevHist != null && curHist > prevHist
            val (bias, status, score) = when {
                curMacd > curSignal && curHist > 0 && growing -> Triple(IndicatorBias.BULLISH, "শক্তিশালী বুলিশ ক্রস", 0.85)
                curMacd > curSignal -> Triple(IndicatorBias.BULLISH, "পজিটিভ মোমেন্টাম", 0.5)
                curMacd < curSignal && curHist < 0 && !growing -> Triple(IndicatorBias.BEARISH, "শক্তিশালী বেয়ারিশ ক্রস", -0.85)
                curMacd < curSignal -> Triple(IndicatorBias.BEARISH, "নেগেটিভ মোমেন্টাম", -0.5)
                else -> Triple(IndicatorBias.NEUTRAL, "সমতল", 0.0)
            }
            addVote(bias, 1.8, score)
            indicators.add(
                IndicatorReading(
                    name = "MACD (12,26,9)",
                    valueText = String.format(java.util.Locale.US, "%+.4f", curHist),
                    statusTextBn = status,
                    bias = bias,
                    normalizedGauge = ((score + 1.0) / 2.0).toFloat().coerceIn(0f, 1f)
                )
            )
        }

        // 4. Bollinger Bands (20, 2σ) (Weight 1.3)
        val lastUpper = bbUpper.lastOrNull()
        val lastMid = bbMiddle.lastOrNull()
        val lastLower = bbLower.lastOrNull()
        if (lastUpper != null && lastMid != null && lastLower != null && (lastUpper - lastLower) > 0.0) {
            val percentB = (lastPrice - lastLower) / (lastUpper - lastLower)
            val (bias, status, score) = when {
                percentB <= 0.12 -> Triple(IndicatorBias.BULLISH, "লোয়ার ব্যান্ড সাপোর্ট", 0.8)
                percentB >= 0.88 -> Triple(IndicatorBias.BEARISH, "আপার ব্যান্ড রেজিস্ট্যান্স", -0.8)
                percentB > 0.58 -> Triple(IndicatorBias.BULLISH, "মিডল ব্যান্ডের উপরে", 0.35)
                percentB < 0.42 -> Triple(IndicatorBias.BEARISH, "মিডল ব্যান্ডের নিচে", -0.35)
                else -> Triple(IndicatorBias.NEUTRAL, "ব্যান্ডের মাঝে", 0.0)
            }
            addVote(bias, 1.3, score)
            indicators.add(
                IndicatorReading(
                    name = "Bollinger Bands",
                    valueText = String.format(java.util.Locale.US, "%%B %.0f%%", percentB * 100.0),
                    statusTextBn = status,
                    bias = bias,
                    normalizedGauge = (1.0 - percentB).toFloat().coerceIn(0f, 1f)
                )
            )
        }

        // 5. Stochastic (14, 3) (Weight 1.2)
        if (stochK != null && stochD != null) {
            val (bias, status, score) = when {
                stochK < 22.0 && stochK > stochD -> Triple(IndicatorBias.BULLISH, "ওভারসোল্ড ক্রস আপ", 0.85)
                stochK > 78.0 && stochK < stochD -> Triple(IndicatorBias.BEARISH, "ওভারবট ক্রস ডাউন", -0.85)
                stochK > stochD && stochK < 70.0 -> Triple(IndicatorBias.BULLISH, "%K > %D বুলিশ", 0.45)
                stochK < stochD && stochK > 30.0 -> Triple(IndicatorBias.BEARISH, "%K < %D বেয়ারিশ", -0.45)
                else -> Triple(IndicatorBias.NEUTRAL, "নিরপেক্ষ", 0.0)
            }
            addVote(bias, 1.2, score)
            indicators.add(
                IndicatorReading(
                    name = "Stochastic (14,3)",
                    valueText = String.format(java.util.Locale.US, "%.0f / %.0f", stochK, stochD),
                    statusTextBn = status,
                    bias = bias,
                    normalizedGauge = ((score + 1.0) / 2.0).toFloat().coerceIn(0f, 1f)
                )
            )
        }

        // 6. Short-term price momentum (last 3 candles) (Weight 1.0)
        val lookbackClose = candles.getOrNull(candles.lastIndex - 3)?.close ?: lastPrice
        val momPct = if (lookbackClose != 0.0) ((lastPrice - lookbackClose) / lookbackClose) * 100.0 else 0.0
        val (momBias, momStatus, momScore) = when {
            momPct > 0.08 -> Triple(IndicatorBias.BULLISH, "ক্রয় চাপ বেশি", 0.65)
            momPct < -0.08 -> Triple(IndicatorBias.BEARISH, "বিক্রয় চাপ বেশি", -0.65)
            else -> Triple(IndicatorBias.NEUTRAL, "কম ভোলাটিলিটি", 0.0)
        }
        addVote(momBias, 1.0, momScore)
        indicators.add(
            IndicatorReading(
                name = "Price Momentum",
                valueText = FormatUtils.formatSignedPercent(momPct),
                statusTextBn = momStatus,
                bias = momBias,
                normalizedGauge = ((momScore + 1.0) / 2.0).toFloat().coerceIn(0f, 1f)
            )
        )

        // 7. Candlestick pattern influence (Weight 0.9 if pattern found)
        val dominantPattern = patterns.firstOrNull()
        if (dominantPattern != null) {
            val patScore = when (dominantPattern.bias) {
                IndicatorBias.BULLISH -> 0.75
                IndicatorBias.BEARISH -> -0.75
                IndicatorBias.NEUTRAL -> 0.0
            }
            addVote(dominantPattern.bias, 0.9, patScore)
        }

        val normalizedScore = if (totalWeight > 0.0) (weightedScore / totalWeight).coerceIn(-1.0, 1.0) else 0.0
        val verdict = when {
            normalizedScore >= 0.48 -> SignalVerdict.STRONG_UP
            normalizedScore >= 0.16 -> SignalVerdict.UP
            normalizedScore <= -0.48 -> SignalVerdict.STRONG_DOWN
            normalizedScore <= -0.16 -> SignalVerdict.DOWN
            else -> SignalVerdict.NEUTRAL
        }

        // Honest statistical confidence (never claims 100%!)
        val confidence = (50 + (abs(normalizedScore) * 36.0)).roundToInt().coerceIn(50, 86)

        val summaryBn = buildSummary(verdict, indicators, dominantPattern, currentRsi)

        return MarketAnalysis(
            verdict = verdict,
            confidencePercent = confidence,
            sentimentScore = normalizedScore.toFloat(),
            upVotes = upVotes,
            neutralVotes = neutralVotes,
            downVotes = downVotes,
            summaryBn = summaryBn,
            ema9Series = ema9,
            ema21Series = ema21,
            bbUpperSeries = bbUpper,
            bbMiddleSeries = bbMiddle,
            bbLowerSeries = bbLower,
            rsi14Series = rsi14,
            currentRsi = currentRsi,
            currentMacd = curMacd,
            currentMacdSignal = curSignal,
            macdHistogramSeries = histogram.takeLast(24),
            currentStochK = stochK,
            currentStochD = stochD,
            supportLevel = support,
            resistanceLevel = resistance,
            indicators = indicators,
            patterns = patterns,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    private fun buildSummary(
        verdict: SignalVerdict,
        indicators: List<IndicatorReading>,
        pattern: CandlePattern?,
        rsi: Double?
    ): String {
        val bullishNames = indicators.filter { it.bias == IndicatorBias.BULLISH }.map { it.name.substringBefore(" ") }
        val bearishNames = indicators.filter { it.bias == IndicatorBias.BEARISH }.map { it.name.substringBefore(" ") }
        val rsiNote = rsi?.let { "RSI ${String.format(java.util.Locale.US, "%.0f", it)}" } ?: "RSI গণনা হচ্ছে"
        val patternNote = pattern?.let { " এবং '${it.nameBn}' প্যাটার্ন দেখা যাচ্ছে" } ?: ""
        return when (verdict) {
            SignalVerdict.STRONG_UP, SignalVerdict.UP -> {
                val drivers = if (bullishNames.isNotEmpty()) bullishNames.take(3).joinToString(", ") else "ট্রেন্ড"
                "$drivers বুলিশ সিগন্যাল দিচ্ছে ($rsiNote)$patternNote। উপরের দিকে যাওয়ার সম্ভাবনা তুলনামূলক বেশি।"
            }
            SignalVerdict.STRONG_DOWN, SignalVerdict.DOWN -> {
                val drivers = if (bearishNames.isNotEmpty()) bearishNames.take(3).joinToString(", ") else "ট্রেন্ড"
                "$drivers বেয়ারিশ সিগন্যাল দিচ্ছে ($rsiNote)$patternNote। নিচের দিকে যাওয়ার সম্ভাবনা তুলনামূলক বেশি।"
            }
            SignalVerdict.NEUTRAL -> {
                "ইন্ডিকেটরগুলোতে মিশ্র সিগন্যাল ($rsiNote)$patternNote। পরিষ্কার ট্রেন্ডের জন্য অপেক্ষা করা ভালো।"
            }
        }
    }

    private fun calculateEma(values: List<Double>, period: Int): List<Double?> {
        val result = MutableList<Double?>(values.size) { null }
        if (values.size < period) return result
        val k = 2.0 / (period + 1)
        var ema = values.subList(0, period).average()
        result[period - 1] = ema
        for (i in period until values.size) {
            ema = (values[i] - ema) * k + ema
            result[i] = ema
        }
        return result
    }

    private fun calculateBollingerBands(
        values: List<Double>,
        period: Int,
        stdDevMult: Double
    ): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val upper = MutableList<Double?>(values.size) { null }
        val mid = MutableList<Double?>(values.size) { null }
        val lower = MutableList<Double?>(values.size) { null }
        if (values.size < period) return Triple(upper, mid, lower)
        for (i in period - 1 until values.size) {
            val slice = values.subList(i - period + 1, i + 1)
            val mean = slice.average()
            val variance = slice.sumOf { (it - mean) * (it - mean) } / period
            val sd = sqrt(variance)
            mid[i] = mean
            upper[i] = mean + stdDevMult * sd
            lower[i] = mean - stdDevMult * sd
        }
        return Triple(upper, mid, lower)
    }

    private fun calculateRsi(values: List<Double>, period: Int): List<Double?> {
        val result = MutableList<Double?>(values.size) { null }
        if (values.size <= period) return result
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = values[i] - values[i - 1]
            if (diff >= 0) gainSum += diff else lossSum -= diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        result[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        for (i in period + 1 until values.size) {
            val diff = values[i] - values[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
            result[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return result
    }

    private fun calculateMacd(values: List<Double>): Triple<List<Double?>, List<Double?>, List<Double>> {
        val ema12 = calculateEma(values, 12)
        val ema26 = calculateEma(values, 26)
        val macdLine = MutableList<Double?>(values.size) { null }
        val nonNullMacd = mutableListOf<Double>()
        val nonNullIndices = mutableListOf<Int>()
        for (i in values.indices) {
            val f = ema12[i]
            val s = ema26[i]
            if (f != null && s != null) {
                val m = f - s
                macdLine[i] = m
                nonNullMacd.add(m)
                nonNullIndices.add(i)
            }
        }
        val sigValues = calculateEma(nonNullMacd, 9)
        val signalLine = MutableList<Double?>(values.size) { null }
        val histogram = mutableListOf<Double>()
        for (j in sigValues.indices) {
            val idx = nonNullIndices[j]
            val sv = sigValues[j]
            signalLine[idx] = sv
            if (sv != null) {
                histogram.add(nonNullMacd[j] - sv)
            }
        }
        return Triple(macdLine, signalLine, histogram)
    }

    private fun calculateStochastic(
        candles: List<Candle>,
        kPeriod: Int,
        dPeriod: Int
    ): Pair<Double?, Double?> {
        if (candles.size < kPeriod + dPeriod) return null to null
        val kSeries = mutableListOf<Double>()
        for (i in kPeriod - 1 until candles.size) {
            val window = candles.subList(i - kPeriod + 1, i + 1)
            val hh = window.maxOf { it.high }
            val ll = window.minOf { it.low }
            val range = hh - ll
            val k = if (range == 0.0) 50.0 else ((candles[i].close - ll) / range) * 100.0
            kSeries.add(k)
        }
        val kVal = kSeries.lastOrNull()
        val dVal = if (kSeries.size >= dPeriod) kSeries.takeLast(dPeriod).average() else kVal
        return kVal to dVal
    }

    private fun findSupportResistance(candles: List<Candle>): Pair<Double?, Double?> {
        val window = candles.takeLast(45)
        if (window.size < 10) return null to null
        val currentPrice = window.last().close
        val lows = window.map { it.low }.sorted()
        val highs = window.map { it.high }.sortedDescending()
        val support = lows.firstOrNull { it < currentPrice } ?: lows.firstOrNull()
        val resistance = highs.firstOrNull { it > currentPrice } ?: highs.firstOrNull()
        return support to resistance
    }

    private fun detectCandlePatterns(candles: List<Candle>): List<CandlePattern> {
        val found = mutableListOf<CandlePattern>()
        if (candles.size < 3) return found
        // Inspect last closed candle + live candle context
        val curr = candles[candles.lastIndex - 1]
        val prev = candles[candles.lastIndex - 2]

        val body = abs(curr.close - curr.open)
        val range = max(curr.high - curr.low, 1e-9)
        val upperWick = curr.high - max(curr.open, curr.close)
        val lowerWick = min(curr.open, curr.close) - curr.low

        // Bullish / Bearish Engulfing
        if (!prev.isBullish && curr.isBullish && curr.close > prev.open && curr.open <= prev.close) {
            found.add(
                CandlePattern(
                    nameEn = "Bullish Engulfing",
                    nameBn = "বুলিশ এনগালফিং",
                    descriptionBn = "সবুজ ক্যান্ডেল আগের লাল ক্যান্ডেলকে ঢেকে ফেলেছে — আপ রিভার্সাল ইঙ্গিত।",
                    bias = IndicatorBias.BULLISH,
                    candleCount = 2
                )
            )
        } else if (prev.isBullish && !curr.isBullish && curr.close < prev.open && curr.open >= prev.close) {
            found.add(
                CandlePattern(
                    nameEn = "Bearish Engulfing",
                    nameBn = "বেয়ারিশ এনগালফিং",
                    descriptionBn = "লাল ক্যান্ডেল আগের সবুজ ক্যান্ডেলকে ঢেকে ফেলেছে — ডাউন রিভার্সাল ইঙ্গিত।",
                    bias = IndicatorBias.BEARISH,
                    candleCount = 2
                )
            )
        }

        // Hammer / Shooting Star
        if (lowerWick >= body * 2.0 && upperWick <= body * 0.6 && body / range > 0.1) {
            found.add(
                CandlePattern(
                    nameEn = "Hammer",
                    nameBn = "হ্যামার (Hammer)",
                    descriptionBn = "নিচে লম্বা উইক দেখাচ্ছে যে ক্রেতারা দাম উপরে ঠেলে দিয়েছে।",
                    bias = IndicatorBias.BULLISH,
                    candleCount = 1
                )
            )
        } else if (upperWick >= body * 2.0 && lowerWick <= body * 0.6 && body / range > 0.1) {
            found.add(
                CandlePattern(
                    nameEn = "Shooting Star",
                    nameBn = "শুটিং স্টার",
                    descriptionBn = "উপরে লম্বা উইক দেখাচ্ছে যে বিক্রেতাদের চাপ বেড়েছে।",
                    bias = IndicatorBias.BEARISH,
                    candleCount = 1
                )
            )
        }

        // Doji
        if (body / range <= 0.12) {
            found.add(
                CandlePattern(
                    nameEn = "Doji",
                    nameBn = "ডোজি (Doji)",
                    descriptionBn = "ক্রেতা ও বিক্রেতা সমান অবস্থায় — ট্রেন্ড পরিবর্তনের সংকেত হতে পারে।",
                    bias = IndicatorBias.NEUTRAL,
                    candleCount = 1
                )
            )
        }

        // Strong Marubozu momentum candle
        if (body / range >= 0.80) {
            if (curr.isBullish) {
                found.add(
                    CandlePattern(
                        nameEn = "Bullish Marubozu",
                        nameBn = "বুলিশ মারুবোজু",
                        descriptionBn = "প্রায় উইকবিহীন শক্তিশালী সবুজ ক্যান্ডেল — ক্রেতাদের একতরফা নিয়ন্ত্রণ।",
                        bias = IndicatorBias.BULLISH,
                        candleCount = 1
                    )
                )
            } else {
                found.add(
                    CandlePattern(
                        nameEn = "Bearish Marubozu",
                        nameBn = "বেয়ারিশ মারুবোজু",
                        descriptionBn = "প্রায় উইকবিহীন শক্তিশালী লাল ক্যান্ডেল — বিক্রেতাদের একতরফা নিয়ন্ত্রণ।",
                        bias = IndicatorBias.BEARISH,
                        candleCount = 1
                    )
                )
            }
        }

        return found
    }

    private fun neutralPlaceholder(count: Int) = MarketAnalysis(
        verdict = SignalVerdict.NEUTRAL,
        confidencePercent = 50,
        sentimentScore = 0f,
        upVotes = 0,
        neutralVotes = 1,
        downVotes = 0,
        summaryBn = "বিশ্লেষণের জন্য পর্যাপ্ত ক্যান্ডেল ($count/30) লোড হচ্ছে…",
        ema9Series = emptyList(),
        ema21Series = emptyList(),
        bbUpperSeries = emptyList(),
        bbMiddleSeries = emptyList(),
        bbLowerSeries = emptyList(),
        rsi14Series = emptyList(),
        currentRsi = null,
        currentMacd = null,
        currentMacdSignal = null,
        macdHistogramSeries = emptyList(),
        currentStochK = null,
        currentStochD = null,
        supportLevel = null,
        resistanceLevel = null,
        indicators = emptyList(),
        patterns = emptyList()
    )
}
