// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.listening

import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.EffectTarget
import com.soniclibre.app.domain.model.ListeningTest
import com.soniclibre.app.ui.FakeAudioEffectsRepository
import com.soniclibre.app.ui.MainDispatcherRule
import com.soniclibre.app.ui.listening.ListeningTestStep.Reason
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningTestViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val effects = FakeAudioEffectsRepository(FakeAudioEffectsRepository.Active)
    private val viewModel by lazy { ListeningTestViewModel(effects) }

    @Test
    fun open_whenServiceStopped_isNotPossible() = runTest(main.dispatcher) {
        effects.state.value = effects.state.value.copy(status = com.soniclibre.app.domain.model.EffectStatus.Stopped)
        viewModel.open()
        runCurrent()
        assertEquals(ListeningTestStep.NotPossible(Reason.Stopped), viewModel.step.value)
    }

    @Test
    fun open_inAppSessionsOnlyMode_isNotPossible() = runTest(main.dispatcher) {
        effects.state.value = effects.state.value.copy(connectionMode = ConnectionMode.AppSessionsOnly)
        viewModel.open()
        runCurrent()
        assertEquals(ListeningTestStep.NotPossible(Reason.AppSessionsOnly), viewModel.step.value)
    }

    @Test
    fun open_onGlobalMix_isReadyWithoutForgettingAnswer() = runTest(main.dispatcher) {
        viewModel.open()
        runCurrent()
        assertEquals(ListeningTestStep.Ready, viewModel.step.value)
        assertTrue(effects.listeningResults.isEmpty())
    }

    @Test
    fun open_onAppSessions_forgetsAnswerAndWaitsForGlobalMix() = runTest(main.dispatcher) {
        effects.state.value = effects.state.value.copy(effectTarget = EffectTarget.AppSessions, globalHeard = false)
        effects.onListeningResult = { heard ->
            if (heard == null) effects.state.value = effects.state.value.copy(effectTarget = EffectTarget.GlobalMix)
        }
        viewModel.open()
        runCurrent()
        assertEquals(listOf<Boolean?>(null), effects.listeningResults)
        assertEquals(ListeningTestStep.Ready, viewModel.step.value)
    }

    @Test
    fun open_whenGlobalMixNeverComes_isRejectedAfterTimeout() = runTest(main.dispatcher) {
        effects.state.value = effects.state.value.copy(effectTarget = EffectTarget.AppSessions)
        viewModel.open()
        runCurrent()
        assertEquals(ListeningTestStep.Preparing, viewModel.step.value)
        advanceUntilIdle()
        assertEquals(ListeningTestStep.NotPossible(Reason.GlobalRejected), viewModel.step.value)
    }

    @Test
    fun start_alternatesPhasesThenAsksAndRestoresSettings() = runTest(main.dispatcher) {
        viewModel.start()
        runCurrent()
        assertEquals(ListeningTestStep.Running(0, boosted = true), viewModel.step.value)
        advanceTimeBy(ListeningTest.PHASE_DURATION_MS)
        runCurrent()
        assertEquals(ListeningTestStep.Running(1, boosted = false), viewModel.step.value)

        advanceUntilIdle()
        assertEquals(ListeningTestStep.Asking, viewModel.step.value)
        val expected = List(ListeningTest.PHASE_COUNT) { ListeningTest.isBoosted(it) } + null
        assertEquals(expected, effects.listeningPhases)
    }

    @Test
    fun start_stopsWhenGlobalMixIsLost() = runTest(main.dispatcher) {
        viewModel.start()
        runCurrent()
        effects.state.value = effects.state.value.copy(effectTarget = EffectTarget.AppSessions)
        advanceUntilIdle()
        assertEquals(ListeningTestStep.NotPossible(Reason.GlobalRejected), viewModel.step.value)
        assertEquals(null, effects.listeningPhases.last())
    }

    @Test
    fun answer_recordsResult() = runTest(main.dispatcher) {
        viewModel.answer(heard = true)
        assertEquals(ListeningTestStep.Done(heard = true), viewModel.step.value)
        assertEquals(listOf<Boolean?>(true), effects.listeningResults)
    }

    @Test
    fun cancel_whileRunning_restoresSettings() = runTest(main.dispatcher) {
        viewModel.start()
        runCurrent()
        viewModel.cancel()
        advanceUntilIdle()
        assertEquals(null, effects.listeningPhases.last())
        assertTrue(viewModel.step.value is ListeningTestStep.Running)
        assertTrue(effects.listeningResults.isEmpty())
    }

    @Test
    fun cancel_withoutAnswerAfterForgetting_keepsEarlierNotHeard() = runTest(main.dispatcher) {
        effects.state.value = effects.state.value.copy(effectTarget = EffectTarget.AppSessions, globalHeard = false)
        effects.onListeningResult = { heard ->
            if (heard == null) effects.state.value = effects.state.value.copy(effectTarget = EffectTarget.GlobalMix)
        }
        viewModel.open()
        runCurrent()
        viewModel.cancel()
        assertEquals(listOf(null, false), effects.listeningResults)
    }

    @Test
    fun cancel_afterAnswer_doesNotOverrideAnswer() = runTest(main.dispatcher) {
        effects.state.value = effects.state.value.copy(effectTarget = EffectTarget.AppSessions, globalHeard = false)
        effects.onListeningResult = { heard ->
            if (heard == null) effects.state.value = effects.state.value.copy(effectTarget = EffectTarget.GlobalMix)
        }
        viewModel.open()
        runCurrent()
        viewModel.answer(heard = true)
        viewModel.cancel()
        assertEquals(listOf(null, true), effects.listeningResults)
    }
}
