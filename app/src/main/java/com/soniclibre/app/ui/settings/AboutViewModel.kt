// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.settings

import androidx.lifecycle.ViewModel
import com.soniclibre.app.domain.model.SecretTapCounter
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.SettingsRepository
import com.soniclibre.app.ui.common.containerViewModelFactory

/**
 * Hidden developer tools switch: seven quick taps on the version in About turn the tools on,
 * seven more turn them off. Settings shows no switch for it.
 */
class AboutViewModel(
    private val settings: SettingsRepository,
    private val effects: AudioEffectsRepository,
    private val clock: () -> Long,
) : ViewModel() {
    private val counter = SecretTapCounter()

    /** Returns the new state when this tap toggled the tools, null otherwise. */
    fun onVersionTapped(): Boolean? {
        if (!counter.tap(clock())) return null
        val enable = !settings.settings.value.developerToolsEnabled
        settings.setDeveloperToolsEnabled(enable)
        if (!enable) {
            // Leave no hidden override behind once the tools are out of sight.
            effects.setPreferredEngine(null)
            effects.setSimulateGlobalUnsupported(false)
        }
        return enable
    }

    companion object {
        val Factory = containerViewModelFactory {
            AboutViewModel(it.settingsRepository, it.audioEffectsRepository, android.os.SystemClock::elapsedRealtime)
        }
    }
}
