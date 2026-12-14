// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.ConnectionMode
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoredModelsTest {

    private val settings = EffectSettings(
        equalizerEnabled = false,
        bandFrequenciesHz = listOf(62, 250, 1_000, 4_000, 16_000),
        bandLevels = listOf(300, -150, 0, 450, -1_200),
        preampMillibel = -300,
        limiterEnabled = false,
        dynamicsBandCount = 5,
        preferredEngine = EqEngineType.Equalizer,
        bassBoostEnabled = true,
        bassBoostStrength = 600,
        virtualizerEnabled = true,
        virtualizerStrength = 250,
        selectedPresetId = BuiltInPreset.Rock.id,
        isModified = true,
    )

    @Test
    fun eqState_roundTripsThroughJson() {
        val json = StorageJson.encodeToString(StoredEqState.serializer(), StoredEqState.fromDomain(settings))
        val restored = StorageJson.decodeFromString(StoredEqState.serializer(), json).toDomain()
        assertEquals(settings, restored)
    }

    @Test
    fun eqState_doesNotStoreConnectionModeOrDebugFlags() {
        val s = settings.copy(connectionMode = ConnectionMode.AppSessionsOnly, simulateGlobalUnsupported = true)
        val restored = StoredEqState.fromDomain(s).toDomain()
        assertEquals(ConnectionMode.Auto, restored.connectionMode)
        assertEquals(false, restored.simulateGlobalUnsupported)
    }

    @Test
    fun eqState_ignoresUnknownFieldsAndFillsMissingOnes() {
        val json = """{"schemaVersion":1,"equalizerEnabled":false,"futureField":{"a":1}}"""
        val restored = StorageJson.decodeFromString(StoredEqState.serializer(), json).toDomain()
        assertEquals(false, restored.equalizerEnabled)
        assertEquals(EffectSettings().limiterEnabled, restored.limiterEnabled)
        assertEquals(EffectSettings().dynamicsBandCount, restored.dynamicsBandCount)
    }

    @Test
    fun eqState_dropsMalformedCurveAndClampsStrengths() {
        val stored = StoredEqState(
            bandFrequenciesHz = listOf(60, 230),
            bandLevelsMillibel = listOf(100),
            bassBoostStrength = 5_000,
            virtualizerStrength = -3,
            preferredEngine = "NoSuchEngine",
        )
        val restored = stored.toDomain()
        assertTrue(restored.bandFrequenciesHz.isEmpty())
        assertTrue(restored.bandLevels.isEmpty())
        assertEquals(1_000, restored.bassBoostStrength)
        assertEquals(0, restored.virtualizerStrength)
        assertNull(restored.preferredEngine)
    }

    @Test
    fun eqState_toneMissingInOldFilesIsNeutral_andOutOfRangeIsClamped() {
        val old = StorageJson.decodeFromString(StoredEqState.serializer(), """{"schemaVersion":1}""").toDomain()
        assertTrue(old.isToneNeutral)
        val wild = StoredEqState(bassMillibel = 5_000, trebleMillibel = -5_000, balance = 400).toDomain()
        assertEquals(1_200, wild.bassMillibel)
        assertEquals(-1_200, wild.trebleMillibel)
        assertEquals(100, wild.balance)
    }

    @Test
    fun presets_roundTripInOrder() {
        val presets = listOf(
            Preset.Custom("custom.a", "A", PresetCurve(listOf(60, 1_000), listOf(300, -200), -100)),
            Preset.Custom("custom.b", "B", PresetCurve(listOf(100), listOf(0))),
        )
        val json = StorageJson.encodeToString(StoredPresets.serializer(), StoredPresets.fromDomain(presets))
        val restored = StorageJson.decodeFromString(StoredPresets.serializer(), json).toDomain()
        assertEquals(presets, restored)
    }

    @Test
    fun presets_skipMalformedEntriesOnly() {
        val stored = StoredPresets(
            presets = listOf(
                StoredPreset("custom.ok", "OK", listOf(60), listOf(100)),
                StoredPreset("custom.mismatch", "Bad", listOf(60, 120), listOf(100)),
                StoredPreset("custom.empty", "Empty", emptyList(), emptyList()),
                StoredPreset("", "No id", listOf(60), listOf(0)),
                StoredPreset("custom.noname", " ", listOf(60), listOf(0)),
                StoredPreset("custom.zero", "Zero Hz", listOf(0), listOf(0)),
            ),
        )
        assertEquals(listOf("custom.ok"), stored.toDomain().map { it.id })
    }

    @Test
    fun correction_roundTripsInEqState() {
        val correction = HeadphoneCorrection(
            name = "HD 800",
            preampDb = -6.1,
            filters = listOf(
                ParametricFilter(FilterType.LowShelf, 105.0, 6.4, 0.7),
                ParametricFilter(FilterType.Peak, 1_928.0, 3.5, 1.28),
            ),
        )
        val withCorrection = settings.copy(correction = correction, correctionEnabled = false, correctionFeatureEnabled = true)
        val json = StorageJson.encodeToString(StoredEqState.serializer(), StoredEqState.fromDomain(withCorrection))
        assertEquals(withCorrection, StorageJson.decodeFromString(StoredEqState.serializer(), json).toDomain())

        val sourced = withCorrection.copy(
            correction = correction.copy(source = CorrectionSource("HD 800 ParametricEQ.txt", 1_000L, 900L, 2_000L)),
        )
        val sourcedJson = StorageJson.encodeToString(StoredEqState.serializer(), StoredEqState.fromDomain(sourced))
        assertEquals(sourced, StorageJson.decodeFromString(StoredEqState.serializer(), sourcedJson).toDomain())
    }

    @Test
    fun correctionFeature_missingInOldFiles_followsWhetherACorrectionWasImported() {
        val filter = """{"type":"Peak","frequencyHz":100,"gainDb":2,"q":1}"""
        val withCorrection = """{"schemaVersion":1,"correction":{"name":"x","filters":[$filter]}}"""
        val parsed = StorageJson.decodeFromString(StoredEqState.serializer(), withCorrection).toDomain()
        assertTrue(parsed.correctionFeatureEnabled)
        assertNull(parsed.correction?.source)
        assertFalse(StorageJson.decodeFromString(StoredEqState.serializer(), """{"schemaVersion":1}""").toDomain().correctionFeatureEnabled)
    }

    @Test
    fun invalidCorrection_readsAsNone() {
        val json = """{"schemaVersion":1,"correction":{"name":"x","filters":[{"type":"LowPass","frequencyHz":100,"gainDb":0,"q":1}]}}"""
        assertNull(StorageJson.decodeFromString(StoredEqState.serializer(), json).toDomain().correction)
    }

    @Test
    fun outputProfiles_roundTripThroughJson() {
        val buds = OutputDevice(OutputKind.Bluetooth, "Buds")
        val profiles = OutputProfiles(current = OutputDevice(OutputKind.Speaker, null))
            .withEnabled(true, settings)
            .onOutputChanged(buds, settings).profiles
        val json = StorageJson.encodeToString(StoredOutputProfiles.serializer(), StoredOutputProfiles.fromDomain(profiles))
        val restored = StorageJson.decodeFromString(StoredOutputProfiles.serializer(), json).toDomain()
        assertEquals(profiles.current, restored.current)
        assertEquals(profiles.enabled, restored.enabled)
        assertEquals(profiles.saved.keys, restored.saved.keys)
        assertEquals(profiles.saved.getValue(buds.key).eq, restored.saved.getValue(buds.key).eq)
    }

    @Test
    fun outputProfiles_dropUnknownDeviceKinds() {
        val json = """{"schemaVersion":1,"enabled":true,"devices":[{"device":{"kind":"Satellite"},"eq":{}}]}"""
        val restored = StorageJson.decodeFromString(StoredOutputProfiles.serializer(), json).toDomain()
        assertTrue(restored.enabled)
        assertTrue(restored.saved.isEmpty())
    }

    @Test
    fun outputProfiles_namesSavedWithASystemMarkerMatchTheDevice() {
        val json = """{"schemaVersion":1,"enabled":true,"current":{"kind":"Bluetooth","name":"dontapplycevolumeCar Kit"},""" +
            """"devices":[{"device":{"kind":"Bluetooth","name":"dontapplycevolumeCar Kit"},"eq":{}}]}"""
        val restored = StorageJson.decodeFromString(StoredOutputProfiles.serializer(), json).toDomain()
        val car = OutputDevice(OutputKind.Bluetooth, "Car Kit")
        assertEquals(car, restored.current)
        assertEquals(setOf(car.key), restored.saved.keys)
    }
}
