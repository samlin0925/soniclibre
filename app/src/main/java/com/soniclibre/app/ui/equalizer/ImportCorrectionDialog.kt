// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.CorrectionComparison
import com.soniclibre.app.ui.common.gainLabel

/**
 * Asks before applying an AutoEq file opened or shared from another app. Shown over any screen;
 * uses the activity's [CorrectionViewModel], which [com.soniclibre.app.MainActivity] fills in.
 */
@Composable
fun ImportCorrectionDialog(
    viewModel: CorrectionViewModel = viewModel(factory = CorrectionViewModel.Factory),
) {
    val incoming by viewModel.incoming.collectAsStateWithLifecycle()
    when (val current = incoming) {
        null -> Unit
        is IncomingCorrection.Ready if current.comparison == CorrectionComparison.Same -> AlertDialog(
            onDismissRequest = viewModel::dismissIncoming,
            title = { Text(stringResource(R.string.correction_incoming_same_title)) },
            text = { Text(stringResource(R.string.correction_no_update, current.correction.name)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissIncoming) { Text(stringResource(R.string.correction_incoming_close)) }
            },
        )
        is IncomingCorrection.Ready -> AlertDialog(
            onDismissRequest = viewModel::dismissIncoming,
            title = { Text(stringResource(R.string.correction_incoming_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(current.correction.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        pluralStringResource(
                            R.plurals.correction_details,
                            current.correction.filters.size,
                            current.correction.filters.size,
                            gainLabel(current.correction.preampMillibel),
                        ),
                    )
                    when (val comparison = current.comparison) {
                        is CorrectionComparison.Updated -> Text(
                            stringResource(R.string.correction_incoming_update, current.correction.name) + " " + changeText(comparison),
                        )
                        is CorrectionComparison.OtherHeadphones ->
                            Text(stringResource(R.string.correction_incoming_replaces, comparison.currentName))
                        CorrectionComparison.New, CorrectionComparison.Same -> Unit
                    }
                    if (current.turnsFeatureOn) Text(stringResource(R.string.correction_incoming_turns_on))
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmIncoming) { Text(stringResource(R.string.correction_incoming_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissIncoming) { Text(stringResource(R.string.action_cancel)) }
            },
        )
        is IncomingCorrection.Failed -> AlertDialog(
            onDismissRequest = viewModel::dismissIncoming,
            title = { Text(stringResource(R.string.correction_incoming_failed_title)) },
            text = { Text(correctionMessage(current.message)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissIncoming) { Text(stringResource(R.string.correction_incoming_close)) }
            },
        )
    }
}
