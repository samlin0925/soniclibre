package com.soniclibre.app.ui.settings

import androidx.lifecycle.ViewModel
import com.soniclibre.app.domain.model.AppSettings
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.domain.repository.SettingsRepository
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(private val settings: SettingsRepository) : ViewModel() {
    val uiState: StateFlow<AppSettings> = settings.settings

    fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)

    fun setDynamicColor(enabled: Boolean) = settings.setDynamicColor(enabled)

    companion object {
        val Factory = containerViewModelFactory { SettingsViewModel(it.settingsRepository) }
    }
}
