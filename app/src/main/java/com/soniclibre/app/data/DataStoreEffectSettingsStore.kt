// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.repository.EffectSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import java.io.IOException

/** [EffectSettingsStore] on `datastore/eq_state.json`. */
class DataStoreEffectSettingsStore(context: Context) : EffectSettingsStore {

    private val dataStore = DataStoreFactory.create(
        serializer = JsonSerializer(StoredEqState.serializer(), defaultValue = EMPTY),
        corruptionHandler = ReplaceFileCorruptionHandler { EMPTY },
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { context.applicationContext.dataStoreFile(FILE_NAME) },
    )

    /** Null on first run (nothing saved yet) or when the file cannot be read. */
    override suspend fun load(): EffectSettings? = try {
        dataStore.data.first().takeIf { it.schemaVersion != 0 }?.toDomain()
    } catch (e: IOException) {
        Log.w(TAG, "Could not read the EQ state", e)
        null
    }

    override suspend fun save(settings: EffectSettings) {
        try {
            dataStore.updateData { StoredEqState.fromDomain(settings) }
        } catch (e: IOException) {
            Log.w(TAG, "Could not save the EQ state", e)
        }
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val FILE_NAME = "eq_state.json"

        /** Marks "nothing saved": schema version 0 is never written. */
        val EMPTY = StoredEqState(schemaVersion = 0)
    }
}
