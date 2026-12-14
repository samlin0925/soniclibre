// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui

import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.CorrectionSource
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EffectTarget
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.EqualizerBand
import com.soniclibre.app.domain.model.HeadphoneCorrection
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Records every call so ViewModel tests can check what reached the effects. */
class FakeAudioEffectsRepository(
    initial: AudioEffectsState = AudioEffectsState.Disconnected,
) : AudioEffectsRepository {
    override val state = MutableStateFlow(initial)

    val bandLevelWrites = mutableListOf<Pair<Int, Int>>()
    val bandLevelRestores = mutableListOf<Triple<Int, Int, Boolean>>()
    val selectedPresets = mutableListOf<Preset>()
    val listeningPhases = mutableListOf<Boolean?>()
    val listeningResults = mutableListOf<Boolean?>()
    var resetCount = 0
    var bandCount: Int? = null

    /** Called after setGlobalListeningResult, to let a test react the way the controller would. */
    var onListeningResult: (Boolean?) -> Unit = {}

    override fun setEqualizerEnabled(enabled: Boolean) {
        state.value = state.value.copy(equalizerEnabled = enabled)
    }

    override fun setBandLevel(bandIndex: Int, levelMillibel: Int) {
        bandLevelWrites += bandIndex to levelMillibel
    }

    override fun restoreBandLevel(bandIndex: Int, levelMillibel: Int, isModified: Boolean) {
        bandLevelRestores += Triple(bandIndex, levelMillibel, isModified)
    }

    override fun resetBands() {
        resetCount++
    }

    override fun setPreamp(millibel: Int) = Unit

    override fun setLimiterEnabled(enabled: Boolean) = Unit

    override fun setBandCount(bandCount: Int) {
        this.bandCount = bandCount
    }

    override fun setPreferredEngine(engine: EqEngineType?) = Unit

    override fun setConnectionMode(mode: ConnectionMode) = Unit

    override fun setSimulateGlobalUnsupported(simulate: Boolean) = Unit

    override fun setListeningTestPhase(boosted: Boolean?) {
        listeningPhases += boosted
    }

    override fun setGlobalListeningResult(heard: Boolean?) {
        listeningResults += heard
        onListeningResult(heard)
    }

    override fun setBassBoostEnabled(enabled: Boolean) = Unit

    override fun setBassBoostStrength(strength: Int) = Unit

    override fun setVirtualizerEnabled(enabled: Boolean) = Unit

    override fun setVirtualizerStrength(strength: Int) = Unit

    override fun selectPreset(preset: Preset) {
        selectedPresets += preset
        state.value = state.value.copy(selectedPresetId = preset.id)
    }

    override fun setHeadphoneCorrection(correction: HeadphoneCorrection?) {
        val current = state.value
        state.value = current.copy(
            correction = correction,
            correctionEnabled = true,
            correctionFeatureEnabled = current.correctionFeatureEnabled || correction != null,
        )
    }

    override fun setCorrectionFeatureEnabled(enabled: Boolean) {
        state.value = state.value.copy(correctionFeatureEnabled = enabled)
    }

    override fun setCorrectionSource(source: CorrectionSource) {
        state.value = state.value.copy(correction = state.value.correction?.copy(source = source))
    }

    override fun setCorrectionEnabled(enabled: Boolean) {
        state.value = state.value.copy(correctionEnabled = enabled)
    }

    override fun setBass(millibel: Int) {
        state.value = state.value.copy(bassMillibel = millibel)
    }

    override fun setTreble(millibel: Int) {
        state.value = state.value.copy(trebleMillibel = millibel)
    }

    override fun setBalance(balance: Int) {
        state.value = state.value.copy(balance = balance)
    }

    override fun resetToneAndBalance() {
        state.value = state.value.copy(bassMillibel = 0, trebleMillibel = 0, balance = 0)
    }

    override fun setOutputProfilesEnabled(enabled: Boolean) {
        state.value = state.value.copy(outputProfilesEnabled = enabled)
    }

    override fun forgetOtherOutputs() {
        state.value = state.value.copy(otherSavedOutputs = 0)
    }

    companion object {
        /** Running on the global mix with three bands. */
        val Active = AudioEffectsState.Disconnected.copy(
            status = EffectStatus.Active,
            equalizerEnabled = true,
            bands = listOf(EqualizerBand(60, 0), EqualizerBand(1_000, 300), EqualizerBand(10_000, -200)),
            minLevelMillibel = -1_500,
            maxLevelMillibel = 1_500,
            preampMillibel = -100,
            effectTarget = EffectTarget.GlobalMix,
            serviceRunning = true,
        )
    }
}
