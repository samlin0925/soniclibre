// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.CustomPresets
import com.soniclibre.app.domain.model.ImportAction
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import com.soniclibre.app.domain.model.PresetImport
import com.soniclibre.app.domain.repository.DeletedPreset
import com.soniclibre.app.domain.repository.PresetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** In-memory preset list, for tests. The app uses [DataStorePresetRepository]. */
class InMemoryPresetRepository(
    private val newId: () -> String = { "custom." + UUID.randomUUID() },
) : PresetRepository {
    private val builtIns: List<Preset> = BuiltInPreset.entries.map { Preset.BuiltIn(it) }
    private val customs = MutableStateFlow<List<Preset.Custom>>(emptyList())
    private val _presets = MutableStateFlow(builtIns)
    override val presets: StateFlow<List<Preset>> = _presets.asStateFlow()

    override fun createCustom(name: String, curve: PresetCurve): Preset.Custom {
        val preset = Preset.Custom(id = newId(), name = name, curve = curve)
        updateCustoms { CustomPresets.add(it, preset) }
        return preset
    }

    override fun rename(presetId: String, newName: String) {
        updateCustoms { CustomPresets.rename(it, presetId, newName) }
    }

    override fun updateCurve(presetId: String, curve: PresetCurve) {
        updateCustoms { CustomPresets.updateCurve(it, presetId, curve) }
    }

    override fun applyImport(actions: List<ImportAction>) {
        updateCustoms { PresetImport.apply(it, actions) }
    }

    override fun delete(presetId: String): DeletedPreset? {
        val list = customs.value
        val index = list.indexOfFirst { it.id == presetId }
        if (index < 0) return null
        updateCustoms { CustomPresets.delete(it, presetId) }
        return DeletedPreset(list[index], index)
    }

    override fun restore(deleted: DeletedPreset) {
        updateCustoms { CustomPresets.restore(it, deleted.preset, deleted.index) }
    }

    private fun updateCustoms(transform: (List<Preset.Custom>) -> List<Preset.Custom>) {
        val updated = transform(customs.value)
        customs.value = updated
        _presets.value = builtIns + updated
    }
}
