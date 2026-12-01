// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** Built-in presets. Display names come from string resources; curves are in [BuiltInPresetCurves]. */
enum class BuiltInPreset(val id: String) {
    Flat("builtin.flat"),
    Normal("builtin.normal"),
    BassBoost("builtin.bass_boost"),
    TrebleBoost("builtin.treble_boost"),
    Vocal("builtin.vocal"),
    Rock("builtin.rock"),
    Pop("builtin.pop"),
    Classical("builtin.classical"),
    Jazz("builtin.jazz"),
    Dance("builtin.dance"),
    Acoustic("builtin.acoustic"),
    Podcast("builtin.podcast"),
}

sealed interface Preset {
    val id: String

    data class BuiltIn(val preset: BuiltInPreset) : Preset {
        override val id: String get() = preset.id
    }

    /** A user preset: a device-independent curve, remapped to the active bands when applied. */
    data class Custom(override val id: String, val name: String, val curve: PresetCurve) : Preset
}

/**
 * An EQ curve as frequency (Hz) / level (mB) points plus a preamp, independent of any device
 * band layout. Bass Boost, Virtualizer and the limiter are global settings, not part of a preset.
 */
data class PresetCurve(
    val frequenciesHz: List<Int>,
    val levelsMillibel: List<Int>,
    val preampMillibel: Int = 0,
)

/**
 * Pure list operations for custom presets, shared by the repositories and unit tested. Every
 * function returns the new list and leaves the input unchanged.
 */
object CustomPresets {
    fun add(list: List<Preset.Custom>, preset: Preset.Custom): List<Preset.Custom> = list + preset

    fun rename(list: List<Preset.Custom>, presetId: String, newName: String): List<Preset.Custom> =
        list.map { if (it.id == presetId) it.copy(name = newName) else it }

    fun updateCurve(list: List<Preset.Custom>, presetId: String, curve: PresetCurve): List<Preset.Custom> =
        list.map { if (it.id == presetId) it.copy(curve = curve) else it }

    fun delete(list: List<Preset.Custom>, presetId: String): List<Preset.Custom> = list.filterNot { it.id == presetId }

    /** Puts [preset] back at [index] (clamped); no-op when a preset with that ID exists. */
    fun restore(list: List<Preset.Custom>, preset: Preset.Custom, index: Int): List<Preset.Custom> =
        if (list.any { it.id == preset.id }) list else list.toMutableList().apply { add(index.coerceIn(0, size), preset) }
}
