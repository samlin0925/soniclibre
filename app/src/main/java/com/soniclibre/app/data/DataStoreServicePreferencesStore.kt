// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.soniclibre.app.domain.model.ServicePreferences
import com.soniclibre.app.domain.repository.ServicePreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * [ServicePreferencesStore] on a Preferences DataStore file (`datastore/service.preferences_pb`).
 * Read failures and corrupt files give the defaults.
 */
class DataStoreServicePreferencesStore(context: Context) : ServicePreferencesStore {

    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
    )

    override val preferences: Flow<ServicePreferences> = dataStore.data
        .catch { e ->
            if (e !is IOException) throw e
            Log.w(TAG, "Could not read service preferences", e)
            emit(emptyPreferences())
        }
        .map { it.toServicePreferences() }

    override suspend fun load(): ServicePreferences = preferences.first()

    override suspend fun setRunInBackground(run: Boolean) = update { it[RUN_IN_BACKGROUND] = run }

    override suspend fun setStartOnBoot(start: Boolean) = update { it[START_ON_BOOT] = start }

    private suspend fun update(block: suspend (MutablePreferences) -> Unit) {
        try {
            dataStore.edit(block)
        } catch (e: IOException) {
            Log.w(TAG, "Could not save service preferences", e)
        }
    }

    private fun Preferences.toServicePreferences(): ServicePreferences {
        val defaults = ServicePreferences()
        return ServicePreferences(
            runInBackground = this[RUN_IN_BACKGROUND] ?: defaults.runInBackground,
            startOnBoot = this[START_ON_BOOT] ?: defaults.startOnBoot,
        )
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val FILE_NAME = "service"
        val RUN_IN_BACKGROUND = booleanPreferencesKey("run_in_background")
        val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
    }
}
