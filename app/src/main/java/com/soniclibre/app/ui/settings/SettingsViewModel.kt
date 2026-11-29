package com.soniclibre.app.ui.settings

import androidx.lifecycle.ViewModel
import com.soniclibre.app.domain.model.AppSettings
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.SettingsRepository
import com.soniclibre.app.service.EqualizerServiceLauncher
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val effects: AudioEffectsRepository,
    private val serviceLauncher: EqualizerServiceLauncher,
) : ViewModel() {
    val uiState: StateFlow<AppSettings> = settings.settings

    /** Compatibility mode and the debug-only developer tools. */
    val effectsState: StateFlow<AudioEffectsState> = effects.state

    fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)

    fun setDynamicColor(enabled: Boolean) = settings.setDynamicColor(enabled)

    fun setPreferredEngine(engine: EqEngineType?) = effects.setPreferredEngine(engine)

    fun setCompatibilityMode(enabled: Boolean) = effects.setCompatibilityMode(enabled)

    /** Returns false when Android refused to start the service. */
    fun setServiceRunning(running: Boolean): Boolean = if (running) {
        serviceLauncher.start()
    } else {
        serviceLauncher.stop()
        true
    }

    companion object {
        val Factory = containerViewModelFactory {
            SettingsViewModel(it.settingsRepository, it.audioEffectsRepository, it.serviceLauncher)
        }
    }
}
