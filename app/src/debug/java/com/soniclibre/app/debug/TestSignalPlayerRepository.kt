package com.soniclibre.app.debug

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import com.soniclibre.app.domain.model.PlayerState
import com.soniclibre.app.domain.model.Track
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.PlayerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

/**
 * Debug-only player that streams generated test signals through an [AudioTrack] with its own
 * audio session, and hands that session to the effect engine. Lets the AudioEffect core be
 * verified by ear without a streaming app. Never included in release builds.
 */
class TestSignalPlayerRepository(
    context: Context,
    private val scope: CoroutineScope,
    private val sessionBinder: AudioSessionBinder,
) : PlayerRepository {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val packageName = context.packageName
    private val signals = listOf(
        TestSignal.PinkNoise to Track("test.pink", "Pink noise", ARTIST, LOOP_MS),
        TestSignal.Tone(60.0) to Track("test.60", "Tone 60 Hz", ARTIST, LOOP_MS),
        TestSignal.Tone(1_000.0) to Track("test.1k", "Tone 1 kHz", ARTIST, LOOP_MS),
        TestSignal.Tone(10_000.0) to Track("test.10k", "Tone 10 kHz", ARTIST, LOOP_MS),
    )

    private val _state = MutableStateFlow(
        PlayerState(
            canAddTracks = false,
            queue = signals.map { it.second },
            currentIndex = 0,
            isPlaying = false,
            positionMs = 0,
            isTestSignal = true,
        ),
    )
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var sessionId = 0
    private var track: AudioTrack? = null
    @Volatile private var currentSignal: TestSignal = TestSignal.PinkNoise
    @Volatile private var writing = false
    private var writer: Thread? = null
    private var ticker: Job? = null

    override fun play() {
        val s = _state.value
        val trackItem = s.currentTrack ?: return
        currentSignal = signals.first { it.second.id == trackItem.id }.first
        val audioTrack = track ?: createTrack() ?: return
        audioTrack.play()
        startWriter(audioTrack)
        _state.update { it.copy(isPlaying = true) }
        startTicker()
    }

    override fun pause() {
        stopWriter()
        track?.pause()
        ticker?.cancel()
        _state.update { it.copy(isPlaying = false) }
    }

    override fun skipToNext() = moveTo(_state.value.currentIndex + 1)

    override fun skipToPrevious() = moveTo(_state.value.currentIndex - 1)

    override fun seekTo(positionMs: Long) {
        _state.update { it.copy(positionMs = positionMs.coerceIn(0, LOOP_MS)) }
    }

    override fun playAt(index: Int) {
        moveTo(index)
        play()
    }

    // The test-signal list is fixed; removing or clearing stops playback and releases the session.
    override fun removeAt(index: Int) = clearQueue()

    override fun clearQueue() {
        pause()
        releaseTrack()
        _state.update { it.copy(positionMs = 0) }
    }

    private fun moveTo(index: Int) {
        val s = _state.value
        if (index !in s.queue.indices) return
        _state.update { it.copy(currentIndex = index, positionMs = 0) }
        currentSignal = signals[index].first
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

    private fun releaseTrack() {
        val t = track ?: return
        sessionBinder.detachSession(sessionId)
        runCatching { t.release() }
        track = null
    }

    private fun startWriter(audioTrack: AudioTrack) {
        if (writing) return
        writing = true
        writer = thread(name = "SonicLibre-TestSignal") {
            val generator = TestSignalGenerator(SAMPLE_RATE)
            val buffer = ShortArray(FRAMES_PER_WRITE)
            while (writing) {
                generator.fill(buffer, currentSignal)
                if (audioTrack.write(buffer, 0, buffer.size) < 0) break
            }
        }
    }

    private fun stopWriter() {
        writing = false
        writer?.join(500)
        writer = null
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                _state.update { it.copy(positionMs = (it.positionMs + TICK_MS) % LOOP_MS) }
            }
        }
    }

    private companion object {
        const val TAG = "SonicLibre"
        const val ARTIST = "Test signal"
        const val SAMPLE_RATE = 48_000
        const val FRAMES_PER_WRITE = 1_024
        const val LOOP_MS = 600_000L
        const val TICK_MS = 500L
    }
}
