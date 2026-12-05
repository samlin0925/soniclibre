// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.settings

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soniclibre.app.domain.model.AppLanguage
import com.soniclibre.app.domain.model.AppSettings
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.ServicePreferences
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.ServicePreferencesStore
import com.soniclibre.app.domain.repository.SettingsRepository
import com.soniclibre.app.domain.repository.TestSignalPlayer
import com.soniclibre.app.locale.AppLocales
import com.soniclibre.app.overlay.OverlayPermission
import com.soniclibre.app.service.EqualizerServiceLauncher
import com.soniclibre.app.service.PowerSettings
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val effects: AudioEffectsRepository,
    private val serviceLauncher: EqualizerServiceLauncher,
    private val overlayPermission: OverlayPermission,
    servicePreferencesStore: ServicePreferencesStore,
    private val powerSettings: PowerSettings,
    private val appLocales: AppLocales,
    /** Debug builds only. */
    val testSignalPlayer: TestSignalPlayer?,
) : ViewModel() {
    val uiState: StateFlow<AppSettings> = settings.settings

    /** Connection mode, global support and the debug-only developer tools. */
    val effectsState: StateFlow<AudioEffectsState> = effects.state

    fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)

    /** Null when following the system language. */
    val language: StateFlow<AppLanguage?> = appLocales.selected

    /** Re-read when Settings resumes, in case a system-side change was read too early. */
    fun refreshLanguage() = appLocales.refreshSelected()

    /** Returns true when the caller must recreate the activity (Android 8–12). */
    fun setLanguage(language: AppLanguage?): Boolean {
        if (language == appLocales.selected.value) return false
        appLocales.select(language)
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    }

    fun setDynamicColor(enabled: Boolean) = settings.setDynamicColor(enabled)

    fun setPreferredEngine(engine: EqEngineType?) = effects.setPreferredEngine(engine)

    fun setConnectionMode(mode: ConnectionMode) = effects.setConnectionMode(mode)

    fun setSimulateGlobalUnsupported(simulate: Boolean) = effects.setSimulateGlobalUnsupported(simulate)

    fun setOutputProfilesEnabled(enabled: Boolean) = effects.setOutputProfilesEnabled(enabled)

    fun forgetOtherOutputs() = effects.forgetOtherOutputs()

    fun setCorrectionFeatureEnabled(enabled: Boolean) = effects.setCorrectionFeatureEnabled(enabled)

    val overlayPermissionGranted: StateFlow<Boolean> = overlayPermission.granted

    val servicePreferences: StateFlow<ServicePreferences> = servicePreferencesStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ServicePreferences())

    fun setStartOnBoot(start: Boolean) = serviceLauncher.setStartOnBoot(start)

    /** Re-read when Settings resumes; Android has no callback for this. */
    fun isIgnoringBatteryOptimizations(): Boolean = powerSettings.isIgnoringBatteryOptimizations()

    val hasVendorAutostart: Boolean get() = powerSettings.hasVendorAutostart

    /** Both return false when the device has no such screen. */
    fun openBatteryOptimizationSettings(): Boolean = powerSettings.openBatteryOptimizationSettings()

    fun openAutostartSettings(): Boolean = powerSettings.openAutostartSettings()

    fun refreshOverlayPermission() = overlayPermission.refresh()

    /**
     * Turns the floating panel on or off. Turning it on without the permission opens the system
     * screen; the panel appears once the permission is granted. Returns false when the device
     * has no such screen.
     */
    fun setFloatingPanelEnabled(enabled: Boolean): Boolean {
        settings.setFloatingPanelEnabled(enabled)
        return !enabled || overlayPermission.granted.value || overlayPermission.openSettings()
    }

    /** Returns false when Android refused to start the service. */
    fun setServiceRunning(running: Boolean): Boolean = if (running) {
        serviceLauncher.start()
    } else {
        serviceLauncher.stop()
        true
    }

    companion object {
        val Factory = containerViewModelFactory {
            SettingsViewModel(
                it.settingsRepository,
                it.audioEffectsRepository,
                it.serviceLauncher,
                it.overlayPermission,
                it.servicePreferences,
                it.powerSettings,
                it.appLocales,
                it.testSignalPlayer,
            )
        }
    }
}
