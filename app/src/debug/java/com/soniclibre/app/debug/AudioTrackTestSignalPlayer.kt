// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.debug

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.TestSignal
import com.soniclibre.app.domain.repository.TestSignalPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread

/**
 * Debug-only [TestSignalPlayer]: streams generated audio through an [AudioTrack] with its own
 * audio session and hands that session to the effect engine (as a player's session broadcast
 * would). With the global mix in use the session is only tracked; either way the EQ is audible.
 * Never included in release builds.
 */
class AudioTrackTestSignalPlayer(
    context: Context,
    private val sessionBinder: AudioSessionBinder,
) : TestSignalPlayer {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val packageName = context.packageName

    private val _playing = MutableStateFlow<TestSignal?>(null)
    override val playing: StateFlow<TestSignal?> = _playing.asStateFlow()

    private var sessionId = 0
    private var track: AudioTrack? = null
    @Volatile private var waveform: Waveform = Waveform.PinkNoise
    @Volatile private var writing = false
    private var writer: Thread? = null

    @Synchronized
    override fun play(signal: TestSignal) {
        waveform = signal.waveform()
        val audioTrack = track ?: createTrack() ?: return
        audioTrack.play()
        startWriter(audioTrack)
        _playing.value = signal
    }

    @Synchronized
    override fun stop() {
        writing = false
        writer?.join(500)
        writer = null
        track?.let { t ->
            sessionBinder.detachSession(sessionId)
            runCatching { t.stop() }
            runCatching { t.release() }
        }
        track = null
        _playing.value = null
    }

    private fun TestSignal.waveform(): Waveform = when (this) {
        TestSignal.PinkNoise -> Waveform.PinkNoise
        TestSignal.Tone60Hz -> Waveform.Tone(60.0)
        TestSignal.Tone1kHz -> Waveform.Tone(1_000.0)
        TestSignal.Tone10kHz -> Waveform.Tone(10_000.0)
    }

    private fun createTrack(): AudioTrack? {
        if (sessionId == 0) sessionId = audioManager.generateAudioSessionId()
        val minBuffer = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuffer * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setSessionId(sessionId)
                .build()
        }.onFailure { Log.w(TAG, "Test signal AudioTrack creation failed", it) }
            .getOrNull()
            ?.also {
                track = it
                // Attach effects before audio starts so the very first samples are processed.
                sessionBinder.attachSession(sessionId, packageName)
            }
    }

    private fun startWriter(audioTrack: AudioTrack) {
        if (writing) return
        writing = true
        writer = thread(name = "SonicLibre-TestSignal") {
            val generator = TestSignalGenerator(SAMPLE_RATE)
            val buffer = ShortArray(FRAMES_PER_WRITE)
            while (writing) {
                generator.fill(buffer, waveform)
                if (audioTrack.write(buffer, 0, buffer.size) < 0) break
            }
        }
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val SAMPLE_RATE = 48_000
        const val FRAMES_PER_WRITE = 1_024
    }
}
