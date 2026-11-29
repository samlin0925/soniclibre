package com.soniclibre.app.domain.model

data class Track(
    val id: String,
    val title: String,
    val artist: String?,
    val durationMs: Long,
)

data class PlayerState(
    /** False until the real player (phase 5) can pick files. */
    val canAddTracks: Boolean,
    val queue: List<Track>,
    val currentIndex: Int,
    val isPlaying: Boolean,
    val positionMs: Long,
    /** Debug-only test-signal source (generated noise and tones), not the real music player. */
    val isTestSignal: Boolean,
) {
    val currentTrack: Track? get() = queue.getOrNull(currentIndex)

    companion object {
        val Idle = PlayerState(
            canAddTracks = false,
            queue = emptyList(),
            currentIndex = -1,
            isPlaying = false,
            positionMs = 0,
            isTestSignal = false,
        )
    }
}
