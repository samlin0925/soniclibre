// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.presets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.toPresetCurve
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.DeletedPreset
import com.soniclibre.app.domain.repository.PresetRepository
import com.soniclibre.app.domain.repository.PresetSharer
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PresetsUiState(
    val builtIn: List<Preset.BuiltIn>,
    val custom: List<Preset.Custom>,
    val selectedPresetId: String?,
    val canSave: Boolean,
)

/** A preset file waiting to be shared, or the failure to prepare or share it. */
sealed interface PresetShareState {
    data class Ready(val uri: String) : PresetShareState
    data object Failed : PresetShareState
}

class PresetsViewModel(
    private val presetRepository: PresetRepository,
    private val effects: AudioEffectsRepository,
    private val sharer: PresetSharer,
) : ViewModel() {

    private val _share = MutableStateFlow<PresetShareState?>(null)
    val share: StateFlow<PresetShareState?> = _share.asStateFlow()

    val uiState: StateFlow<PresetsUiState> =
        combine(presetRepository.presets, effects.state) { presets, effectsState ->
            buildState(presets, effectsState.selectedPresetId, effectsState.bands.isNotEmpty())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildState(
                presetRepository.presets.value,
                effects.state.value.selectedPresetId,
                effects.state.value.bands.isNotEmpty(),
            ),
        )

    fun share(presetId: String) {
        val preset = presetRepository.presets.value.filterIsInstance<Preset.Custom>().firstOrNull { it.id == presetId }
            ?: return
        viewModelScope.launch {
            _share.value = sharer.prepare(listOf(preset))?.let(PresetShareState::Ready) ?: PresetShareState.Failed
        }
    }

    /** Called once the share sheet was opened or the failure was shown. */
    fun shareHandled(opened: Boolean = true) {
        _share.value = if (opened) null else PresetShareState.Failed
    }

    fun select(presetId: String) {
        presetRepository.presets.value.firstOrNull { it.id == presetId }?.let(effects::selectPreset)
    }

    /** [name] must be validated. */
    fun saveCurrentAs(name: String) {
        val preset = presetRepository.createCustom(name, effects.state.value.toPresetCurve())
        effects.selectPreset(preset)
    }

    /** Replaces a custom preset's curve with the current EQ and selects it. */
    fun updateWithCurrent(presetId: String) {
        val curve = effects.state.value.toPresetCurve()
        presetRepository.updateCurve(presetId, curve)
        val updated = presetRepository.presets.value.filterIsInstance<Preset.Custom>().firstOrNull { it.id == presetId }
        effects.selectPreset((updated ?: return).copy(curve = curve))
    }

    /** [newName] must be validated. */
    fun rename(presetId: String, newName: String) = presetRepository.rename(presetId, newName)

    fun delete(presetId: String): DeletedPreset? = presetRepository.delete(presetId)

    fun undoDelete(deleted: DeletedPreset) = presetRepository.restore(deleted)

    private fun buildState(presets: List<Preset>, selectedId: String?, canSave: Boolean) = PresetsUiState(
        builtIn = presets.filterIsInstance<Preset.BuiltIn>(),
        custom = presets.filterIsInstance<Preset.Custom>(),
        selectedPresetId = selectedId,
        canSave = canSave,
    )

    companion object {
        val Factory = containerViewModelFactory { PresetsViewModel(it.presetRepository, it.audioEffectsRepository, it.presetSharer) }
    }
}
