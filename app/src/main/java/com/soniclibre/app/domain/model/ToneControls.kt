// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Bass / treble tone controls and left / right balance, like the knobs on an amplifier.
 *
 * Bass and treble are shelving filters applied after the user's EQ (together with the headphone
 * correction, see [PostEq]), so choosing a preset never changes them. Balance turns the opposite
 * channel down; the side it moves towards stays at full level.
 */
object ToneControls {
    const val MIN_LEVEL_MILLIBEL = -1_200
    const val MAX_LEVEL_MILLIBEL = 1_200
    val LEVEL_RANGE_MILLIBEL = MIN_LEVEL_MILLIBEL..MAX_LEVEL_MILLIBEL

    /** Tone levels move in 0.5 dB steps. */
    const val LEVEL_STEP_MILLIBEL = 50

    /**
     * Shelf midpoints (half the gain). Bass reaches its full gain an octave or two below, treble
     * an octave or two above, so the midrange (voices) is left mostly unchanged.
     */
    const val BASS_SHELF_HZ = 150.0
    const val TREBLE_SHELF_HZ = 6_000.0

    /** Butterworth-like slope (shelf slope S = 1): no bump around the corner. */
    const val SHELF_Q = 0.707

    /** -100 = left only, 0 = centered, +100 = right only. */
    const val MAX_BALANCE = 100
    val BALANCE_RANGE = -MAX_BALANCE..MAX_BALANCE

    /** Gain of a side turned all the way down: inaudible, without an infinite value. */
    const val MUTED_MILLIBEL = -6_000

    fun clampLevel(millibel: Int): Int =
        ((millibel.toDouble() / LEVEL_STEP_MILLIBEL).roundToInt() * LEVEL_STEP_MILLIBEL).coerceIn(LEVEL_RANGE_MILLIBEL)

    fun clampBalance(balance: Int): Int = balance.coerceIn(BALANCE_RANGE)

    /** The shelving filters for [bassMillibel] and [trebleMillibel]; a level of 0 adds none. */
    fun filters(bassMillibel: Int, trebleMillibel: Int): List<ParametricFilter> = listOfNotNull(
        shelf(FilterType.LowShelf, BASS_SHELF_HZ, bassMillibel),
        shelf(FilterType.HighShelf, TREBLE_SHELF_HZ, trebleMillibel),
    )

    private fun shelf(type: FilterType, hz: Double, millibel: Int): ParametricFilter? =
        if (millibel == 0) null else ParametricFilter(type, hz, millibel / 100.0, SHELF_Q)

    /**
     * Gain of the left ([right] false) or right channel for [balance], in millibels: 0 for the
     * side the balance moves towards, and a linear fade of the amplitude for the other side
     * (half way is -6 dB), down to [MUTED_MILLIBEL] at the end.
     */
    fun channelGainMillibel(balance: Int, right: Boolean): Int {
        val b = clampBalance(balance)
        val towardsOther = if (right) -b else b
        if (towardsOther <= 0) return 0
        val amplitude = 1.0 - towardsOther.toDouble() / MAX_BALANCE
        if (amplitude <= 0.0) return MUTED_MILLIBEL
        return (2_000 * log10(amplitude)).roundToInt().coerceAtLeast(MUTED_MILLIBEL)
    }
}

/**
 * Everything applied after the user's EQ: the headphone correction (with its preamp) and the
 * bass / treble shelves. Engines with a separate stage run it there; others fold it into their
 * bands.
 */
data class PostEq(
    val correction: HeadphoneCorrection? = null,
    val bassMillibel: Int = 0,
    val trebleMillibel: Int = 0,
) {
    /** True when it changes nothing, so the stage can be bypassed. */
    val isFlat: Boolean get() = correction == null && bassMillibel == 0 && trebleMillibel == 0

    /** The correction's preamp; the tone controls have none. */
    val preampMillibel: Int get() = correction?.preampMillibel ?: 0

    private val toneFilters: List<ParametricFilter> get() = ToneControls.filters(bassMillibel, trebleMillibel)

    /** The combined response sampled at [frequenciesHz] in millibels, rounded to 0.1 dB, without the preamp. */
    fun levelsMillibel(frequenciesHz: List<Int>): List<Int> {
        val filters = toneFilters
        return frequenciesHz.map { hz ->
            val db = (correction?.responseDb(hz.toDouble()) ?: 0.0) + filters.sumOf { it.responseDb(hz.toDouble()) }
            (db * 10).roundToInt() * 10
        }
    }
}
