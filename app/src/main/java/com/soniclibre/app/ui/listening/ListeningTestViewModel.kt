// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.listening

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EffectTarget
import com.soniclibre.app.domain.model.ListeningTest
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Steps of the listening test dialog. */
sealed interface ListeningTestStep {
    /** Waiting for the global mix to be in use (after forgetting an earlier answer). */
    data object Preparing : ListeningTestStep

    /** Explains the test; the user starts it once music is playing. */
    data object Ready : ListeningTestStep

    /** Alternating; [phase] is 0-based out of [ListeningTest.PHASE_COUNT]. */
    data class Running(val phase: Int, val boosted: Boolean) : ListeningTestStep

    data object Asking : ListeningTestStep

    data class Done(val heard: Boolean) : ListeningTestStep

    data class NotPossible(val reason: Reason) : ListeningTestStep

    enum class Reason { Stopped, AppSessionsOnly, GlobalRejected }
}

/**
 * Runs the listening test that confirms the global output mix works on this device. The test
 * curve only replaces the effects while running; the user's settings are restored on finish,
 * cancel, or when the dialog goes away.
 */
class ListeningTestViewModel(private val effects: AudioEffectsRepository) : ViewModel() {

    private val _step = MutableStateFlow<ListeningTestStep>(ListeningTestStep.Preparing)
    val step: StateFlow<ListeningTestStep> = _step.asStateFlow()

    private var job: Job? = null

    /** True after [open] forgot an earlier "not heard" and no new answer was given yet. */
    private var forgotNotHeard = false

    /** Called when the dialog opens. Forgets an earlier "not heard" so the global mix is tried again. */
    fun open() {
        cancelRun()
        job = viewModelScope.launch {
            val current = effects.state.value
            when {
                current.status == EffectStatus.Stopped -> fail(ListeningTestStep.Reason.Stopped)
                current.connectionMode != ConnectionMode.Auto -> fail(ListeningTestStep.Reason.AppSessionsOnly)
                current.effectTarget == EffectTarget.GlobalMix -> _step.value = ListeningTestStep.Ready
                else -> {
                    _step.value = ListeningTestStep.Preparing
                    forgotNotHeard = current.globalHeard == false
                    effects.setGlobalListeningResult(null)
                    val ready = withTimeoutOrNull(PREPARE_TIMEOUT_MS) {
                        effects.state.first { it.effectTarget == EffectTarget.GlobalMix }
                    }
                    if (ready != null) _step.value = ListeningTestStep.Ready else fail(ListeningTestStep.Reason.GlobalRejected)
                }
            }
        }
    }

    fun start() {
        cancelRun()
        job = viewModelScope.launch {
            try {
                repeat(ListeningTest.PHASE_COUNT) { phase ->
                    if (effects.state.value.effectTarget != EffectTarget.GlobalMix) {
                        fail(ListeningTestStep.Reason.GlobalRejected)
                        return@launch
                    }
                    val boosted = ListeningTest.isBoosted(phase)
                    effects.setListeningTestPhase(boosted)
                    _step.value = ListeningTestStep.Running(phase, boosted)
                    delay(ListeningTest.PHASE_DURATION_MS)
                }
                _step.value = ListeningTestStep.Asking
            } finally {
                effects.setListeningTestPhase(null)
            }
        }
    }

    fun answer(heard: Boolean) {
        forgotNotHeard = false
        effects.setGlobalListeningResult(heard)
        _step.value = ListeningTestStep.Done(heard)
    }

    /** Stops a running test and restores the user's settings; called when the dialog closes. */
    fun cancel() {
        cancelRun()
        effects.setListeningTestPhase(null)
        // Closed without answering: keep the earlier "not heard" instead of leaving the global mix on.
        if (forgotNotHeard) {
            forgotNotHeard = false
            effects.setGlobalListeningResult(false)
        }
    }

    override fun onCleared() {
        cancel()
    }

    private fun cancelRun() {
        job?.cancel()
        job = null
    }

    private fun fail(reason: ListeningTestStep.Reason) {
        _step.value = ListeningTestStep.NotPossible(reason)
    }

    companion object {
        private const val PREPARE_TIMEOUT_MS = 3_000L

        val Factory = containerViewModelFactory { ListeningTestViewModel(it.audioEffectsRepository) }
    }
}
