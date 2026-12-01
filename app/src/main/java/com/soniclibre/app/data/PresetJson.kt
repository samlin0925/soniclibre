// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import com.soniclibre.app.domain.model.PresetNameValidator
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * The preset exchange file (`"format": "soniclibre-presets"`), shared between devices and app
 * versions. Points are Hz / dB, so presets move between devices with different bands.
 *
 * Bass Boost / Virtualizer strengths are accepted (and range-checked) for compatibility but not
 * used: presets hold only the EQ curve and preamp. Unknown fields are ignored.
 */
@Serializable
internal data class PresetFile(
    val format: String? = null,
    val schemaVersion: Int? = null,
    val appVersion: String? = null,
    val exportedAt: String? = null,
    val presets: List<PresetFileEntry>? = null,
)

@Serializable
internal data class PresetFileEntry(
    val name: String? = null,
    val points: List<PresetFilePoint>? = null,
    val preampDb: Double? = null,
    val bassBoostStrength: Int? = null,
    val virtualizerStrength: Int? = null,
)

@Serializable
internal data class PresetFilePoint(val frequencyHz: Double? = null, val gainDb: Double? = null)

/** A preset read from a file, validated, not yet stored. */
data class ImportedPreset(val name: String, val curve: PresetCurve)

/** Why one preset in a file was skipped. */
enum class PresetRejection { MissingName, NameTooLong, NoPoints, TooManyPoints, BadFrequency, DuplicateFrequency, BadGain, BadPreamp, BadStrength }

data class RejectedPreset(val position: Int, val name: String?, val reason: PresetRejection)

sealed interface PresetFileResult {
    data class Success(val presets: List<ImportedPreset>, val rejected: List<RejectedPreset>) : PresetFileResult

    data class Failure(val reason: Reason) : PresetFileResult

    enum class Reason { TooLarge, NotJson, WrongFormat, UnsupportedVersion, NoPresets, TooManyPresets }
}

object PresetJson {
    const val FORMAT = "soniclibre-presets"
    const val SCHEMA_VERSION = 1
    const val MAX_FILE_BYTES = 1_000_000
    const val MAX_PRESETS = 500
    const val MIN_POINTS = 1
    const val MAX_POINTS = 31
    val FREQUENCY_RANGE_HZ = 20.0..20_000.0
    val GAIN_RANGE_DB = -30.0..30.0
    val STRENGTH_RANGE = 0..1_000

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        explicitNulls = false
        isLenient = false
    }

    fun encode(presets: List<Preset.Custom>, appVersion: String, exportedAt: String): String {
        val file = PresetFile(
            format = FORMAT,
            schemaVersion = SCHEMA_VERSION,
            appVersion = appVersion,
            exportedAt = exportedAt,
            presets = presets.map { preset ->
                PresetFileEntry(
                    name = preset.name,
                    points = preset.curve.frequenciesHz.zip(preset.curve.levelsMillibel) { hz, mb ->
                        PresetFilePoint(frequencyHz = hz.toDouble(), gainDb = mb / 100.0)
                    },
                    preampDb = preset.curve.preampMillibel / 100.0,
                )
            },
        )
        return json.encodeToString(PresetFile.serializer(), file)
    }

    /** Never throws: every problem becomes a [PresetFileResult.Failure] or a [RejectedPreset]. */
    fun decode(text: String): PresetFileResult {
        if (text.encodeToByteArray().size > MAX_FILE_BYTES) return PresetFileResult.Failure(PresetFileResult.Reason.TooLarge)
        val file = try {
            json.decodeFromString(PresetFile.serializer(), text)
        } catch (e: SerializationException) {
            return PresetFileResult.Failure(PresetFileResult.Reason.NotJson)
        } catch (e: IllegalArgumentException) {
            return PresetFileResult.Failure(PresetFileResult.Reason.NotJson)
        }
        if (file.format != FORMAT) return PresetFileResult.Failure(PresetFileResult.Reason.WrongFormat)
        val version = file.schemaVersion
        if (version == null || version < 1 || version > SCHEMA_VERSION) {
            return PresetFileResult.Failure(PresetFileResult.Reason.UnsupportedVersion)
        }
        val entries = file.presets.orEmpty()
        if (entries.isEmpty()) return PresetFileResult.Failure(PresetFileResult.Reason.NoPresets)
        if (entries.size > MAX_PRESETS) return PresetFileResult.Failure(PresetFileResult.Reason.TooManyPresets)

        val valid = mutableListOf<ImportedPreset>()
        val rejected = mutableListOf<RejectedPreset>()
        entries.forEachIndexed { index, entry ->
            when (val result = validate(entry)) {
                is EntryResult.Ok -> valid += result.preset
                is EntryResult.Bad -> rejected += RejectedPreset(index + 1, entry.name?.trim()?.ifEmpty { null }, result.reason)
            }
        }
        return PresetFileResult.Success(valid, rejected)
    }

    private sealed interface EntryResult {
        data class Ok(val preset: ImportedPreset) : EntryResult
        data class Bad(val reason: PresetRejection) : EntryResult
    }

    private fun validate(entry: PresetFileEntry): EntryResult {
        val name = entry.name?.trim().orEmpty()
        if (name.isEmpty()) return EntryResult.Bad(PresetRejection.MissingName)
        if (name.length > PresetNameValidator.MAX_LENGTH) return EntryResult.Bad(PresetRejection.NameTooLong)

        val points = entry.points.orEmpty()
        if (points.size < MIN_POINTS) return EntryResult.Bad(PresetRejection.NoPoints)
        if (points.size > MAX_POINTS) return EntryResult.Bad(PresetRejection.TooManyPoints)
        if (points.any { it.frequencyHz == null || it.frequencyHz !in FREQUENCY_RANGE_HZ }) {
            return EntryResult.Bad(PresetRejection.BadFrequency)
        }
        if (points.any { it.gainDb == null || it.gainDb !in GAIN_RANGE_DB }) return EntryResult.Bad(PresetRejection.BadGain)
        val preampDb = entry.preampDb ?: 0.0
        if (preampDb !in GAIN_RANGE_DB) return EntryResult.Bad(PresetRejection.BadPreamp)
        if (listOfNotNull(entry.bassBoostStrength, entry.virtualizerStrength).any { it !in STRENGTH_RANGE }) {
            return EntryResult.Bad(PresetRejection.BadStrength)
        }

        val sorted = points.map { it.frequencyHz!!.roundToInt() to (it.gainDb!! * 100).roundToInt() }.sortedBy { it.first }
        if (sorted.map { it.first }.distinct().size != sorted.size) return EntryResult.Bad(PresetRejection.DuplicateFrequency)
        return EntryResult.Ok(
            ImportedPreset(
                name = name,
                curve = PresetCurve(
                    frequenciesHz = sorted.map { it.first },
                    levelsMillibel = sorted.map { it.second },
                    preampMillibel = (preampDb * 100).roundToInt(),
                ),
            ),
        )
    }
}
