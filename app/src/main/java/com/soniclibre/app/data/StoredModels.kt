// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * On-disk formats (JSON in DataStore files under `datastore/`).
 *
 * Versioning: every file has `schemaVersion`. New optional fields get defaults and keep the
 * version; unknown fields are ignored, so an older app can read a newer file. A breaking change
 * bumps the version and adds a migration in the `toDomain` mapping (read the old shape, convert).
 * A file that cannot be parsed at all is replaced by defaults (see [JsonSerializer]).
 */
internal val StorageJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

/** The user's EQ state (`datastore/eq_state.json`). The connection mode is stored elsewhere. */
@Serializable
internal data class StoredEqState(
    val schemaVersion: Int = SCHEMA_VERSION,
    val equalizerEnabled: Boolean = true,
    val bandFrequenciesHz: List<Int> = emptyList(),
    val bandLevelsMillibel: List<Int> = emptyList(),
    val preampMillibel: Int = 0,
    val limiterEnabled: Boolean = true,
    val dynamicsBandCount: Int? = null,
    /** Debug engine override by enum name; null or unknown means automatic. */
    val preferredEngine: String? = null,
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 0,
    val virtualizerEnabled: Boolean = false,
    val virtualizerStrength: Int = 0,
    val selectedPresetId: String? = null,
    val isModified: Boolean = false,
) {
    /** Values are only trusted as far as the domain allows; the controller fits them to the engine. */
    fun toDomain(): EffectSettings {
        val defaults = EffectSettings()
        val curveValid = bandFrequenciesHz.size == bandLevelsMillibel.size && bandFrequenciesHz.all { it > 0 }
        return defaults.copy(
            equalizerEnabled = equalizerEnabled,
            bandFrequenciesHz = if (curveValid) bandFrequenciesHz else emptyList(),
            bandLevels = if (curveValid) bandLevelsMillibel else emptyList(),
            preampMillibel = preampMillibel,
            limiterEnabled = limiterEnabled,
            dynamicsBandCount = dynamicsBandCount ?: defaults.dynamicsBandCount,
            preferredEngine = EqEngineType.entries.firstOrNull { it.name == preferredEngine },
            bassBoostEnabled = bassBoostEnabled,
            virtualizerEnabled = virtualizerEnabled,
            selectedPresetId = selectedPresetId,
            isModified = isModified,
        ).withBassBoostStrength(bassBoostStrength).withVirtualizerStrength(virtualizerStrength)
    }

    companion object {
        const val SCHEMA_VERSION = 1

        fun fromDomain(settings: EffectSettings) = StoredEqState(
            equalizerEnabled = settings.equalizerEnabled,
            bandFrequenciesHz = settings.bandFrequenciesHz,
            bandLevelsMillibel = settings.bandLevels,
            preampMillibel = settings.preampMillibel,
            limiterEnabled = settings.limiterEnabled,
            dynamicsBandCount = settings.dynamicsBandCount,
            preferredEngine = settings.preferredEngine?.name,
            bassBoostEnabled = settings.bassBoostEnabled,
            bassBoostStrength = settings.bassBoostStrength,
            virtualizerEnabled = settings.virtualizerEnabled,
            virtualizerStrength = settings.virtualizerStrength,
            selectedPresetId = settings.selectedPresetId,
            isModified = settings.isModified,
        )
    }
}

/** Custom presets (`datastore/presets.json`), in the user's order. */
@Serializable
internal data class StoredPresets(
    val schemaVersion: Int = SCHEMA_VERSION,
    val presets: List<StoredPreset> = emptyList(),
) {
    /** Drops malformed entries instead of failing the whole list. */
    fun toDomain(): List<Preset.Custom> = presets.mapNotNull { it.toDomain() }

    companion object {
        const val SCHEMA_VERSION = 1

        fun fromDomain(presets: List<Preset.Custom>) = StoredPresets(presets = presets.map(StoredPreset::fromDomain))
    }
}

@Serializable
internal data class StoredPreset(
    val id: String,
    val name: String,
    val frequenciesHz: List<Int>,
    val levelsMillibel: List<Int>,
    val preampMillibel: Int = 0,
) {
    fun toDomain(): Preset.Custom? {
        if (id.isBlank() || name.isBlank()) return null
        if (frequenciesHz.isEmpty() || frequenciesHz.size != levelsMillibel.size || frequenciesHz.any { it <= 0 }) return null
        return Preset.Custom(id, name, PresetCurve(frequenciesHz, levelsMillibel, preampMillibel))
    }

    companion object {
        fun fromDomain(preset: Preset.Custom) = StoredPreset(
            id = preset.id,
            name = preset.name,
            frequenciesHz = preset.curve.frequenciesHz,
            levelsMillibel = preset.curve.levelsMillibel,
            preampMillibel = preset.curve.preampMillibel,
        )
    }
}
