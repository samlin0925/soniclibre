// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** How SonicLibre reaches other apps' audio. */
enum class ConnectionMode {
    /** Global output mix (session 0) first; app session broadcasts when the device does not support it. */
    Auto,

    /** Only sessions that players announce by broadcast; the global output mix is never touched. */
    AppSessionsOnly,
}

/** Where the effects currently run. The two are never used together, so audio is processed once. */
enum class EffectTarget { GlobalMix, AppSessions }

/** API-level result of putting effects on the global output mix. */
enum class GlobalApiCheck {
    /** Created, under our control, and the effect reports itself enabled. */
    Working,

    /** The effect could not be created on session 0. */
    CreationFailed,

    /** Created, but stays disabled after enabling it: the device ignores effects on session 0. */
    NotEnabled,

    /** Created, but another app (vendor effect, other equalizer) holds control right now. */
    NoControl,

    /** It was working, then an effect call failed. */
    Failed,
}

/**
 * Whether the global output mix really works on this device.
 *
 * Android has no public API telling whether effects on session 0 change what is heard, and
 * SonicLibre does not record audio to find out, so a working effect is only [Unverified] until
 * the user confirms it by listening.
 */
enum class GlobalSupport {
    /** API check passed and the user heard the difference. */
    Supported,

    /** API check passed; not confirmed by listening yet. Never shown as "working". */
    Unverified,

    /** The device rejects or ignores session 0 effects, or the user heard no difference. */
    Unsupported,

    /** Temporarily not usable (another app holds control, or an effect call failed). */
    Unavailable,
}

/**
 * Combines the API check with the listening test answer ([heard]; null when not asked yet).
 * A permanent API failure or a "no difference" answer means unsupported; a temporary problem
 * means unavailable, whatever the user answered before.
 */
fun evaluateGlobalSupport(check: GlobalApiCheck, heard: Boolean?): GlobalSupport = when {
    check == GlobalApiCheck.CreationFailed || check == GlobalApiCheck.NotEnabled -> GlobalSupport.Unsupported
    heard == false -> GlobalSupport.Unsupported
    check == GlobalApiCheck.NoControl || check == GlobalApiCheck.Failed -> GlobalSupport.Unavailable
    heard == true -> GlobalSupport.Supported
    else -> GlobalSupport.Unverified
}

/** The global mix is used in automatic mode while it is (possibly) working; app sessions otherwise. */
fun chooseEffectTarget(mode: ConnectionMode, support: GlobalSupport?): EffectTarget = when {
    mode == ConnectionMode.Auto &&
        (support == GlobalSupport.Supported || support == GlobalSupport.Unverified) -> EffectTarget.GlobalMix
    else -> EffectTarget.AppSessions
}

/** Status lines to show the user, most important first. */
enum class ScopeNotice {
    Stopped,
    EqUnsupported,
    GlobalUnverified,
    GlobalUnsupported,
    GlobalUnavailable,
    NotConnected,
    NoControl,
    Error,
}

/**
 * What to tell the user about where the EQ applies. Honest by construction: an unconfirmed
 * global mix, an unsupported global mix and a fallback to app sessions are always reported.
 */
fun scopeNotices(state: AudioEffectsState): List<ScopeNotice> = buildList {
    when (state.status) {
        EffectStatus.Stopped -> return listOf(ScopeNotice.Stopped)
        EffectStatus.Unsupported -> return listOf(ScopeNotice.EqUnsupported)
        else -> Unit
    }
    when (state.globalSupport) {
        GlobalSupport.Unverified -> if (state.effectTarget == EffectTarget.GlobalMix) add(ScopeNotice.GlobalUnverified)
        GlobalSupport.Unsupported -> add(ScopeNotice.GlobalUnsupported)
        GlobalSupport.Unavailable -> add(ScopeNotice.GlobalUnavailable)
        GlobalSupport.Supported, null -> Unit
    }
    when (state.status) {
        EffectStatus.NotConnected -> add(ScopeNotice.NotConnected)
        EffectStatus.NoControl -> add(ScopeNotice.NoControl)
        EffectStatus.Error -> add(ScopeNotice.Error)
        else -> Unit
    }
}

/** How sure we are that the EQ is changing what the user hears. */
enum class AppliedLevel {
    /** Off, stopped, or not attached to any audio. */
    NotApplied,

    /** Running on the global mix, not confirmed by listening. */
    Unconfirmed,

    /** Running on the confirmed global mix, or on at least one app session under our control. */
    Confirmed,
}

val AudioEffectsState.appliedLevel: AppliedLevel
    get() = when {
        !equalizerEnabled || status != EffectStatus.Active -> AppliedLevel.NotApplied
        effectTarget == EffectTarget.GlobalMix && globalSupport != GlobalSupport.Supported -> AppliedLevel.Unconfirmed
        else -> AppliedLevel.Confirmed
    }
