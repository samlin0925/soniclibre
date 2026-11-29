package com.soniclibre.app.data

import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Honest placeholder used until the AudioEffect engine exists (phase 4).
 * It always reports [com.soniclibre.app.domain.model.EffectStatus.NotConnected] and exposes no bands,
 * so the UI never suggests that an effect is applied.
 */
class DisconnectedAudioEffectsRepository : AudioEffectsRepository {
    private val _state = MutableStateFlow(AudioEffectsState.Disconnected)
    override val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

    override fun setEqualizerEnabled(enabled: Boolean) {
        _state.update { it.copy(equalizerEnabled = enabled) }
    }

    override fun setBandLevel(bandIndex: Int, levelMillibel: Int) = Unit

    override fun resetBands() = Unit

    override fun setBassBoostEnabled(enabled: Boolean) = Unit

    override fun setBassBoostStrength(strength: Int) = Unit

    override fun setVirtualizerEnabled(enabled: Boolean) = Unit

    override fun setVirtualizerStrength(strength: Int) = Unit

    override fun selectPreset(presetId: String) {
        _state.update { it.copy(selectedPresetId = presetId, isModified = false) }
    }
}
