// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.soniclibre.app.MainActivity
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.HomeWidgetState
import com.soniclibre.app.domain.model.PresetLabel
import com.soniclibre.app.locale.AppLocales
import com.soniclibre.app.service.scopeText
import com.soniclibre.app.service.shortScopeText
import com.soniclibre.app.ui.common.labelRes

/**
 * Builds the home widget [RemoteViews] from a [HomeWidgetState]. Two layouts: small (power button
 * and status) and medium (status plus previous / power / next / panel buttons). Android 12+ picks
 * the layout from the actual size itself; older versions choose from the size options the
 * launcher reports.
 */
class HomeWidgetRenderer(private val appContext: Context) {

    /** Strings in the app language (Android 8–12 keep it themselves, see AppLocales). */
    private lateinit var context: Context


    fun render(state: HomeWidgetState, options: Bundle, defaultMedium: Boolean): RemoteViews {
        context = AppLocales.wrap(appContext)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RemoteViews(
                mapOf(
                    SizeF(0f, 0f) to build(state, R.layout.widget_small),
                    SizeF(MEDIUM_MIN_WIDTH_DP, MEDIUM_MIN_HEIGHT_DP) to build(state, R.layout.widget_medium),
                ),
            )
        } else {
            build(state, if (isMedium(options, defaultMedium)) R.layout.widget_medium else R.layout.widget_small)
        }
    }

    /** Pre-Android 12: portrait shows the min width and max height; 0 means the launcher did not say. */
    private fun isMedium(options: Bundle, default: Boolean): Boolean {
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (width == 0 || height == 0) return default
        return width >= MEDIUM_MIN_WIDTH_DP && height >= MEDIUM_MIN_HEIGHT_DP
    }

    private fun build(state: HomeWidgetState, @LayoutRes layout: Int): RemoteViews =
        RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.widget_preset, presetText(state))
            val medium = layout == R.layout.widget_medium
            setTextViewText(
                R.id.widget_status,
                if (medium) scopeText(context, state.scope) else shortScopeText(context, state.scope),
            )
            setOnClickPendingIntent(R.id.widget_info, openApp())
            bindPower(state)
            if (medium) {
                bindPresetButton(R.id.widget_previous, HomeWidgetActionReceiver.ACTION_PREVIOUS_PRESET, state.previousPresetId, state)
                bindPresetButton(R.id.widget_next, HomeWidgetActionReceiver.ACTION_NEXT_PRESET, state.nextPresetId, state)
                bindPanel(state)
            }
        }

    private fun presetText(state: HomeWidgetState): String {
        val name = when (val preset = state.preset) {
            PresetLabel.None -> context.getString(R.string.preset_none)
            is PresetLabel.BuiltIn -> context.getString(preset.preset.labelRes)
            is PresetLabel.Custom -> preset.name
        }
        return if (state.presetModified) context.getString(R.string.preset_modified_suffix, name) else name
    }

    private fun RemoteViews.bindPower(state: HomeWidgetState) {
        // Lit only while the equalizer actually runs; stopped or off look the same (not applied).
        val on = state.supported && state.serviceRunning && state.equalizerEnabled
        setInt(R.id.widget_power, "setBackgroundResource", if (on) R.drawable.widget_button_on else R.drawable.widget_button_off)
        setImageViewResource(R.id.widget_power, if (on) R.drawable.ic_widget_power_on else R.drawable.ic_widget_power_off)
        val description = when {
            !state.supported -> R.string.widget_cd_open_app
            !state.serviceRunning -> R.string.widget_cd_start
            state.equalizerEnabled -> R.string.widget_cd_eq_off
            else -> R.string.widget_cd_eq_on
        }
        setContentDescription(R.id.widget_power, context.getString(description))
        val click = when {
            !state.supported -> openApp()
            // Stopped: start the service with the equalizer on, whatever the saved switch says.
            !state.serviceRunning -> action(HomeWidgetActionReceiver.ACTION_SET_EQUALIZER, REQUEST_POWER) {
                putExtra(HomeWidgetActionReceiver.EXTRA_ENABLED, true)
            }
            // An explicit value, not a toggle, so a stale widget can never flip it the wrong way.
            else -> action(HomeWidgetActionReceiver.ACTION_SET_EQUALIZER, REQUEST_POWER) {
                putExtra(HomeWidgetActionReceiver.EXTRA_ENABLED, !state.equalizerEnabled)
            }
        }
        setOnClickPendingIntent(R.id.widget_power, click)
    }

    private fun RemoteViews.bindPresetButton(viewId: Int, action: String, presetId: String?, state: HomeWidgetState) {
        val click = if (presetId == null || !state.supported) {
            openApp()
        } else {
            action(action, if (action == HomeWidgetActionReceiver.ACTION_NEXT_PRESET) REQUEST_NEXT else REQUEST_PREVIOUS) {
                putExtra(HomeWidgetActionReceiver.EXTRA_PRESET_ID, presetId)
            }
        }
        setOnClickPendingIntent(viewId, click)
    }

    private fun RemoteViews.bindPanel(state: HomeWidgetState) {
        val shown = state.floatingPanelShown
        if (shown == null || !state.supported) {
            // Without the overlay permission, fine adjustment happens in the app.
            setImageViewResource(R.id.widget_panel, R.drawable.ic_widget_tune)
            setContentDescription(R.id.widget_panel, context.getString(R.string.widget_cd_open_app))
            setOnClickPendingIntent(R.id.widget_panel, openApp())
            return
        }
        setImageViewResource(R.id.widget_panel, R.drawable.ic_widget_panel)
        setContentDescription(
            R.id.widget_panel,
            context.getString(if (shown) R.string.widget_cd_hide_panel else R.string.widget_cd_show_panel),
        )
        setOnClickPendingIntent(
            R.id.widget_panel,
            action(HomeWidgetActionReceiver.ACTION_SET_FLOATING_PANEL, REQUEST_PANEL) {
                putExtra(HomeWidgetActionReceiver.EXTRA_ENABLED, !shown)
            },
        )
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_OPEN,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(action: String, requestCode: Int, extras: Intent.() -> Unit): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, HomeWidgetActionReceiver::class.java).setAction(action).apply(extras),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private companion object {
        /** From this size (dp) the medium layout is used. */
        const val MEDIUM_MIN_WIDTH_DP = 200f
        const val MEDIUM_MIN_HEIGHT_DP = 100f

        const val REQUEST_OPEN = 100
        const val REQUEST_POWER = 101
        const val REQUEST_PREVIOUS = 102
        const val REQUEST_NEXT = 103
        const val REQUEST_PANEL = 104
    }
}
