// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.soniclibre.app.R
import com.soniclibre.app.SonicLibreApplication
import com.soniclibre.app.di.AppContainer
import com.soniclibre.app.locale.AppLocales
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Handles home widget buttons through the same repositories as the app and the notification; the
 * widget never touches audio effects. Every control starts the service when it is stopped: a tap
 * on a widget lets Android 12+ start a foreground service from the background, and a refusal
 * (`ForegroundServiceStartNotAllowedException`) is caught by the service launcher and shown.
 * Settings changed while the service cannot start are saved and applied when it runs again.
 */
class HomeWidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as SonicLibreApplication).container
        when (intent.action) {
            ACTION_SET_EQUALIZER -> {
                ensureServiceRunning(context, container)
                container.audioEffectsRepository.setEqualizerEnabled(intent.getBooleanExtra(EXTRA_ENABLED, true))
            }
            ACTION_PREVIOUS_PRESET, ACTION_NEXT_PRESET -> {
                val presetId = intent.getStringExtra(EXTRA_PRESET_ID) ?: return
                ensureServiceRunning(context, container)
                selectPreset(container, presetId)
            }
            ACTION_SET_FLOATING_PANEL -> {
                val show = intent.getBooleanExtra(EXTRA_ENABLED, true)
                container.overlayPermission.refresh()
                if (show) ensureServiceRunning(context, container)
                container.settingsRepository.setFloatingPanelEnabled(show)
            }
        }
    }

    private fun ensureServiceRunning(context: Context, container: AppContainer) {
        if (container.audioEffectsRepository.state.value.serviceRunning) return
        if (!container.serviceLauncher.start()) {
            Toast.makeText(AppLocales.wrap(context.applicationContext), R.string.widget_start_failed, Toast.LENGTH_LONG).show()
        }
    }

    /** Custom presets load asynchronously when the process was just started for this tap. */
    private fun selectPreset(container: AppContainer, presetId: String) {
        val presets = container.presetRepository.presets
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            try {
                val preset = withTimeoutOrNull(PRESET_LOAD_TIMEOUT_MS) {
                    presets.first { list -> list.any { it.id == presetId } }
                }?.first { it.id == presetId }
                // A preset deleted since the widget was drawn is simply ignored.
                preset?.let(container.audioEffectsRepository::selectPreset)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SET_EQUALIZER = "com.soniclibre.app.widget.SET_EQUALIZER"
        const val ACTION_PREVIOUS_PRESET = "com.soniclibre.app.widget.PREVIOUS_PRESET"
        const val ACTION_NEXT_PRESET = "com.soniclibre.app.widget.NEXT_PRESET"
        const val ACTION_SET_FLOATING_PANEL = "com.soniclibre.app.widget.SET_FLOATING_PANEL"
        const val EXTRA_ENABLED = "enabled"
        const val EXTRA_PRESET_ID = "preset_id"
        private const val PRESET_LOAD_TIMEOUT_MS = 3_000L
    }
}
