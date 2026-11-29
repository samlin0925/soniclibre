package com.soniclibre.app.data

import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.repository.DeletedPreset
import com.soniclibre.app.domain.repository.PresetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * In-memory preset list. Custom presets currently store only their name; band curves and
 * DataStore persistence are added in phase 6 (06_PRESETS_STORAGE.md).
 */
class InMemoryPresetRepository(
    private val newId: () -> String = { "custom." + UUID.randomUUID() },
) : PresetRepository {
    private val builtIns: List<Preset> = BuiltInPreset.entries.map { Preset.BuiltIn(it) }
    private val customs = MutableStateFlow<List<Preset.Custom>>(emptyList())
    private val _presets = MutableStateFlow(builtIns)
    override val presets: StateFlow<List<Preset>> = _presets.asStateFlow()

    override fun createCustom(name: String): Preset.Custom {
        val preset = Preset.Custom(id = newId(), name = name)
        updateCustoms { it + preset }
        return preset
    }

    override fun rename(presetId: String, newName: String) {
        updateCustoms { list -> list.map { if (it.id == presetId) it.copy(name = newName) else it } }
    }

    override fun delete(presetId: String): DeletedPreset? {
        val list = customs.value
        val index = list.indexOfFirst { it.id == presetId }
        if (index < 0) return null
        updateCustoms { it.filterNot { preset -> preset.id == presetId } }
        return DeletedPreset(list[index], index)
    }

    override fun restore(deleted: DeletedPreset) {
        updateCustoms { list ->
            if (list.any { it.id == deleted.preset.id }) {
                list
            } else {
                list.toMutableList().apply { add(deleted.index.coerceIn(0, size), deleted.preset) }
            }
        }
    }

    private fun updateCustoms(transform: (List<Preset.Custom>) -> List<Preset.Custom>) {
        val updated = transform(customs.value)
        customs.value = updated
        _presets.value = builtIns + updated
    }
}
