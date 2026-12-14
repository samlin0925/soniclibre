// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.AutoEqFile
import com.soniclibre.app.domain.model.CorrectionSource
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.FilterType
import com.soniclibre.app.domain.model.HeadphoneCorrection
import com.soniclibre.app.domain.model.OutputDevice
import com.soniclibre.app.domain.model.OutputKind
import com.soniclibre.app.domain.model.OutputProfiles
import com.soniclibre.app.domain.model.ParametricFilter
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import com.soniclibre.app.domain.model.SavedOutput
import com.soniclibre.app.domain.model.cleanOutputName
import com.soniclibre.app.domain.model.deviceEq
import com.soniclibre.app.domain.model.withDeviceEq
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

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
    val correction: StoredCorrection? = null,
    val correctionEnabled: Boolean = true,
    /** Null in files written before the setting existed: on when a correction was imported. */
    val correctionFeatureEnabled: Boolean? = null,
    val bassMillibel: Int = 0,
    val trebleMillibel: Int = 0,
    val balance: Int = 0,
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
            correction = correction?.toDomain(),
            correctionEnabled = correctionEnabled,
            correctionFeatureEnabled = correctionFeatureEnabled ?: (correction != null),
        ).withBassBoostStrength(bassBoostStrength).withVirtualizerStrength(virtualizerStrength)
            .withBass(bassMillibel).withTreble(trebleMillibel).withBalance(balance)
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
            correction = settings.correction?.let(StoredCorrection::fromDomain),
            correctionEnabled = settings.correctionEnabled,
            correctionFeatureEnabled = settings.correctionFeatureEnabled,
            bassMillibel = settings.bassMillibel,
            trebleMillibel = settings.trebleMillibel,
            balance = settings.balance,
        )
    }
}

/** A headphone correction; filter types by enum name. Invalid ones read as no correction. */
@Serializable
internal data class StoredCorrection(
    val name: String,
    val preampDb: Double = 0.0,
    val filters: List<StoredFilter> = emptyList(),
    val fileName: String? = null,
    /** Epoch milliseconds; null in files written before the source was recorded. */
    val importedAt: Long? = null,
    val fileModifiedAt: Long? = null,
    val checkedAt: Long? = null,
) {
    fun toDomain(): HeadphoneCorrection? {
        val parsed = filters.map { it.toDomain() ?: return null }
        if (parsed.isEmpty() || parsed.size > AutoEqFile.MAX_FILTERS) return null
        if (abs(preampDb) > AutoEqFile.MAX_ABS_GAIN_DB) return null
        val source = importedAt?.takeIf { it > 0 }?.let { imported ->
            CorrectionSource(
                fileName = fileName?.take(MAX_FILE_NAME_LENGTH),
                importedAtMillis = imported,
                fileModifiedAtMillis = fileModifiedAt?.takeIf { it > 0 },
                checkedAtMillis = checkedAt?.takeIf { it > 0 },
            )
        }
        return HeadphoneCorrection(name.take(AutoEqFile.MAX_NAME_LENGTH), preampDb, parsed, source)
    }

    companion object {
        private const val MAX_FILE_NAME_LENGTH = 255

        fun fromDomain(correction: HeadphoneCorrection) = StoredCorrection(
            name = correction.name,
            preampDb = correction.preampDb,
            filters = correction.filters.map { StoredFilter(it.type.name, it.frequencyHz, it.gainDb, it.q) },
            fileName = correction.source?.fileName,
            importedAt = correction.source?.importedAtMillis,
            fileModifiedAt = correction.source?.fileModifiedAtMillis,
            checkedAt = correction.source?.checkedAtMillis,
        )
    }
}

@Serializable
internal data class StoredFilter(val type: String, val frequencyHz: Double, val gainDb: Double, val q: Double) {
    fun toDomain(): ParametricFilter? {
        val filterType = FilterType.entries.firstOrNull { it.name == type } ?: return null
        val filter = ParametricFilter(filterType, frequencyHz, gainDb, q)
        val valid = frequencyHz in AutoEqFile.MIN_FREQUENCY_HZ..AutoEqFile.MAX_FREQUENCY_HZ &&
            abs(gainDb) <= AutoEqFile.MAX_ABS_GAIN_DB && q in AutoEqFile.MIN_Q..AutoEqFile.MAX_Q
        return filter.takeIf { valid }
    }
}

/** "Remember the EQ for each output device" (`datastore/output_profiles.json`). */
@Serializable
internal data class StoredOutputProfiles(
    val schemaVersion: Int = SCHEMA_VERSION,
    val enabled: Boolean = false,
    val current: StoredOutputDevice? = null,
    val devices: List<StoredSavedOutput> = emptyList(),
) {
    /** Unreadable devices are dropped; the rest are kept. */
    fun toDomain(): OutputProfiles = OutputProfiles(
        enabled = enabled,
        current = current?.toDomain(),
        saved = devices.mapNotNull { it.toDomain() }.associateBy { it.device.key },
    )

    companion object {
        const val SCHEMA_VERSION = 1

        fun fromDomain(profiles: OutputProfiles) = StoredOutputProfiles(
            enabled = profiles.enabled,
            current = profiles.current?.let(StoredOutputDevice::fromDomain),
            devices = profiles.saved.values.map(StoredSavedOutput::fromDomain),
        )
    }
}

@Serializable
internal data class StoredOutputDevice(val kind: String, val name: String? = null) {
    /** Names are cleaned again so entries saved with a system marker match the device. */
    fun toDomain(): OutputDevice? =
        OutputKind.entries.firstOrNull { it.name == kind }?.let { OutputDevice(it, cleanOutputName(name)) }

    companion object {
        fun fromDomain(device: OutputDevice) = StoredOutputDevice(device.kind.name, device.name)
    }
}

/** The per-device EQ reuses the EQ state format; its global fields are ignored. */
@Serializable
internal data class StoredSavedOutput(val device: StoredOutputDevice, val eq: StoredEqState) {
    fun toDomain(): SavedOutput? {
        val outputDevice = device.toDomain() ?: return null
        return SavedOutput(outputDevice, eq.toDomain().deviceEq())
    }

    companion object {
        fun fromDomain(saved: SavedOutput) = StoredSavedOutput(
            device = StoredOutputDevice.fromDomain(saved.device),
            eq = StoredEqState.fromDomain(EffectSettings().withDeviceEq(saved.eq)),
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
