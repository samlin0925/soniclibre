// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.soniclibre.app.MainActivity
import com.soniclibre.app.R
import com.soniclibre.app.SonicLibreApplication
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.effectScope
import com.soniclibre.app.locale.AppLocales
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings tile: a tap turns the equalizer on or off, a long press opens the app (through
 * `QS_TILE_PREFERENCES` on [MainActivity]). Goes through the same repository as the app, the
 * notification and the widget, and shows the same never-overstated scope text as its subtitle.
 *
 * When the service is stopped, a tap starts it with the EQ on. If Android refuses to start it
 * from here, the app is opened instead, which starts it.
 */
class EqualizerTileService : TileService() {

    private var listening: CoroutineScope? = null

    private val container get() = (application as SonicLibreApplication).container

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocales.wrap(newBase))
    }

    override fun onStartListening() {
        super.onStartListening()
        listening?.cancel()
        listening = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope ->
            scope.launch { container.audioEffectsRepository.state.collect(::render) }
        }
    }

    override fun onStopListening() {
        listening?.cancel()
        listening = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val state = container.audioEffectsRepository.state.value
        when {
            state.status == EffectStatus.Unsupported -> openApp()
            !state.serviceRunning -> {
                if (container.serviceLauncher.start()) {
                    container.audioEffectsRepository.setEqualizerEnabled(true)
                } else {
                    openApp()
                }
            }
            else -> container.audioEffectsRepository.setEqualizerEnabled(!state.equalizerEnabled)
        }
    }

    private fun render(state: AudioEffectsState) {
        val tile = qsTile ?: return
        tile.state = when {
            state.status == EffectStatus.Unsupported -> Tile.STATE_UNAVAILABLE
            state.serviceRunning && state.equalizerEnabled -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = shortScopeText(this, state.effectScope())
        }
        tile.updateTile()
    }

    /** On the lock screen the user unlocks first; toggling the EQ itself needs no unlock. */
    private fun openApp() {
        if (isLocked) unlockAndRun(::startApp) else startApp()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun startApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
