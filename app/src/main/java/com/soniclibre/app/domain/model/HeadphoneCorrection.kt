// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import kotlin.math.PI
import kotlin.math.abs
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
    /** Where and when the file came from; null for corrections saved before this was recorded. */
    val source: CorrectionSource? = null,
) {
    val preampMillibel: Int get() = (preampDb * 100).roundToInt()

    /** True when both apply the same sound: same preamp and filters, names and [source] aside. */
    fun sameCurveAs(other: HeadphoneCorrection): Boolean =
        filters.size == other.filters.size && preampDb.near(other.preampDb) &&
            filters.indices.all { filters[it].sameAs(other.filters[it]) }

    /** Filters that differ from [other] position by position, counting added or removed ones. */
    fun changedFilterCount(other: HeadphoneCorrection): Int {
        val common = minOf(filters.size, other.filters.size)
        return (0 until common).count { !filters[it].sameAs(other.filters[it]) } + abs(filters.size - other.filters.size)
    }

    /** Combined response of all filters in dB, without the preamp. */
    fun responseDb(atHz: Double): Double = filters.sumOf { it.responseDb(atHz) }

    /** The response sampled at [frequenciesHz] in millibels, rounded to 0.1 dB, without the preamp. */
    fun levelsMillibel(frequenciesHz: List<Int>): List<Int> =
        frequenciesHz.map { hz -> (responseDb(hz.toDouble()) * 10).roundToInt() * 10 }
}

/**
 * Where an imported correction came from, shown so the user can tell which download is in use.
 * Times are epoch milliseconds.
 */
data class CorrectionSource(
    /** File name as the provider showed it; null for shared text. */
    val fileName: String?,
    val importedAtMillis: Long,
    /** The file's last-modified time, when the provider reports one. */
    val fileModifiedAtMillis: Long? = null,
    /** Last time the same curve was imported again, i.e. found to be unchanged. */
    val checkedAtMillis: Long? = null,
)

/** What importing a file would change, so a re-download tells the user whether AutoEq updated it. */
sealed interface CorrectionComparison {
    /** No correction yet. */
    data object New : CorrectionComparison

    /** Same curve as the current one: nothing to update. */
    data object Same : CorrectionComparison

    /** The same headphones with a different curve, i.e. an updated AutoEq result. */
    data class Updated(
        val preampBeforeMillibel: Int,
        val preampAfterMillibel: Int,
        val changedFilters: Int,
    ) : CorrectionComparison {
        val preampChanged: Boolean get() = preampBeforeMillibel != preampAfterMillibel
    }

    /** A file for other headphones; replaces [currentName]. */
    data class OtherHeadphones(val currentName: String) : CorrectionComparison

    companion object {
        /**
         * Compares [incoming] with [current]. Names are compared ignoring case; a file without a
         * usable name ([AutoEqFile.UNNAMED], e.g. shared text) is taken as the same headphones.
         */
        fun of(current: HeadphoneCorrection?, incoming: HeadphoneCorrection): CorrectionComparison = when {
            current == null -> New
            incoming.sameCurveAs(current) -> Same
            current.name.equals(incoming.name, ignoreCase = true) ||
                incoming.name == AutoEqFile.UNNAMED || current.name == AutoEqFile.UNNAMED -> Updated(
                preampBeforeMillibel = current.preampMillibel,
                preampAfterMillibel = incoming.preampMillibel,
                changedFilters = incoming.changedFilterCount(current),
            )
            else -> OtherHeadphones(current.name)
        }
    }
}

/** AutoEq files give two decimals; anything closer is the same value. */
private const val TOLERANCE = 0.005

private fun Double.near(other: Double) = abs(this - other) < TOLERANCE

private fun ParametricFilter.sameAs(other: ParametricFilter) =
    type == other.type && frequencyHz.near(other.frequencyHz) && gainDb.near(other.gainDb) && q.near(other.q)
