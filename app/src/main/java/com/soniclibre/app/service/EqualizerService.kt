// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.core.app.ServiceCompat
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.R
import com.soniclibre.app.SonicLibreApplication
import com.soniclibre.app.audio.AudioSessionBroadcastReceiver
import com.soniclibre.app.locale.AppLocales
import com.soniclibre.app.overlay.FloatingPanel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Foreground service that owns the audio effects while SonicLibre runs in the background.
 *
 * - Activates the effect engine on start and deactivates it (releasing every effect) on stop.
 * - Registers the player session broadcast receiver; implicit broadcasts only reach receivers
 *   registered at runtime, and only while the process is not frozen, which a foreground service
 *   guarantees.
 * - Shows the ongoing notification with quick controls, and the floating panel when the user
 *   enabled it and granted the overlay permission. Both go away when the service stops.
 * - `START_STICKY`: if the system kills the process, the service is recreated and re-activates.
 */
class EqualizerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var unregisterReceiver: (() -> Unit)? = null
    private lateinit var notifications: EqualizerNotifications
    private lateinit var floatingPanel: FloatingPanel

    /** False when Android refused to run the service in the foreground; nothing else was set up. */
    private var started = false

    private val container get() = (application as SonicLibreApplication).container

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocales.wrap(newBase))
    }

    override fun onCreate() {
        super.onCreate()
        notifications = EqualizerNotifications(this)
        notifications.ensureChannel()
        val initial = notifications.content(container.audioEffectsRepository.state.value, floatingPanelShown = null)
        try {
            startInForeground(initial)
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+): the system restarted this
            // START_STICKY service while the app is in the background. Stop without effects; the
            // user's choice to run is kept, so opening the app starts it again.
            Log.w(TAG, "Not allowed to run in the foreground; stopping", e)
            stopSelf()
            return
        }
        started = true

        container.effectEngineLifecycle.activate()
        unregisterReceiver = AudioSessionBroadcastReceiver(container.audioSessionBinder).register(this)

        floatingPanel = FloatingPanel(
            service = this,
            onDismissRequest = ::dismissFloatingPanel,
            savedPosition = { container.settingsRepository.settings.value.floatingButtonPosition },
            onPositionChanged = container.settingsRepository::setFloatingButtonPosition,
        )

        scope.launch {
            // The language tick redraws the text after a language change.
            combine(
                container.audioEffectsRepository.state,
                overlayAvailable(),
                container.appLocales.changes,
            ) { state, overlay, languageTick ->
                notifications.content(state, overlay) to languageTick
            }
                .distinctUntilChanged()
                .collect { (content, _) -> notifications.show(content) }
        }
        scope.launch {
            // Channel name and description follow the app language.
            container.appLocales.changes.drop(1).collect { notifications.ensureChannel() }
        }
        scope.launch {
            combine(container.settingsRepository.settings, container.overlayPermission.granted) { settings, granted ->
                settings.floatingPanelEnabled && granted
            }
                .distinctUntilChanged()
                .collect(::setFloatingPanelShown)
        }
        logDebug("Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!started) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_TOGGLE_EQUALIZER -> {
                val effects = container.audioEffectsRepository
                effects.setEqualizerEnabled(!effects.state.value.equalizerEnabled)
            }
            ACTION_TOGGLE_FLOATING_PANEL -> {
                container.overlayPermission.refresh()
                val settings = container.settingsRepository
                settings.setFloatingPanelEnabled(!settings.settings.value.floatingPanelEnabled)
            }
            ACTION_STOP -> {
                container.serviceLauncher.onStoppedByUser()
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (started) floatingPanel.onScreenChanged()
    }

    override fun onDestroy() {
        scope.cancel()
        if (!started) {
            super.onDestroy()
            return
        }
        floatingPanel.hide()
        unregisterReceiver?.invoke()
        unregisterReceiver = null
        container.effectEngineLifecycle.deactivate()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        logDebug("Service destroyed")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** The notification offers the panel toggle only when the permission is granted. */
    private fun overlayAvailable() =
        combine(container.settingsRepository.settings, container.overlayPermission.granted) { settings, granted ->
            if (granted) settings.floatingPanelEnabled else null
        }

    /** "Hide button" or a drop on the dismiss target: turn the panel off and say how to get it back. */
    private fun dismissFloatingPanel() {
        container.settingsRepository.setFloatingPanelEnabled(false)
        Toast.makeText(this, R.string.overlay_hidden_hint, Toast.LENGTH_LONG).show()
    }

    private fun setFloatingPanelShown(shown: Boolean) {
        if (!shown) {
            floatingPanel.hide()
            return
        }
        try {
            floatingPanel.show()
        } catch (e: RuntimeException) {
            // The permission was revoked meanwhile, or the device does not allow overlays.
            Log.w(TAG, "Could not show the floating panel", e)
            container.overlayPermission.refresh()
        }
    }

    private fun startInForeground(content: EqualizerNotifications.Content) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, EqualizerNotifications.NOTIFICATION_ID, notifications.build(content), type)
    }

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message)
    }

    companion object {
        private const val TAG = "SonicLibre"
        const val ACTION_TOGGLE_EQUALIZER = "com.soniclibre.app.action.TOGGLE_EQUALIZER"
        const val ACTION_STOP = "com.soniclibre.app.action.STOP"
        const val ACTION_TOGGLE_FLOATING_PANEL = "com.soniclibre.app.action.TOGGLE_FLOATING_PANEL"
    }
}
