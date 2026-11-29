package com.soniclibre.app.data

import com.soniclibre.app.domain.model.PlayerState
import com.soniclibre.app.domain.repository.PlayerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Release placeholder until the player screen is removed (phase 6): an empty queue that cannot add tracks. */
class IdlePlayerRepository : PlayerRepository {
    override val state: StateFlow<PlayerState> = MutableStateFlow(PlayerState.Idle).asStateFlow()

    override fun play() = Unit

    override fun pause() = Unit

    override fun skipToNext() = Unit

    override fun skipToPrevious() = Unit

    override fun seekTo(positionMs: Long) = Unit

    override fun playAt(index: Int) = Unit

    override fun removeAt(index: Int) = Unit

    override fun clearQueue() = Unit
}
