package com.soniclibre.app.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.SonicLibreApplication
import com.soniclibre.app.audio.AudioSessionBroadcastReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foreground service that owns the audio effects while SonicLibre runs in the background.
 *
 * - Activates the effect engine on start and deactivates it (releasing every effect) on stop.
 * - Registers the player session broadcast receiver; implicit broadcasts only reach receivers
 *   registered at runtime, and only while the process is not frozen, which a foreground service
 *   guarantees.
 * - Shows the ongoing notification with quick controls.
 * - `START_STICKY`: if the system kills the process, the service is recreated and re-activates.
 */
class EqualizerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var unregisterReceiver: (() -> Unit)? = null
    private lateinit var notifications: EqualizerNotifications

    private val container get() = (application as SonicLibreApplication).container

    override fun onCreate() {
        super.onCreate()
        notifications = EqualizerNotifications(this)
        notifications.ensureChannel()
        startInForeground(container.audioEffectsRepository.state.value.let(notifications::content))

        container.effectEngineLifecycle.activate()
        unregisterReceiver = AudioSessionBroadcastReceiver(container.audioSessionBinder).register(this)

        scope.launch {
            container.audioEffectsRepository.state
                .map(notifications::content)
                .distinctUntilChanged()
                .collect(notifications::show)
        }
        logDebug("Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_EQUALIZER -> {
                val effects = container.audioEffectsRepository
                effects.setEqualizerEnabled(!effects.state.value.equalizerEnabled)
            }
            ACTION_STOP -> {
                container.serviceLauncher.onStoppedByUser()
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        unregisterReceiver?.invoke()
        unregisterReceiver = null
        container.effectEngineLifecycle.deactivate()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        logDebug("Service destroyed")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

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
    }
}
