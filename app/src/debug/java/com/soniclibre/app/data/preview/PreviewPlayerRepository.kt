package com.soniclibre.app.data.preview

import com.soniclibre.app.domain.model.PlayerState
import com.soniclibre.app.domain.model.Track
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

/** Debug-only simulated player: a fixed queue and a ticking position. Produces no audio. */
class PreviewPlayerRepository(private val scope: CoroutineScope) : PlayerRepository {
    private val _state = MutableStateFlow(
        PlayerState(
            canAddTracks = false,
            queue = listOf(
                Track("preview-1", "Preview Track One", "SonicLibre", 185_000),
                Track("preview-2", "Preview Track Two", null, 242_000),
                Track("preview-3", "A Much Longer Preview Track Title For Layout Testing", "Preview Artist", 61_000),
            ),
            currentIndex = 0,
            isPlaying = false,
            positionMs = 0,
            isPreview = true,
        ),
    )
    override val state: StateFlow<PlayerState> = _state.asStateFlow()
    private var ticker: Job? = null

    override fun play() {
        if (_state.value.currentTrack == null) return
        _state.update { it.copy(isPlaying = true) }
        startTicker()
    }

    override fun pause() {
        ticker?.cancel()
        _state.update { it.copy(isPlaying = false) }
    }

    override fun skipToNext() = moveTo(_state.value.currentIndex + 1)

    override fun skipToPrevious() {
        // Common player behavior: restart the track if more than 3 s in, otherwise go back.
        if (_state.value.positionMs > 3_000) seekTo(0) else moveTo(_state.value.currentIndex - 1)
    }

    override fun seekTo(positionMs: Long) {
        _state.update { s -> s.copy(positionMs = positionMs.coerceIn(0, s.currentTrack?.durationMs ?: 0)) }
    }

    override fun playAt(index: Int) {
        moveTo(index)
        play()
    }

    override fun removeAt(index: Int) {
        _state.update { s ->
            if (index !in s.queue.indices) return@update s
            val queue = s.queue.toMutableList().apply { removeAt(index) }
            val current = when {
                queue.isEmpty() -> -1
                index < s.currentIndex -> s.currentIndex - 1
                index == s.currentIndex -> s.currentIndex.coerceAtMost(queue.lastIndex)
                else -> s.currentIndex
            }
            val sameTrack = index != s.currentIndex
            s.copy(
                queue = queue,
                currentIndex = current,
                positionMs = if (sameTrack) s.positionMs else 0,
                isPlaying = s.isPlaying && queue.isNotEmpty(),
            )
        }
        if (_state.value.queue.isEmpty()) ticker?.cancel()
    }

    override fun clearQueue() {
        ticker?.cancel()
        _state.update { it.copy(queue = emptyList(), currentIndex = -1, isPlaying = false, positionMs = 0) }
    }

    private fun moveTo(index: Int) {
        _state.update { s -> if (index in s.queue.indices) s.copy(currentIndex = index, positionMs = 0) else s }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                val s = _state.value
                val track = s.currentTrack ?: break
                if (s.positionMs + TICK_MS >= track.durationMs) {
                    if (s.currentIndex < s.queue.lastIndex) {
                        moveTo(s.currentIndex + 1)
                    } else {
                        _state.update { it.copy(isPlaying = false, positionMs = track.durationMs) }
                        break
                    }
                } else {
                    _state.update { it.copy(positionMs = it.positionMs + TICK_MS) }
                }
            }
        }
    }

    private companion object {
        const val TICK_MS = 500L
    }
}
