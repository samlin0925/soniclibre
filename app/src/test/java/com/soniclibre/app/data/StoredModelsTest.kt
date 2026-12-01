// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import org.junit.Assert.assertEquals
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
}
