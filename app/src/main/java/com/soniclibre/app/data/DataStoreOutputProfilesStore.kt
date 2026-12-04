// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.soniclibre.app.domain.model.OutputProfiles
import com.soniclibre.app.domain.repository.OutputProfilesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import java.io.IOException

/** [OutputProfilesStore] on `datastore/output_profiles.json`. */
class DataStoreOutputProfilesStore(context: Context) : OutputProfilesStore {

    private val dataStore = DataStoreFactory.create(
        serializer = JsonSerializer(StoredOutputProfiles.serializer(), defaultValue = StoredOutputProfiles()),
        corruptionHandler = ReplaceFileCorruptionHandler { StoredOutputProfiles() },
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { context.applicationContext.dataStoreFile(FILE_NAME) },
    )

    override suspend fun load(): OutputProfiles = try {
        dataStore.data.first().toDomain()
    } catch (e: IOException) {
        Log.w(TAG, "Could not read the output profiles", e)
        OutputProfiles()
    }

    override suspend fun save(profiles: OutputProfiles) {
        try {
            dataStore.updateData { StoredOutputProfiles.fromDomain(profiles) }
        } catch (e: IOException) {
            Log.w(TAG, "Could not save the output profiles", e)
        }
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val FILE_NAME = "output_profiles.json"
    }
}
