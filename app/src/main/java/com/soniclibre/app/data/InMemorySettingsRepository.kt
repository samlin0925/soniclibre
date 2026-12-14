// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.AppSettings
import com.soniclibre.app.domain.model.FloatingButtonPosition
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** In-memory settings, for tests and previews. The app uses [DataStoreSettingsRepository]. */
class InMemorySettingsRepository : SettingsRepository {
    private val _settings = MutableStateFlow(AppSettings())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        _settings.update { it.copy(themeMode = mode) }
    }

    override fun setDynamicColor(enabled: Boolean) {
        _settings.update { it.copy(dynamicColor = enabled) }
    }

    override fun setFloatingPanelEnabled(enabled: Boolean) {
        _settings.update { it.copy(floatingPanelEnabled = enabled) }
    }

    override fun setFloatingButtonPosition(position: FloatingButtonPosition) {
        _settings.update { it.copy(floatingButtonPosition = position) }
    }

    override fun setDeveloperToolsEnabled(enabled: Boolean) {
        _settings.update { it.copy(developerToolsEnabled = enabled) }
    }
}
