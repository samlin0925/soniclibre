// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/**
 * Where the equalizer applies right now, for one-line summaries (notification, home widget).
 * Never overstated: the global mix only counts as [Global] while it is actually active, and
 * [Global.confirmed] is false until the user confirmed it with the listening test.
 */
sealed interface EffectScope {
    /** The device provides no equalizer effect. */
    data object Unsupported : EffectScope

    /** The background service is not running, so no effects exist. */
    data object Stopped : EffectScope

    /** The service runs but the user turned the equalizer off. */
    data object EqualizerOff : EffectScope

    /** Applied to the global output mix ("all audio"). */
    data class Global(val confirmed: Boolean) : EffectScope

    /**
     * Applied to [count] app sessions; [firstApp] is the oldest one's label or package name,
     * null when neither is known.
     */
    data class Apps(val firstApp: String?, val count: Int) : EffectScope

    /** Running with app sessions, but no app session is processed (for example nothing plays). */
    data object Waiting : EffectScope
}

fun AudioEffectsState.effectScope(): EffectScope {
    val active = sessions.filter { it.status == SessionStatus.Active }
    return when {
        status == EffectStatus.Unsupported -> EffectScope.Unsupported
        !serviceRunning -> EffectScope.Stopped
        !equalizerEnabled -> EffectScope.EqualizerOff
        effectTarget == EffectTarget.GlobalMix && status == EffectStatus.Active ->
            EffectScope.Global(confirmed = globalSupport == GlobalSupport.Supported)
        active.isNotEmpty() -> EffectScope.Apps(active.first().let { it.appLabel ?: it.packageName }, active.size)
        else -> EffectScope.Waiting
    }
}
