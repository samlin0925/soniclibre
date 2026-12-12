// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

/** Opens the share sheet once for each new [uri], then calls [onHandled] with the result. */
@Composable
fun SharePresetFile(uri: String?, onHandled: (opened: Boolean) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(uri) {
        if (uri != null) onHandled(context.openShareSheet(uri.toUri()))
    }
}

private fun Context.openShareSheet(uri: Uri): Boolean {
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/json")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The chooser passes the grant on only for URIs listed in the clip data.
    send.clipData = ClipData.newRawUri(null, uri)
    return try {
        startActivity(Intent.createChooser(send, null))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
