// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The equalizer implementation used to process audio. */
enum class EqEngineType {
    /** `DynamicsProcessing` (API 28+): app-defined bands, preamp and limiter. */
    DynamicsProcessing,

    /** Legacy `Equalizer`: band layout and gain range are fixed by the device. */
    Equalizer,
}

/**
 * Picks the engine to use: the [preferred] one (debug override) when available, otherwise
 * `DynamicsProcessing`, otherwise `Equalizer`. Null when no engine is available.
 */
fun selectEqEngine(available: Set<EqEngineType>, preferred: EqEngineType?): EqEngineType? =
    preferred?.takeIf { it in available }
        ?: listOf(EqEngineType.DynamicsProcessing, EqEngineType.Equalizer).firstOrNull { it in available }

/** What the active EQ engine can do. Levels in millibels (1 dB = 100 mB), frequencies in Hz. */
data class EqualizerCapabilities(
    val centerFrequenciesHz: List<Int>,
    val minLevelMillibel: Int,
    val maxLevelMillibel: Int,
    val engine: EqEngineType = EqEngineType.Equalizer,
    /** Band counts the user can choose between; empty when the layout is fixed by the device. */
    val bandCountOptions: List<Int> = emptyList(),
    /** Null when the engine has no preamp. */
    val preampRangeMillibel: IntRange? = null,
    val supportsLimiter: Boolean = false,
    /** True when the engine can set each channel's level (left / right balance). */
    val supportsBalance: Boolean = false,
) {
    val bandCount: Int get() = centerFrequenciesHz.size

    companion object {
        /** Android reports Equalizer center frequencies in milliHertz. */
        fun milliHertzToHertz(milliHertz: Int): Int = (milliHertz + 500) / 1_000
    }
}

/**
 * Band layout used with `DynamicsProcessing`. Unlike the legacy Equalizer, the app defines the
 * bands and gain range itself, so they are the same on every device.
 */
object DynamicsProcessingLayout {
    const val DEFAULT_BAND_COUNT = 10
    val BAND_COUNT_OPTIONS = listOf(5, 10)

    const val MIN_LEVEL_MILLIBEL = -1_200
    const val MAX_LEVEL_MILLIBEL = 1_200
    val PREAMP_RANGE_MILLIBEL = -1_200..600

    /** Upper edge of the highest band; content above it is left unchanged. */
    const val MAX_CUTOFF_HZ = 20_000f

    private val TEN_BANDS = listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)

    // Every other ISO octave band, so 5- and 10-band curves line up.
    private val FIVE_BANDS = listOf(62, 250, 1_000, 4_000, 16_000)

    /**
     * Bands of the headphone correction stage (Post-EQ): the 31 ISO third-octave bands, fine
     * enough to follow AutoEq filters. Fixed, so importing or removing a correction never needs a
     * new effect.
     */
    val CORRECTION_BANDS_HZ = listOf(
        20, 25, 32, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800,
        1_000, 1_250, 1_600, 2_000, 2_500, 3_150, 4_000, 5_000, 6_300, 8_000, 10_000, 12_500, 16_000, 20_000,
    )

    fun normalizeBandCount(bandCount: Int): Int =
        if (bandCount in BAND_COUNT_OPTIONS) bandCount else DEFAULT_BAND_COUNT

    fun centerFrequencies(bandCount: Int): List<Int> =
        if (normalizeBandCount(bandCount) == 5) FIVE_BANDS else TEN_BANDS

    fun capabilities(bandCount: Int) = EqualizerCapabilities(
        centerFrequenciesHz = centerFrequencies(bandCount),
        minLevelMillibel = MIN_LEVEL_MILLIBEL,
        maxLevelMillibel = MAX_LEVEL_MILLIBEL,
        engine = EqEngineType.DynamicsProcessing,
        bandCountOptions = BAND_COUNT_OPTIONS,
        preampRangeMillibel = PREAMP_RANGE_MILLIBEL,
        supportsLimiter = true,
        supportsBalance = true,
    )

    /**
     * `DynamicsProcessing` EQ bands are defined by their upper cutoff frequency. Each band ends at
     * the geometric mean of its center and the next center, so every center sits in the middle of
     * its band on a log scale; the last band ends at [MAX_CUTOFF_HZ].
     */
    fun cutoffFrequencies(centersHz: List<Int>): List<Float> = centersHz.mapIndexed { i, hz ->
        val next = centersHz.getOrNull(i + 1)
        if (next == null) MAX_CUTOFF_HZ else sqrt(hz.toDouble() * next).toFloat()
    }
}

/** Converts a band curve between band layouts (engine or band count changes). */
object BandCurve {
    /**
     * Resamples the curve ([fromHz], [fromLevels]) at [toHz], interpolating linearly on a log
     * frequency axis and holding the end values outside the source range. Results are rounded to
     * 0.1 dB (10 mB). Returns 0 dB for every band when the source curve is empty or malformed.
     */
    fun remap(fromHz: List<Int>, fromLevels: List<Int>, toHz: List<Int>): List<Int> {
        if (fromHz.isEmpty() || fromHz.size != fromLevels.size || fromHz.any { it <= 0 }) return List(toHz.size) { 0 }
        val points = fromHz.zip(fromLevels).sortedBy { it.first }
        return toHz.map { hz -> roundToStep(levelAt(points, hz)) }
    }

    private fun levelAt(points: List<Pair<Int, Int>>, hz: Int): Double {
        if (hz <= points.first().first) return points.first().second.toDouble()
        if (hz >= points.last().first) return points.last().second.toDouble()
        val upper = points.indexOfFirst { it.first >= hz }
        val (f0, l0) = points[upper - 1]
        val (f1, l1) = points[upper]
        val t = (ln(hz.toDouble()) - ln(f0.toDouble())) / (ln(f1.toDouble()) - ln(f0.toDouble()))
        return l0 + (l1 - l0) * t
    }

    private fun roundToStep(millibel: Double): Int = (millibel / 10.0).roundToInt() * 10
}
