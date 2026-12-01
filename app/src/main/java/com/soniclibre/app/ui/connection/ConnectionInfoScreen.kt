// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.connection

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.ConnectedSession
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EffectTarget
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.ui.common.containerViewModelFactory
import com.soniclibre.app.ui.common.labelRes
import com.soniclibre.app.ui.common.sessionStatusColor
import com.soniclibre.app.ui.common.settingsSummaryRes
import com.soniclibre.app.ui.listening.ListeningTestDialog
import kotlinx.coroutines.flow.StateFlow

class ConnectionInfoViewModel(effects: AudioEffectsRepository) : ViewModel() {
    val effectsState: StateFlow<AudioEffectsState> = effects.state

    companion object {
        val Factory = containerViewModelFactory { ConnectionInfoViewModel(it.audioEffectsRepository) }
    }
}

/**
 * Where the equalizer applies right now, the apps that announced their audio, and why some apps
 * may not be covered. Opened from Settings.
 */
@Composable
fun ConnectionInfoScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConnectionInfoViewModel = viewModel(factory = ConnectionInfoViewModel.Factory),
) {
    val effects by viewModel.effectsState.collectAsStateWithLifecycle()
    var showListeningTest by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
            }
            Text(
                stringResource(R.string.connection_info_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
        }

        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CurrentStatusCard(effects, onCheck = { showListeningTest = true })
            ConnectedAppsCard(effects)
            InfoCard(R.string.connection_info_how_title, R.string.connection_info_how_body)
            InfoCard(R.string.connection_info_fallback_title, R.string.connection_info_fallback_body)
            InfoCard(R.string.connection_info_limits_title, R.string.connection_info_limits_body)
        }
    }

    if (showListeningTest) {
        ListeningTestDialog(onDismiss = { showListeningTest = false })
    }
}

@Composable
private fun CurrentStatusCard(effects: AudioEffectsState, onCheck: () -> Unit) {
    SectionCard(R.string.connection_info_status_title) {
        val current = when {
            effects.status == EffectStatus.Stopped -> R.string.connection_info_status_stopped
            effects.effectTarget == EffectTarget.GlobalMix -> R.string.connection_info_status_global
            else -> R.string.connection_info_status_apps
        }
        Text(stringResource(current))
        effects.globalSupport?.let { Text(stringResource(it.settingsSummaryRes)) }
        if (effects.connectionMode == ConnectionMode.Auto && effects.status != EffectStatus.Stopped) {
            OutlinedButton(onClick = onCheck) { Text(stringResource(R.string.settings_listening_test)) }
        }
    }
}

@Composable
private fun ConnectedAppsCard(effects: AudioEffectsState) {
    SectionCard(R.string.connection_info_apps_title) {
        if (effects.sessions.isEmpty()) {
            Text(
                stringResource(
                    if (effects.effectTarget == EffectTarget.GlobalMix) {
                        R.string.connection_info_apps_empty_global
                    } else {
                        R.string.connection_info_apps_empty
                    },
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (effects.effectTarget == EffectTarget.GlobalMix) {
                Text(
                    stringResource(R.string.connection_info_apps_global_note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            effects.sessions.forEach { AppRow(it) }
        }
    }
}

@Composable
private fun AppRow(session: ConnectedSession) {
    val name = session.appLabel ?: session.packageName ?: stringResource(R.string.session_unknown_app)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // The package name helps tell apart apps with similar names; hidden when it is the name.
            if (session.appLabel != null && session.packageName != null) {
                Text(
                    session.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            stringResource(session.status.labelRes),
            style = MaterialTheme.typography.labelLarge,
            color = sessionStatusColor(session.status),
        )
    }
}

@Composable
private fun InfoCard(@StringRes titleRes: Int, @StringRes bodyRes: Int) {
    SectionCard(titleRes) { Text(stringResource(bodyRes)) }
}

@Composable
private fun SectionCard(@StringRes titleRes: Int, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}
