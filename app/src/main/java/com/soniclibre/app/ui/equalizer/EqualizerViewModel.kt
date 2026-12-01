// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.toPresetCurve
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.PresetRepository
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EqualizerUiState(
    val effects: AudioEffectsState,
    /** Band levels to display, including values still being dragged. */
    val displayedLevels: List<Int>,
    val presets: List<Preset>,
    val selectedPreset: Preset?,
) {
    /**
     * Settings can be edited whenever the device band layout is known. When not connected or
     * without control, edits are stored and applied once audio is attached / control returns;
     * the status banner says so.
     */
    val canAdjust: Boolean
        get() = effects.bands.isNotEmpty() &&
            effects.status != EffectStatus.Unsupported &&
            effects.status != EffectStatus.Error
}

class EqualizerViewModel(
    private val effects: AudioEffectsRepository,
    private val presetRepository: PresetRepository,
    /** Starts the background service (EqualizerServiceLauncher.start); a function so tests need no Context. */
    private val launchService: () -> Unit,
) : ViewModel() {

    // Levels being dragged: shown immediately, written to the effect at most every WRITE_INTERVAL_MS.
    private val dragOverrides = MutableStateFlow<Map<Int, Int>>(emptyMap())

    val uiState: StateFlow<EqualizerUiState> =
        combine(effects.state, presetRepository.presets, dragOverrides, ::buildState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = buildState(effects.state.value, presetRepository.presets.value, emptyMap()),
            )

    init {
        viewModelScope.launch {
            val written = mutableMapOf<Int, Int>()
            // StateFlow is conflated, so slow collection naturally throttles the writes.
            dragOverrides.collect { overrides ->
                overrides.forEach { (band, level) ->
                    if (written[band] != level) {
                        effects.setBandLevel(band, level)
                        written[band] = level
                    }
                }
                written.keys.retainAll(overrides.keys)
                delay(WRITE_INTERVAL_MS)
            }
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) = effects.setEqualizerEnabled(enabled)

    fun startService() {
        launchService()
    }

    fun onBandLevelChange(bandIndex: Int, levelMillibel: Int) {
        dragOverrides.update { it + (bandIndex to levelMillibel) }
    }

    fun onBandLevelChangeFinished(bandIndex: Int) {
        val finalLevel = dragOverrides.value[bandIndex] ?: return
        effects.setBandLevel(bandIndex, finalLevel)
        dragOverrides.update { it - bandIndex }
    }

    fun resetBands() {
        dragOverrides.value = emptyMap()
        effects.resetBands()
    }

    fun setPreamp(millibel: Int) = effects.setPreamp(millibel)

    fun setLimiterEnabled(enabled: Boolean) = effects.setLimiterEnabled(enabled)

    fun setBandCount(bandCount: Int) {
        // Band indices change meaning with the layout, so drop any pending drag.
        dragOverrides.value = emptyMap()
        effects.setBandCount(bandCount)
    }

    fun setBassBoostEnabled(enabled: Boolean) = effects.setBassBoostEnabled(enabled)

    fun setBassBoostStrength(strength: Int) = effects.setBassBoostStrength(strength)

    fun setVirtualizerEnabled(enabled: Boolean) = effects.setVirtualizerEnabled(enabled)

    fun setVirtualizerStrength(strength: Int) = effects.setVirtualizerStrength(strength)

    fun selectPreset(presetId: String) {
        val preset = presetRepository.presets.value.firstOrNull { it.id == presetId } ?: return
        dragOverrides.value = emptyMap()
        effects.selectPreset(preset)
    }

    /** Saves the current curve and preamp as a new custom preset and selects it. [name] must be validated. */
    fun saveCurrentAsPreset(name: String) {
        val preset = presetRepository.createCustom(name, effects.state.value.toPresetCurve())
        effects.selectPreset(preset)
    }

    private fun buildState(
        effectsState: AudioEffectsState,
        presets: List<Preset>,
        overrides: Map<Int, Int>,
    ) = EqualizerUiState(
        effects = effectsState,
        displayedLevels = effectsState.bands.mapIndexed { i, band -> overrides[i] ?: band.levelMillibel },
        presets = presets,
        selectedPreset = presets.firstOrNull { it.id == effectsState.selectedPresetId },
    )

    companion object {
        private const val WRITE_INTERVAL_MS = 50L

        val Factory = containerViewModelFactory {
            EqualizerViewModel(it.audioEffectsRepository, it.presetRepository, { it.serviceLauncher.start() })
        }
    }
}
