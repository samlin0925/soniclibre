// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Reads and writes files picked by the user through the Storage Access Framework (preset backups,
 * AutoEq correction files), so no storage permission is needed. Reading stops after `maxBytes` + 1
 * bytes, so a huge file cannot exhaust memory.
 */
class PresetFiles(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    sealed interface ReadResult {
        data class Text(val text: String) : ReadResult
        data object TooLarge : ReadResult
        data object Failed : ReadResult
    }

    suspend fun read(uri: Uri, maxBytes: Int = PresetJson.MAX_FILE_BYTES): ReadResult = withContext(Dispatchers.IO) {
        try {
            val stream = resolver.openInputStream(uri) ?: return@withContext ReadResult.Failed
            stream.use { input ->
                val limit = maxBytes + 1
                val buffer = ByteArray(limit)
                var total = 0
                while (total < limit) {
                    val read = input.read(buffer, total, limit - total)
                    if (read < 0) break
                    total += read
                }
                if (total > maxBytes) ReadResult.TooLarge else ReadResult.Text(buffer.decodeToString(0, total))
            }
        } catch (e: IOException) {
            Log.w(TAG, "Could not read the preset file", e)
            ReadResult.Failed
        } catch (e: SecurityException) {
            Log.w(TAG, "No access to the preset file", e)
            ReadResult.Failed
        }
    }

    /** The file name the provider shows for [uri]; null when it gives none. */
    suspend fun displayName(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: RuntimeException) {
            // Providers may throw anything here (SecurityException, IllegalArgumentException, ...).
            Log.w(TAG, "Could not read the file name", e)
            null
        }
    }

    /**
     * The file's last-modified time in epoch milliseconds, when the provider reports it. Only
     * document providers have this column; others (e.g. download notifications) give null.
     */
    suspend fun lastModified(uri: Uri): Long? = withContext(Dispatchers.IO) {
        try {
            resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0).takeIf { it > 0 } else null
            }
        } catch (e: RuntimeException) {
            // Providers without the column throw IllegalArgumentException; others may throw anything.
            Log.w(TAG, "Could not read the file date", e)
            null
        }
    }

    /** Returns false when the file could not be written. */
    suspend fun write(uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            // "wt" truncates, so overwriting a longer file leaves no old bytes behind.
            val stream = resolver.openOutputStream(uri, "wt") ?: return@withContext false
            stream.use { it.write(text.encodeToByteArray()) }
            true
        } catch (e: IOException) {
            Log.w(TAG, "Could not write the preset file", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "No access to the preset file", e)
            false
        }
    }

    private companion object {
        const val TAG = "SonicLibre"
    }
}
