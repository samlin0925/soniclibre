// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/**
 * Curves of the built-in presets as "frequency -> gain", independent of any device or engine
 * (see prompts/06_PRESETS_STORAGE.md in commit 7d0538c). Applied by remapping onto the active engine's bands with [BandCurve].
 *
 * Values are the starting points from the spec (max +6 dB to limit clipping) and still need
 * fine-tuning by ear on real devices.
 */
object BuiltInPresetCurves {
    /** ISO octave bands the curves are defined at. */
    val FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)

    /** Gains in millibels (1 dB = 100 mB) at [FREQUENCIES_HZ]. */
    fun levelsMillibel(preset: BuiltInPreset): List<Int> = when (preset) {
        BuiltInPreset.Flat -> db(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
        BuiltInPreset.Normal -> db(2, 1.5, 1, 0, 0, 0, 0, 0.5, 1, 1.5)
        BuiltInPreset.BassBoost -> db(6, 5, 4, 2, 0, 0, 0, 0, 0, 0)
        BuiltInPreset.TrebleBoost -> db(0, 0, 0, 0, 0, 0, 2, 4, 5, 6)
        BuiltInPreset.Vocal -> db(-2, -2, -1, 0, 2, 3, 3, 2, 0, -1)
        BuiltInPreset.Rock -> db(4, 3, 2, 0, -1, -1, 0, 2, 3, 4)
        BuiltInPreset.Pop -> db(-1, 0, 1, 2, 3, 3, 2, 1, 0, -1)
        BuiltInPreset.Classical -> db(3, 2, 1, 0, 0, 0, -1, 1, 2, 3)
        BuiltInPreset.Jazz -> db(3, 2, 1, 1, -1, -1, 0, 1, 2, 3)
        BuiltInPreset.Dance -> db(5, 4, 2, 0, 0, -1, 0, 2, 3, 3)
        BuiltInPreset.Acoustic -> db(3, 2, 1, 1, 1, 1, 2, 2, 2, 1)
        BuiltInPreset.Podcast -> db(-4, -3, -1, 0, 2, 3, 3, 2, 0, -2)
    }

    private fun db(vararg values: Number): List<Int> = values.map { Math.round(it.toDouble() * 100).toInt() }
}

/** Finds a built-in preset by its stable ID, or null for custom presets. */
fun builtInPresetFor(presetId: String): BuiltInPreset? = BuiltInPreset.entries.firstOrNull { it.id == presetId }
