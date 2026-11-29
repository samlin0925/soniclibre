package com.soniclibre.app.ui.player

import androidx.lifecycle.ViewModel
import com.soniclibre.app.domain.model.PlayerState
import com.soniclibre.app.domain.repository.PlayerRepository
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.flow.StateFlow

class PlayerViewModel(private val player: PlayerRepository) : ViewModel() {
    val uiState: StateFlow<PlayerState> = player.state

    fun togglePlayPause() = if (player.state.value.isPlaying) player.pause() else player.play()

    fun skipToNext() = player.skipToNext()

    fun skipToPrevious() = player.skipToPrevious()

    fun seekTo(positionMs: Long) = player.seekTo(positionMs)

    fun playAt(index: Int) = player.playAt(index)

    fun removeAt(index: Int) = player.removeAt(index)

    fun clearQueue() = player.clearQueue()

    companion object {
        val Factory = containerViewModelFactory { PlayerViewModel(it.playerRepository) }
    }
}
