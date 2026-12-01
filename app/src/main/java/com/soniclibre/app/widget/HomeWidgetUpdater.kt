// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.HomeWidgetState
import com.soniclibre.app.domain.model.homeWidgetState
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.PresetRepository
import com.soniclibre.app.domain.repository.SettingsRepository
import com.soniclibre.app.locale.AppLocales
import com.soniclibre.app.overlay.OverlayPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps every placed home widget in sync with the app state. Changes from the app, the
 * notification, the floating panel or the widget itself all go through the repositories, so
 * observing them covers every source. Widgets are redrawn only when what they show changes
 * ([HomeWidgetState] has no band levels), never on a timer (`updatePeriodMillis` is 0).
 */
class HomeWidgetUpdater(
    private val context: Context,
    private val effects: AudioEffectsRepository,
    private val presets: PresetRepository,
    private val settings: SettingsRepository,
    private val overlayPermission: OverlayPermission,
    private val appLocales: AppLocales,
    private val scope: CoroutineScope,
) {
    private val renderer = HomeWidgetRenderer(context)

    /** Null until the effect engine restored the saved settings. */
    private val current = MutableStateFlow<HomeWidgetState?>(null)

    /** Null on devices without home widget support (some head units). */
    private val manager: AppWidgetManager? =
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_APP_WIDGETS)) {
            AppWidgetManager.getInstance(context)
        } else {
            null
        }

    /** Called once per process (from the Application). */
    fun start() {
        if (manager == null) return
        scope.launch {
            combine(
                // The placeholder state before the saved settings are restored would flash "off".
                effects.state.filter { it !== AudioEffectsState.Disconnected },
                presets.presets,
                settings.settings,
                overlayPermission.granted,
                // The language tick redraws the text after a language change.
                appLocales.changes,
            ) { effects, presets, settings, overlay, languageTick ->
                homeWidgetState(effects, presets, settings.floatingPanelEnabled, overlay) to languageTick
            }
                .distinctUntilChanged()
                .collect { (state, _) ->
                    current.value = state
                    updateAll(state)
                }
        }
    }

    /**
     * Redraws [appWidgetIds] of [provider] once the state is known (after a reboot, an app update
     * or a resize). Waits at most [READY_TIMEOUT_MS]; [start] draws them later otherwise.
     */
    suspend fun refresh(provider: Class<out HomeWidgetProvider>, appWidgetIds: IntArray) {
        val state = withTimeoutOrNull(READY_TIMEOUT_MS) { current.filterNotNull().first() } ?: return
        update(provider, appWidgetIds, state)
    }

    private fun updateAll(state: HomeWidgetState) {
        val manager = manager ?: return
        for (provider in PROVIDERS) {
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, provider)) }.getOrNull()
            if (ids != null && ids.isNotEmpty()) update(provider, ids, state)
        }
    }

    private fun update(provider: Class<out HomeWidgetProvider>, appWidgetIds: IntArray, state: HomeWidgetState) {
        val manager = manager ?: return
        val defaultMedium = provider == MediumHomeWidgetProvider::class.java
        for (id in appWidgetIds) {
            try {
                manager.updateAppWidget(id, renderer.render(state, manager.getAppWidgetOptions(id), defaultMedium))
            } catch (e: RuntimeException) {
                // The launcher (host) died or the widget was removed meanwhile.
                Log.w(TAG, "Updating home widget $id failed", e)
            }
        }
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val READY_TIMEOUT_MS = 5_000L
        val PROVIDERS = listOf(SmallHomeWidgetProvider::class.java, MediumHomeWidgetProvider::class.java)
    }
}
