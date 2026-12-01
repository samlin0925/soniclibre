// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.soniclibre.app.domain.model.AudioPreferences
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.GlobalVerdict
import com.soniclibre.app.domain.repository.AudioPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import java.io.IOException

/**
 * [AudioPreferencesStore] on a Preferences DataStore file (`datastore/audio.preferences_pb`).
 * Unknown or corrupt values read as defaults, so a bad file never blocks the equalizer.
 */
class DataStoreAudioPreferencesStore(context: Context) : AudioPreferencesStore {

    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
    )

    override suspend fun load(): AudioPreferences = try {
        dataStore.data.first().toAudioPreferences()
    } catch (e: IOException) {
        Log.w(TAG, "Could not read audio preferences", e)
        AudioPreferences()
    }

    override suspend fun save(preferences: AudioPreferences) {
        try {
            dataStore.edit { prefs ->
                prefs[CONNECTION_MODE] = preferences.connectionMode.name
                val verdict = preferences.globalVerdict
                if (verdict == null) {
                    prefs.remove(VERDICT_FINGERPRINT)
                    prefs.remove(VERDICT_HEARD)
                } else {
                    prefs[VERDICT_FINGERPRINT] = verdict.deviceFingerprint
                    prefs[VERDICT_HEARD] = verdict.heard
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Could not save audio preferences", e)
        }
    }

    private fun Preferences.toAudioPreferences(): AudioPreferences {
        val mode = this[CONNECTION_MODE]
            ?.let { name -> ConnectionMode.entries.firstOrNull { it.name == name } }
            ?: ConnectionMode.Auto
        val fingerprint = this[VERDICT_FINGERPRINT]
        val heard = this[VERDICT_HEARD]
        val verdict = if (fingerprint != null && heard != null) GlobalVerdict(fingerprint, heard) else null
        return AudioPreferences(connectionMode = mode, globalVerdict = verdict)
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val FILE_NAME = "audio"
        val CONNECTION_MODE = stringPreferencesKey("connection_mode")
        val VERDICT_FINGERPRINT = stringPreferencesKey("global_verdict_fingerprint")
        val VERDICT_HEARD = booleanPreferencesKey("global_verdict_heard")
    }
}
