// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Filter types used by AutoEq parametric results. */
enum class FilterType { Peak, LowShelf, HighShelf }

/** One parametric filter. Frequencies in Hz, gain in dB. */
data class ParametricFilter(
    val type: FilterType,
    val frequencyHz: Double,
    val gainDb: Double,
    val q: Double,
) {
    /**
     * Magnitude response in dB at [frequencyHz], for the biquad from the RBJ Audio EQ Cookbook at
     * [SAMPLE_RATE_HZ] (the same filters Equalizer APO and AutoEq use).
     */
    fun responseDb(atHz: Double): Double {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * frequencyHz / SAMPLE_RATE_HZ
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2 * q)
        val sqrtA2Alpha = 2 * sqrt(a) * alpha
        val (b, aCoef) = when (type) {
            FilterType.Peak -> doubleArrayOf(1 + alpha * a, -2 * cosW0, 1 - alpha * a) to
                doubleArrayOf(1 + alpha / a, -2 * cosW0, 1 - alpha / a)
            FilterType.LowShelf -> doubleArrayOf(
                a * ((a + 1) - (a - 1) * cosW0 + sqrtA2Alpha),
                2 * a * ((a - 1) - (a + 1) * cosW0),
                a * ((a + 1) - (a - 1) * cosW0 - sqrtA2Alpha),
            ) to doubleArrayOf(
                (a + 1) + (a - 1) * cosW0 + sqrtA2Alpha,
                -2 * ((a - 1) + (a + 1) * cosW0),
                (a + 1) + (a - 1) * cosW0 - sqrtA2Alpha,
            )
            FilterType.HighShelf -> doubleArrayOf(
                a * ((a + 1) + (a - 1) * cosW0 + sqrtA2Alpha),
                -2 * a * ((a - 1) + (a + 1) * cosW0),
                a * ((a + 1) + (a - 1) * cosW0 - sqrtA2Alpha),
            ) to doubleArrayOf(
                (a + 1) - (a - 1) * cosW0 + sqrtA2Alpha,
                2 * ((a - 1) - (a + 1) * cosW0),
                (a + 1) - (a - 1) * cosW0 - sqrtA2Alpha,
            )
        }
        val w = 2 * PI * atHz / SAMPLE_RATE_HZ
        return 10 * log10(squaredMagnitude(b, w) / squaredMagnitude(aCoef, w))
    }

    private fun squaredMagnitude(c: DoubleArray, w: Double): Double {
        val re = c[0] + c[1] * cos(w) + c[2] * cos(2 * w)
        val im = c[1] * sin(w) + c[2] * sin(2 * w)
        return re * re + im * im
    }

    companion object {
        const val SAMPLE_RATE_HZ = 48_000.0
    }
}

/**
 * A headphone correction curve: a set of parametric filters and the preamp that keeps it from
 * clipping, as published by AutoEq for a given headphone model. Applied after the user's EQ, so
 * presets and band changes never replace it.
 */
data class HeadphoneCorrection(
    /** Shown to the user, usually the headphone model. */
    val name: String,
    val preampDb: Double,
    val filters: List<ParametricFilter>,
) {
    val preampMillibel: Int get() = (preampDb * 100).roundToInt()

    /** Combined response of all filters in dB, without the preamp. */
    fun responseDb(atHz: Double): Double = filters.sumOf { it.responseDb(atHz) }

    /** The response sampled at [frequenciesHz] in millibels, rounded to 0.1 dB, without the preamp. */
    fun levelsMillibel(frequenciesHz: List<Int>): List<Int> =
        frequenciesHz.map { hz -> (responseDb(hz.toDouble()) * 10).roundToInt() * 10 }
}
