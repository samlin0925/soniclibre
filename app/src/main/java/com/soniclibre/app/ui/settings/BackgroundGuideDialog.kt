// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.soniclibre.app.R

/**
 * Explains how to stop the system or vendor battery savers from closing SonicLibre, with buttons
 * that open the relevant settings screens. SonicLibre never changes these settings itself.
 */
@Composable
internal fun BackgroundGuideDialog(
    batteryOptimized: Boolean,
    hasVendorAutostart: Boolean,
    onOpenBattery: () -> Boolean,
    onOpenAutostart: () -> Boolean,
    onDismiss: () -> Unit,
) {
    var batteryUnavailable by rememberSaveable { mutableStateOf(false) }
    var autostartUnavailable by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.guide_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.guide_intro))

                GuideHeading(R.string.guide_battery_title)
                Text(stringResource(if (batteryOptimized) R.string.guide_battery_optimized else R.string.guide_battery_ok))
                if (batteryOptimized) {
                    OutlinedButton(onClick = { batteryUnavailable = !onOpenBattery() }) {
                        Text(stringResource(R.string.guide_battery_open))
                    }
                    if (batteryUnavailable) NotAvailable()
                }

                GuideHeading(R.string.guide_autostart_title)
                Text(stringResource(if (hasVendorAutostart) R.string.guide_autostart_vendor else R.string.guide_autostart_generic))
                OutlinedButton(onClick = { autostartUnavailable = !onOpenAutostart() }) {
                    Text(stringResource(if (hasVendorAutostart) R.string.guide_autostart_open else R.string.guide_app_info_open))
                }
                if (autostartUnavailable) NotAvailable()

                Text(stringResource(R.string.guide_recents))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.listening_close)) }
        },
    )
}

@Composable
private fun GuideHeading(@StringRes textRes: Int) {
    Text(
        stringResource(textRes),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun NotAvailable() {
    Text(
        stringResource(R.string.guide_not_available),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}
