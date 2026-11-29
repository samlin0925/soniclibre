package com.soniclibre.app.data.preview

import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EqualizerBand
import com.soniclibre.app.domain.model.StrengthEffectState
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Debug-only simulated equalizer with a typical 5-band layout and a ±15 dB range.
 * Status is always [EffectStatus.Preview] so the UI shows that nothing reaches real audio.
 */
class PreviewAudioEffectsRepository : AudioEffectsRepository {
    private val _state = MutableStateFlow(
        AudioEffectsState(
            status = EffectStatus.Preview,
            equalizerEnabled = true,
            bands = listOf(60, 230, 910, 3_600, 14_000).map { EqualizerBand(it, 0) },
            minLevelMillibel = -1_500,
            maxLevelMillibel = 1_500,
            bassBoost = StrengthEffectState(supported = true, enabled = false, strength = 0),
            virtualizer = StrengthEffectState(supported = true, enabled = false, strength = 0),
            selectedPresetId = "builtin.flat",
            isModified = false,
        ),
    )
    override val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

    override fun setEqualizerEnabled(enabled: Boolean) {
        _state.update { it.copy(equalizerEnabled = enabled) }
    }

    override fun setBandLevel(bandIndex: Int, levelMillibel: Int) {
        _state.update { state ->
            if (bandIndex !in state.bands.indices) return@update state
            val level = levelMillibel.coerceIn(state.minLevelMillibel, state.maxLevelMillibel)
            state.copy(
                bands = state.bands.mapIndexed { i, band -> if (i == bandIndex) band.copy(levelMillibel = level) else band },
                isModified = true,
            )
        }
    }

    override fun resetBands() {
        _state.update { state ->
            state.copy(bands = state.bands.map { it.copy(levelMillibel = 0) }, isModified = state.selectedPresetId != null)
        }
    }

    override fun setBassBoostEnabled(enabled: Boolean) {
        _state.update { it.copy(bassBoost = it.bassBoost.copy(enabled = enabled)) }
    }

    override fun setBassBoostStrength(strength: Int) {
        _state.update { it.copy(bassBoost = it.bassBoost.copy(strength = strength.coerceIn(0, StrengthEffectState.MAX_STRENGTH))) }
    }

    override fun setVirtualizerEnabled(enabled: Boolean) {
        _state.update { it.copy(virtualizer = it.virtualizer.copy(enabled = enabled)) }
    }

    override fun setVirtualizerStrength(strength: Int) {
        _state.update { it.copy(virtualizer = it.virtualizer.copy(strength = strength.coerceIn(0, StrengthEffectState.MAX_STRENGTH))) }
    }

    // Preset curves are introduced in phase 6; for now selection only updates the label.
    override fun selectPreset(presetId: String) {
        _state.update { it.copy(selectedPresetId = presetId, isModified = false) }
    }
}
