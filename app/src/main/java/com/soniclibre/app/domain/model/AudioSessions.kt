// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** Health of the effects attached to one audio session. */
enum class SessionStatus {
    /** Effects are attached and under our control. */
    Active,

    /** Another app (equalizer, vendor effect, player EQ) currently holds control. */
    NoControl,

    /** Effect creation or an effect call failed for this session. */
    Error,

    /**
     * No effects on this session because the global output mix already processes it;
     * attaching here too would apply the EQ twice.
     */
    Bypassed,
}

/** An audio session SonicLibre has attached effects to, for "connected apps" in the UI. */
data class ConnectedSession(
    val sessionId: Int,
    /** Package that opened the session; null when the sender did not say. */
    val packageName: String?,
    /** User-visible app name; null when it cannot be resolved (fall back to [packageName]). */
    val appLabel: String?,
    val status: SessionStatus,
)

/**
 * Overall status for a set of sessions: active if any session is active, otherwise "no control"
 * if any session lost control, otherwise error. [SessionStatus.Bypassed] sessions are ignored.
 * Null when there is no session with effects.
 */
fun aggregateSessionStatus(statuses: Collection<SessionStatus>): EffectStatus? = when {
    statuses.none { it != SessionStatus.Bypassed } -> null
    SessionStatus.Active in statuses -> EffectStatus.Active
    SessionStatus.NoControl in statuses -> EffectStatus.NoControl
    else -> EffectStatus.Error
}

/**
 * Tracks which audio sessions are open, in opening order, with a hard limit so a misbehaving
 * player that never closes its sessions cannot exhaust effect resources.
 *
 * Pure bookkeeping: the caller creates and releases the actual effects based on the results.
 */
class SessionRegistry(private val maxSessions: Int = MAX_SESSIONS) {

    data class Entry(val sessionId: Int, val packageName: String?)

    sealed interface OpenResult {
        /** Session ID ≤ 0: 0 is the global mix (attached by the controller itself) and negative is invalid. */
        data object Invalid : OpenResult

        /** Already open; nothing to do. */
        data object AlreadyOpen : OpenResult

        /** Newly opened. [evicted] is the oldest session dropped to stay within the limit. */
        data class Opened(val entry: Entry, val evicted: Entry?) : OpenResult
    }

    private val open = LinkedHashMap<Int, Entry>()

    /** Open sessions, oldest first. */
    val entries: List<Entry> get() = open.values.toList()

    init {
        require(maxSessions > 0) { "maxSessions must be positive" }
    }

    fun open(sessionId: Int, packageName: String?): OpenResult {
        if (sessionId <= 0) return OpenResult.Invalid
        if (sessionId in open) return OpenResult.AlreadyOpen
        val evicted = if (open.size >= maxSessions) open.remove(open.keys.first()) else null
        val entry = Entry(sessionId, packageName)
        open[sessionId] = entry
        return OpenResult.Opened(entry, evicted)
    }

    /** Returns the closed entry, or null when the session was not open. */
    fun close(sessionId: Int): Entry? = open.remove(sessionId)

    fun clear() = open.clear()

    companion object {
        const val MAX_SESSIONS = 8
    }
}
