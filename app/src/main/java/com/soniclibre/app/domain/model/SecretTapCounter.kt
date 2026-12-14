// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/**
 * Counts quick taps on a hidden target, like Android's "tap the build number" gesture.
 * [tap] returns true on the tap that completes a run of [requiredTaps], each within
 * [maxGapMillis] of the previous one; the run then starts over. A slow tap starts a new run.
 * Gives no feedback on its own, so an accidental tap or two reveals nothing.
 */
class SecretTapCounter(
    private val requiredTaps: Int = 7,
    private val maxGapMillis: Long = 1_000,
) {
    private var count = 0
    private var lastTapMillis = 0L

    fun tap(nowMillis: Long): Boolean {
        count = if (count > 0 && nowMillis - lastTapMillis <= maxGapMillis) count + 1 else 1
        lastTapMillis = nowMillis
        if (count < requiredTaps) return false
        count = 0
        return true
    }
}
