// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.presets

import com.soniclibre.app.data.InMemoryPresetRepository
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import com.soniclibre.app.ui.FakeAudioEffectsRepository
import com.soniclibre.app.ui.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PresetsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private var nextId = 0
    private val presets = InMemoryPresetRepository(newId = { "custom.${++nextId}" })
    private val effects = FakeAudioEffectsRepository(FakeAudioEffectsRepository.Active)
    private val viewModel by lazy { PresetsViewModel(presets, effects) }

    private val activeCurve = PresetCurve(listOf(60, 1_000, 10_000), listOf(0, 300, -200), preampMillibel = -100)

    @Test
    fun uiState_splitsPresetsAndFollowsSelection() = runTest(main.dispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.saveCurrentAs("Mine")
        runCurrent()
        val state = viewModel.uiState.value
        assertEquals(BuiltInPreset.entries.size, state.builtIn.size)
        assertEquals(listOf("Mine"), state.custom.map { it.name })
        assertEquals("custom.1", state.selectedPresetId)
        assertTrue(state.canSave)
    }

    @Test
    fun canSave_isFalseWithoutBands() {
        val viewModel = PresetsViewModel(presets, FakeAudioEffectsRepository(AudioEffectsState.Disconnected))
        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun select_knownAndUnknownIds() {
        viewModel.select("custom.missing")
        assertTrue(effects.selectedPresets.isEmpty())
        viewModel.select(BuiltInPreset.Classical.id)
        assertEquals(listOf<Preset>(Preset.BuiltIn(BuiltInPreset.Classical)), effects.selectedPresets)
    }

    @Test
    fun updateWithCurrent_replacesCurveAndSelectsPreset() {
        val old = presets.createCustom("Old", PresetCurve(listOf(60), listOf(1_000)))
        viewModel.updateWithCurrent(old.id)
        val updated = presets.presets.value.filterIsInstance<Preset.Custom>().single()
        assertEquals(activeCurve, updated.curve)
        assertEquals(updated, effects.selectedPresets.single())
    }

    @Test
    fun updateWithCurrent_unknownId_selectsNothing() {
        viewModel.updateWithCurrent("custom.missing")
        assertTrue(effects.selectedPresets.isEmpty())
    }

    @Test
    fun renameDeleteAndUndo() {
        val preset = presets.createCustom("A", activeCurve)
        presets.createCustom("B", activeCurve)
        viewModel.rename(preset.id, "A2")
        val deleted = viewModel.delete(preset.id)!!
        assertEquals("A2", deleted.preset.name)
        assertEquals(0, deleted.index)
        assertNull(viewModel.delete("custom.missing"))

        viewModel.undoDelete(deleted)
        assertEquals(listOf("A2", "B"), presets.presets.value.filterIsInstance<Preset.Custom>().map { it.name })
    }
}
