package com.soniclibre.app.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.PlayerState
import com.soniclibre.app.domain.model.Track
import com.soniclibre.app.ui.common.BannerTone
import com.soniclibre.app.ui.common.StatusBanner
import com.soniclibre.app.ui.common.rememberControlledSliderState
import com.soniclibre.app.ui.format.AudioFormat

@Composable
fun PlayerScreen(
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val track = state.currentTrack

    if (track == null) {
        EmptyPlayer(canAddTracks = state.canAddTracks, modifier = modifier)
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.isTestSignal) {
            item { StatusBanner(stringResource(R.string.player_test_signal), BannerTone.Info) }
        }
        item {
            NowPlayingCard(
                state = state,
                track = track,
                onTogglePlay = viewModel::togglePlayPause,
                onPrevious = viewModel::skipToPrevious,
                onNext = viewModel::skipToNext,
                onSeek = viewModel::seekTo,
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    stringResource(R.string.player_queue),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                TextButton(onClick = viewModel::clearQueue) { Text(stringResource(R.string.player_clear_queue)) }
            }
        }
        itemsIndexed(state.queue, key = { _, item -> item.id }) { index, item ->
            QueueRow(
                track = item,
                isCurrent = index == state.currentIndex,
                onClick = { viewModel.playAt(index) },
                onRemove = { viewModel.removeAt(index) },
            )
        }
    }
}

@Composable
private fun EmptyPlayer(canAddTracks: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(R.drawable.ic_music_note),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
        )
        Text(stringResource(R.string.player_empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(if (canAddTracks) R.string.player_empty_body else R.string.player_picker_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = { /* File picking is implemented with the real player (phase 5). */ }, enabled = canAddTracks) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null)
            Text(stringResource(R.string.player_add_music), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun NowPlayingCard(
    state: PlayerState,
    track: Track,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artist ?: stringResource(R.string.player_unknown_artist),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            var dragPosition by remember { mutableFloatStateOf(Float.NaN) }
            val duration = track.durationMs.coerceAtLeast(1)
            val shownPosition = if (dragPosition.isNaN()) state.positionMs.toFloat() else dragPosition
            val positionText = AudioFormat.duration(shownPosition.toLong())
            val durationText = AudioFormat.duration(track.durationMs)
            val seekLabel = stringResource(R.string.cd_seek)
            val seekState = stringResource(R.string.player_position_of, positionText, durationText)
            Slider(
                state = rememberControlledSliderState(shownPosition, 0f..duration.toFloat()),
                onValueChange = { dragPosition = it },
                onValueChangeFinished = {
                    if (!dragPosition.isNaN()) onSeek(dragPosition.toLong())
                    dragPosition = Float.NaN
                },
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = seekLabel
                    stateDescription = seekState
                },
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(positionText, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(durationText, style = MaterialTheme.typography.labelMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) {
                    Icon(painterResource(R.drawable.ic_skip_previous), contentDescription = stringResource(R.string.cd_previous))
                }
                FilledIconButton(onClick = onTogglePlay, modifier = Modifier.size(64.dp)) {
                    PlayPauseIcon(isPlaying = state.isPlaying, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onNext) {
                    Icon(painterResource(R.drawable.ic_skip_next), contentDescription = stringResource(R.string.cd_next))
                }
            }
        }
    }
}

@Composable
fun PlayPauseIcon(isPlaying: Boolean, modifier: Modifier = Modifier) {
    Icon(
        painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
        contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
        modifier = modifier,
    )
}

@Composable
private fun QueueRow(track: Track, isCurrent: Boolean, onClick: () -> Unit, onRemove: () -> Unit) {
    ListItem(
        selected = isCurrent,
        onClick = onClick,
        supportingContent = {
            Text(
                listOfNotNull(track.artist, AudioFormat.duration(track.durationMs)).joinToString(" · "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            Box(modifier = Modifier.size(24.dp)) {
                if (isCurrent) {
                    Icon(
                        painterResource(R.drawable.ic_music_note),
                        contentDescription = stringResource(R.string.cd_now_playing),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        trailingContent = {
            IconButton(onClick = onRemove) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.cd_remove_from_queue, track.title))
            }
        },
    ) {
        Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
