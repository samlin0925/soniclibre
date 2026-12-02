// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import com.soniclibre.app.data.InMemoryPresetRepository
import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import com.soniclibre.app.ui.FakeAudioEffectsRepository
import com.soniclibre.app.ui.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EqualizerViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val effects = FakeAudioEffectsRepository(FakeAudioEffectsRepository.Active)
    private val presets = InMemoryPresetRepository(newId = { "custom.1" })
    private var serviceStarts = 0
    private val viewModel by lazy { EqualizerViewModel(effects, presets, launchService = { serviceStarts++ }) }

    private fun TestScope.collectState() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    @Test
    fun dragging_showsLevelAtOnceAndWritesItToEffect() = runTest(main.dispatcher) {
        collectState()
        viewModel.onBandLevelChange(1, 900)
        runCurrent()
        assertEquals(listOf(0, 900, -200), viewModel.uiState.value.displayedLevels)
        assertEquals(listOf(1 to 900), effects.bandLevelWrites)
    }

    @Test
    fun dragging_doesNotRewriteUnchangedLevels() = runTest(main.dispatcher) {
        viewModel.onBandLevelChange(1, 900)
        advanceUntilIdle()
        viewModel.onBandLevelChange(2, 100)
        advanceUntilIdle()
        assertEquals(listOf(1 to 900, 2 to 100), effects.bandLevelWrites)
    }

    @Test
    fun finishingDrag_writesFinalLevelAndDropsOverride() = runTest(main.dispatcher) {
        collectState()
        viewModel.onBandLevelChange(0, 500)
        viewModel.onBandLevelChangeFinished(0)
        runCurrent()
        assertEquals(0 to 500, effects.bandLevelWrites.last())
        // The effect state (unchanged in the fake) is shown again once the drag ends.
        assertEquals(listOf(0, 300, -200), viewModel.uiState.value.displayedLevels)
    }

    @Test
    fun finishingDrag_withoutDrag_writesNothing() = runTest(main.dispatcher) {
        viewModel.onBandLevelChangeFinished(0)
        advanceUntilIdle()
        assertTrue(effects.bandLevelWrites.isEmpty())
    }

    @Test
    fun finishingDrag_offersUndoWithStartLevel() = runTest(main.dispatcher) {
        effects.state.value = effects.state.value.copy(isModified = false)
        viewModel.onBandLevelChange(1, 600)
        viewModel.onBandLevelChange(1, 900)
        viewModel.onBandLevelChangeFinished(1)
        runCurrent()
        val edit = viewModel.lastBandEdit.value
        assertEquals(BandEdit(1, 1_000, fromLevel = 300, toLevel = 900, wasModified = false), edit)

        viewModel.undoBandEdit(edit!!)
        assertEquals(listOf(Triple(1, 300, false)), effects.bandLevelRestores)
        assertNull(viewModel.lastBandEdit.value)
    }

    @Test
    fun finishingDrag_backToStart_offersNoUndo() = runTest(main.dispatcher) {
        viewModel.onBandLevelChange(1, 900)
        viewModel.onBandLevelChange(1, 300)
        viewModel.onBandLevelChangeFinished(1)
        runCurrent()
        assertNull(viewModel.lastBandEdit.value)
    }

    @Test
    fun undo_staleEdit_isIgnored() = runTest(main.dispatcher) {
        viewModel.onBandLevelChange(0, 500)
        viewModel.onBandLevelChangeFinished(0)
        val first = viewModel.lastBandEdit.value!!
        viewModel.onBandLevelChange(2, 100)
        viewModel.onBandLevelChangeFinished(2)
        runCurrent()

        viewModel.undoBandEdit(first)
        viewModel.dismissBandEdit(first)
        assertTrue(effects.bandLevelRestores.isEmpty())
        assertEquals(2, viewModel.lastBandEdit.value?.bandIndex)
    }

    @Test
    fun presetResetAndSave_dropUndo() = runTest(main.dispatcher) {
        viewModel.onBandLevelChange(0, 500)
        viewModel.onBandLevelChangeFinished(0)
        viewModel.selectPreset(BuiltInPreset.Classical.id)
        assertNull(viewModel.lastBandEdit.value)

        viewModel.onBandLevelChange(0, 500)
        viewModel.onBandLevelChangeFinished(0)
        viewModel.resetBands()
        assertNull(viewModel.lastBandEdit.value)

        viewModel.onBandLevelChange(0, 500)
        viewModel.onBandLevelChangeFinished(0)
        viewModel.saveCurrentAsPreset("Mine")
        assertNull(viewModel.lastBandEdit.value)
    }

    @Test
    fun reset_bandCount_andPreset_dropPendingDrag()= runTest(main.dispatcher) {
        collectState()
        viewModel.onBandLevelChange(0, 500)
        viewModel.resetBands()
        runCurrent()
        assertEquals(1, effects.resetCount)
        assertEquals(listOf(0, 300, -200), viewModel.uiState.value.displayedLevels)

        viewModel.onBandLevelChange(0, 500)
        viewModel.setBandCount(10)
        runCurrent()
        assertEquals(10, effects.bandCount)
        assertEquals(listOf(0, 300, -200), viewModel.uiState.value.displayedLevels)

        viewModel.onBandLevelChange(0, 500)
        viewModel.selectPreset(BuiltInPreset.Classical.id)
        runCurrent()
        assertEquals(listOf(0, 300, -200), viewModel.uiState.value.displayedLevels)
    }

    @Test
    fun selectPreset_unknownId_isIgnored() {
        viewModel.selectPreset("custom.missing")
        assertTrue(effects.selectedPresets.isEmpty())
    }

    @Test
    fun selectPreset_showsSelectedPreset() = runTest(main.dispatcher) {
        collectState()
        viewModel.selectPreset(BuiltInPreset.Classical.id)
        runCurrent()
        assertEquals(Preset.BuiltIn(BuiltInPreset.Classical), viewModel.uiState.value.selectedPreset)
    }

    @Test
    fun saveCurrentAsPreset_savesCurveAndPreampAndSelectsIt() {
        viewModel.saveCurrentAsPreset("Mine")
        val saved = presets.presets.value.filterIsInstance<Preset.Custom>().single()
        assertEquals("Mine", saved.name)
        assertEquals(PresetCurve(listOf(60, 1_000, 10_000), listOf(0, 300, -200), preampMillibel = -100), saved.curve)
        assertEquals(saved, effects.selectedPresets.single())
    }

    @Test
    fun startService_usesLauncher() {
        viewModel.startService()
        assertEquals(1, serviceStarts)
    }

    @Test
    fun canAdjust_dependsOnBandsAndStatus() {
        val state = viewModel.uiState.value
        assertTrue(state.canAdjust)
        assertFalse(state.copy(effects = state.effects.copy(status = EffectStatus.Unsupported)).canAdjust)
        assertFalse(state.copy(effects = state.effects.copy(status = EffectStatus.Error)).canAdjust)
        assertFalse(state.copy(effects = state.effects.copy(bands = emptyList())).canAdjust)
        // Settings stay editable while stopped or without control; they apply later.
        assertTrue(state.copy(effects = state.effects.copy(status = EffectStatus.Stopped)).canAdjust)
        assertTrue(state.copy(effects = state.effects.copy(status = EffectStatus.NoControl)).canAdjust)
    }
}
