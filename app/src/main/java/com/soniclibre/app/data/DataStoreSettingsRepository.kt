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
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.soniclibre.app.domain.model.AppSettings
import com.soniclibre.app.domain.model.FloatingButtonPosition
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.IOException

/**
 * [SettingsRepository] on `datastore/settings.preferences_pb`.
 *
 * The first value is read synchronously when the app container is created (one small file), so
 * the first frame already uses the saved theme instead of flashing the default one. Changes
 * update the in-memory state at once and are written in the background.
 */
class DataStoreSettingsRepository(
    context: Context,
    private val scope: CoroutineScope,
    // Tests use their own file and close the DataStore to read it back like a restarted app.
    fileName: String = FILE_NAME,
    dataStoreScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
) : SettingsRepository {

    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = dataStoreScope,
        produceFile = { context.applicationContext.preferencesDataStoreFile(fileName) },
    )

    private val stored = dataStore.data
        .catch { e ->
            if (e !is IOException) throw e
            Log.w(TAG, "Could not read settings", e)
            emit(emptyPreferences())
        }
        .map { it.toAppSettings() }

    private val _settings = MutableStateFlow(runBlocking { stored.first() })
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) = change({ it.copy(themeMode = mode) }) { it[THEME] = mode.name }

    override fun setDynamicColor(enabled: Boolean) =
        change({ it.copy(dynamicColor = enabled) }) { it[DYNAMIC_COLOR] = enabled }

    override fun setFloatingPanelEnabled(enabled: Boolean) =
        change({ it.copy(floatingPanelEnabled = enabled) }) { it[FLOATING_PANEL] = enabled }

    override fun setFloatingButtonPosition(position: FloatingButtonPosition) =
        change({ it.copy(floatingButtonPosition = position) }) {
            it[BUTTON_ON_RIGHT] = position.onRight
            it[BUTTON_Y_FRACTION] = position.yFraction.coerceIn(0f, 1f)
        }

    override fun setDeveloperToolsEnabled(enabled: Boolean) =
        change({ it.copy(developerToolsEnabled = enabled) }) { it[DEVELOPER_TOOLS] = enabled }

    private fun change(inMemory: (AppSettings) -> AppSettings, write: (MutablePreferences) -> Unit) {
        _settings.update(inMemory)
        scope.launch {
            try {
                dataStore.edit { write(it) }
            } catch (e: IOException) {
                Log.w(TAG, "Could not save settings", e)
            }
        }
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val defaults = AppSettings()
        val onRight = this[BUTTON_ON_RIGHT]
        val yFraction = this[BUTTON_Y_FRACTION]
        return AppSettings(
            themeMode = this[THEME]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: defaults.themeMode,
            dynamicColor = this[DYNAMIC_COLOR] ?: defaults.dynamicColor,
            floatingPanelEnabled = this[FLOATING_PANEL] ?: defaults.floatingPanelEnabled,
            floatingButtonPosition = if (onRight != null && yFraction != null) {
                FloatingButtonPosition(onRight, yFraction.coerceIn(0f, 1f))
            } else {
                null
            },
            developerToolsEnabled = this[DEVELOPER_TOOLS] ?: defaults.developerToolsEnabled,
        )
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val FILE_NAME = "settings"
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val FLOATING_PANEL = booleanPreferencesKey("floating_panel")
        val BUTTON_ON_RIGHT = booleanPreferencesKey("floating_button_on_right")
        val BUTTON_Y_FRACTION = floatPreferencesKey("floating_button_y_fraction")
        val DEVELOPER_TOOLS = booleanPreferencesKey("developer_tools")
    }
}
