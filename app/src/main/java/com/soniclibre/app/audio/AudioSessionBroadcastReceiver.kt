// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.audiofx.AudioEffect
import androidx.core.content.ContextCompat
import com.soniclibre.app.domain.repository.AudioSessionBinder

/**
 * Receives the standard audio-session broadcasts that players send when they open or close an
 * audio session for external effects, and forwards them to [binder].
 *
 * Must be registered at runtime (implicit broadcasts do not reach manifest receivers on
 * Android 8+), exported so other apps can reach it. Only the session ID and package name are read.
 */
class AudioSessionBroadcastReceiver(private val binder: AudioSessionBinder) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, INVALID_SESSION)
        val packageName = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)
        when (intent.action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> binder.attachSession(sessionId, packageName)
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> binder.detachSession(sessionId)
        }
    }

    /** Registers this receiver on [context]; returns a function that unregisters it. */
    fun register(context: Context): () -> Unit {
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(context, this, filter, ContextCompat.RECEIVER_EXPORTED)
        return { runCatching { context.unregisterReceiver(this) } }
    }

    private companion object {
        const val INVALID_SESSION = -1
    }
}
