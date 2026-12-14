// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.ToneControls
import com.soniclibre.app.ui.common.gainLabel
import com.soniclibre.app.ui.common.rememberControlledSliderState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Bass, treble and left / right balance. Applied on top of the EQ curve, so presets never change
 * them. Balance is hidden behind a note when the engine or output cannot do it.
 */
@Composable
internal fun ToneBalanceCard(
    effects: AudioEffectsState,
    controllable: Boolean,
    onBassChange: (Int) -> Unit,
    onTrebleChange: (Int) -> Unit,
    onBalanceChange: (Int) -> Unit,
    onReset: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(stringResource(R.string.tone_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.tone_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ValueSlider(
                title = stringResource(R.string.tone_bass),
                value = effects.bassMillibel,
                range = ToneControls.LEVEL_RANGE_MILLIBEL,
                snap = ToneControls::clampLevel,
                label = { gainLabel(it) },
                enabled = controllable,
                onValueChange = onBassChange,
            )
            ValueSlider(
                title = stringResource(R.string.tone_treble),
                value = effects.trebleMillibel,
                range = ToneControls.LEVEL_RANGE_MILLIBEL,
                snap = ToneControls::clampLevel,
                label = { gainLabel(it) },
                enabled = controllable,
                onValueChange = onTrebleChange,
            )
            if (effects.balanceSupported) {
                ValueSlider(
                    title = stringResource(R.string.balance),
                    value = effects.balance,
                    range = ToneControls.BALANCE_RANGE,
                    snap = ToneControls::clampBalance,
                    label = { balanceLabel(it, short = true) },
                    spokenLabel = { balanceLabel(it, short = false) },
                    enabled = controllable,
                    onValueChange = onBalanceChange,
                )
            } else {
                Column {
                    Text(stringResource(R.string.balance), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.balance_unsupported),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(
                onClick = onReset,
                enabled = controllable && !effects.isToneNeutral,
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.tone_reset)) }
        }
    }
}

/** "Center", "L 30" / "R 30", or spelled out for TalkBack. */
@Composable
private fun balanceLabel(balance: Int, short: Boolean): String = when {
    balance == 0 -> stringResource(R.string.balance_center)
    balance < 0 -> stringResource(if (short) R.string.balance_left_short else R.string.balance_left, abs(balance))
    else -> stringResource(if (short) R.string.balance_right_short else R.string.balance_right, balance)
}

/** Shown while dragging; written when the drag ends, like the preamp. */
@Composable
private fun ValueSlider(
    title: String,
    value: Int,
    range: IntRange,
    snap: (Int) -> Int,
    label: @Composable (Int) -> String,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
    spokenLabel: @Composable (Int) -> String = label,
) {
    var dragValue by remember { mutableFloatStateOf(Float.NaN) }
    val shown = if (dragValue.isNaN()) value else snap(dragValue.roundToInt())
    val shownLabel = label(shown)
    val spoken = spokenLabel(shown)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(shownLabel, style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            state = rememberControlledSliderState(shown.toFloat(), range.first.toFloat()..range.last.toFloat()),
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                if (!dragValue.isNaN()) onValueChange(snap(dragValue.roundToInt()))
                dragValue = Float.NaN
            },
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = title
                    stateDescription = spoken
                },
        )
    }
}
