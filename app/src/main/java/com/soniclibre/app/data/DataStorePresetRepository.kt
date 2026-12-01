// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.CustomPresets
import com.soniclibre.app.domain.model.ImportAction
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import com.soniclibre.app.domain.model.PresetImport
import com.soniclibre.app.domain.repository.DeletedPreset
import com.soniclibre.app.domain.repository.PresetRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID

/**
 * [PresetRepository] with custom presets in `datastore/presets.json`.
 *
 * Changes are applied to the in-memory list at once (so the UI and the caller see them
 * immediately) and written with the same pure operation ([CustomPresets]) inside the DataStore
 * transaction, so a change made before the file finished loading is not lost.
 */
class DataStorePresetRepository(
    context: Context,
    private val scope: CoroutineScope,
    private val newId: () -> String = { "custom." + UUID.randomUUID() },
    // Tests use their own file and close the DataStore to read it back like a restarted app.
    fileName: String = FILE_NAME,
    dataStoreScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
) : PresetRepository {

    private val dataStore = DataStoreFactory.create(
        serializer = JsonSerializer(StoredPresets.serializer(), defaultValue = StoredPresets()),
        corruptionHandler = ReplaceFileCorruptionHandler { StoredPresets() },
        scope = dataStoreScope,
        produceFile = { context.applicationContext.dataStoreFile(fileName) },
    )

    private val builtIns: List<Preset> = BuiltInPreset.entries.map { Preset.BuiltIn(it) }
    private val customs = MutableStateFlow<List<Preset.Custom>>(emptyList())
    private val _presets = MutableStateFlow(builtIns)
    override val presets: StateFlow<List<Preset>> = _presets.asStateFlow()

    init {
        scope.launch {
            dataStore.data
                .catch { e ->
                    if (e !is IOException) throw e
                    Log.w(TAG, "Could not read presets", e)
                    emit(StoredPresets())
                }
                .collect { stored ->
                    val list = stored.toDomain()
                    customs.value = list
                    _presets.value = builtIns + list
                }
        }
    }

    override fun createCustom(name: String, curve: PresetCurve): Preset.Custom {
        val preset = Preset.Custom(id = newId(), name = name, curve = curve)
        change { CustomPresets.add(it, preset) }
        return preset
    }

    override fun rename(presetId: String, newName: String) = change { CustomPresets.rename(it, presetId, newName) }

    override fun updateCurve(presetId: String, curve: PresetCurve) =
        change { CustomPresets.updateCurve(it, presetId, curve) }

    override fun applyImport(actions: List<ImportAction>) = change { PresetImport.apply(it, actions) }

    override fun delete(presetId: String): DeletedPreset? {
        val list = customs.value
        val index = list.indexOfFirst { it.id == presetId }
        if (index < 0) return null
        change { CustomPresets.delete(it, presetId) }
        return DeletedPreset(list[index], index)
    }

    override fun restore(deleted: DeletedPreset) =
        change { CustomPresets.restore(it, deleted.preset, deleted.index) }

    private fun change(operation: (List<Preset.Custom>) -> List<Preset.Custom>) {
        customs.update(operation)
        _presets.value = builtIns + customs.value
        scope.launch {
            try {
                dataStore.updateData { stored -> StoredPresets.fromDomain(operation(stored.toDomain())) }
            } catch (e: IOException) {
                Log.w(TAG, "Could not save presets", e)
            }
        }
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val FILE_NAME = "presets.json"
    }
}
