// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.service

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.soniclibre.app.domain.repository.ServicePreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Starts and stops [EqualizerService].
 *
 * Android 12+ only allows starting a foreground service from the background in limited cases, so
 * the service is started from user actions (opening the app, the Settings switch, the Start
 * button) or from `BOOT_COMPLETED`, which is one of the allowed cases. The user's choice to stop
 * it is saved, so neither opening the app nor a reboot starts it again until they turn it on.
 */
class EqualizerServiceLauncher(
    private val context: Context,
    private val preferences: ServicePreferencesStore,
    private val scope: CoroutineScope,
) {

    /** Called when the app UI comes to the foreground. */
    fun startIfWanted() {
        scope.launch {
            if (preferences.load().runInBackground) startService()
        }
    }

    /** User action. Returns false when the system refused to start the service. */
    fun start(): Boolean {
        scope.launch { preferences.setRunInBackground(true) }
        return startService()
    }

    /** User action from the app. */
    fun stop() {
        onStoppedByUser()
        context.stopService(Intent(context, EqualizerService::class.java))
    }

    /** Also called when the user stops the service from its notification. */
    fun onStoppedByUser() {
        scope.launch { preferences.setRunInBackground(false) }
    }

    fun setStartOnBoot(start: Boolean) {
        scope.launch { preferences.setStartOnBoot(start) }
    }

    /**
     * Called from `BOOT_COMPLETED`. Starts the service only when the user enabled boot start and
     * did not stop the equalizer. Returns true when the service was started.
     */
    suspend fun startOnBootIfWanted(): Boolean {
        if (!preferences.load().shouldStartOnBoot) return false
        return startService()
    }

    private fun startService(): Boolean = try {
        ContextCompat.startForegroundService(context, Intent(context, EqualizerService::class.java))
        true
    } catch (e: IllegalStateException) {
        // ForegroundServiceStartNotAllowedException (API 31+) is an IllegalStateException.
        Log.w(TAG, "Starting the equalizer service was not allowed", e)
        false
    }

    private companion object {
        const val TAG = "SonicLibre"
    }
}
