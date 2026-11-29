package com.soniclibre.app.service

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Starts and stops [EqualizerService] from the app UI.
 *
 * Android 12+ only allows starting a foreground service from the background in limited cases, so
 * the service is started from user actions (opening the app, the Settings switch). Once the user
 * stops it, opening the app again does not restart it automatically during this process lifetime.
 * Remembering that choice across restarts comes with persistent settings (phase 7).
 */
class EqualizerServiceLauncher(private val context: Context) {

    @Volatile
    private var stoppedByUser = false

    /** Called when the app UI comes to the foreground. */
    fun startIfWanted() {
        if (!stoppedByUser) start()
    }

    /** Returns false when the system refused to start the service. */
    fun start(): Boolean {
        stoppedByUser = false
        return try {
            ContextCompat.startForegroundService(context, Intent(context, EqualizerService::class.java))
            true
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+) is an IllegalStateException.
            Log.w(TAG, "Starting the equalizer service was not allowed", e)
            false
        }
    }

    fun stop() {
        onStoppedByUser()
        context.stopService(Intent(context, EqualizerService::class.java))
    }

    /** Also called when the user stops the service from its notification. */
    fun onStoppedByUser() {
        stoppedByUser = true
    }

    private companion object {
        const val TAG = "SonicLibre"
    }
}
