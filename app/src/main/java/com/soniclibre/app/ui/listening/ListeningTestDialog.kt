// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.listening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.ListeningTest

/**
 * Asks the user to confirm by ear that the equalizer reaches all audio on this device.
 * Closing the dialog at any point stops the test and restores the user's settings.
 */
@Composable
fun ListeningTestDialog(
    onDismiss: () -> Unit,
    viewModel: ListeningTestViewModel = viewModel(factory = ListeningTestViewModel.Factory),
) {
    LaunchedEffect(Unit) { viewModel.open() }
    val step by viewModel.step.collectAsStateWithLifecycle()
    val close = {
        viewModel.cancel()
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.listening_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (val s = step) {
                    ListeningTestStep.Preparing -> {
                        Text(stringResource(R.string.listening_preparing))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    ListeningTestStep.Ready -> Text(stringResource(R.string.listening_intro))
                    is ListeningTestStep.Running -> {
                        Text(
                            stringResource(if (s.boosted) R.string.listening_now_boosted else R.string.listening_now_flat),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        LinearProgressIndicator(
                            progress = { (s.phase + 1f) / ListeningTest.PHASE_COUNT },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    ListeningTestStep.Asking -> Text(stringResource(R.string.listening_question))
                    is ListeningTestStep.Done ->
                        Text(stringResource(if (s.heard) R.string.listening_done_heard else R.string.listening_done_not_heard))
                    is ListeningTestStep.NotPossible -> Text(
                        stringResource(
                            when (s.reason) {
                                ListeningTestStep.Reason.Stopped -> R.string.listening_not_possible_stopped
                                ListeningTestStep.Reason.AppSessionsOnly -> R.string.listening_not_possible_mode
                                ListeningTestStep.Reason.GlobalRejected -> R.string.listening_not_possible_rejected
                            },
                        ),
                    )
                }
            }
        },
        confirmButton = {
            when (step) {
                ListeningTestStep.Ready -> TextButton(onClick = viewModel::start) {
                    Text(stringResource(R.string.listening_start))
                }
                ListeningTestStep.Asking -> TextButton(onClick = { viewModel.answer(heard = true) }) {
                    Text(stringResource(R.string.listening_answer_heard))
                }
                is ListeningTestStep.Done, is ListeningTestStep.NotPossible -> TextButton(onClick = close) {
                    Text(stringResource(R.string.listening_close))
                }
                ListeningTestStep.Preparing, is ListeningTestStep.Running -> Unit
            }
        },
        dismissButton = {
            when (step) {
                ListeningTestStep.Asking -> Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { viewModel.answer(heard = false) }) {
                        Text(stringResource(R.string.listening_answer_not_heard))
                    }
                    TextButton(onClick = viewModel::start) { Text(stringResource(R.string.listening_again)) }
                }
                ListeningTestStep.Preparing, ListeningTestStep.Ready, is ListeningTestStep.Running ->
                    TextButton(onClick = close) { Text(stringResource(R.string.action_cancel)) }
                is ListeningTestStep.Done, is ListeningTestStep.NotPossible -> Unit
            }
        },
    )
}
