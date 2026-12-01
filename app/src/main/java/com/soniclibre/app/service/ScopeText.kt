// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.service

import android.content.Context
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.EffectScope

/** One-line [EffectScope] text for views outside Compose (notification, home widget). */
fun scopeText(context: Context, scope: EffectScope): String = when (scope) {
    EffectScope.Unsupported -> context.getString(R.string.status_unsupported)
    EffectScope.Stopped -> context.getString(R.string.widget_status_stopped)
    EffectScope.EqualizerOff -> context.getString(R.string.notification_eq_off)
    is EffectScope.Global -> context.getString(
        if (scope.confirmed) R.string.summary_global else R.string.summary_global_unverified,
    )
    is EffectScope.Apps -> {
        val first = scope.firstApp ?: context.getString(R.string.session_unknown_app)
        if (scope.count == 1) {
            context.getString(R.string.summary_one_app, first)
        } else {
            val more = scope.count - 1
            context.resources.getQuantityString(R.plurals.summary_more_apps, more, first, more)
        }
    }
    EffectScope.Waiting -> context.getString(R.string.notification_waiting)
}

/**
 * A few words for the 2x1 home widget. Keeps the qualifier that matters ("not confirmed")
 * rather than a sentence that would be cut off before it.
 */
fun shortScopeText(context: Context, scope: EffectScope): String = when (scope) {
    EffectScope.Unsupported -> context.getString(R.string.widget_short_unsupported)
    EffectScope.Stopped -> context.getString(R.string.widget_status_stopped)
    EffectScope.EqualizerOff -> context.getString(R.string.widget_short_eq_off)
    is EffectScope.Global -> context.getString(
        if (scope.confirmed) R.string.widget_short_global else R.string.widget_short_global_unverified,
    )
    is EffectScope.Apps -> {
        val first = scope.firstApp ?: context.getString(R.string.session_unknown_app)
        if (scope.count == 1) first else context.getString(R.string.widget_short_apps_more, first, scope.count - 1)
    }
    EffectScope.Waiting -> context.getString(R.string.widget_short_waiting)
}
