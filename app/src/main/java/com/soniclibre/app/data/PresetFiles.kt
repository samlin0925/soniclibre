// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Reads and writes preset files picked by the user through the Storage Access Framework, so no
 * storage permission is needed. Reading stops after [PresetJson.MAX_FILE_BYTES] + 1 bytes, so a
 * huge file cannot exhaust memory.
 */
class PresetFiles(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    sealed interface ReadResult {
        data class Text(val text: String) : ReadResult
        data object TooLarge : ReadResult
        data object Failed : ReadResult
    }

    suspend fun read(uri: Uri): ReadResult = withContext(Dispatchers.IO) {
        try {
            val stream = resolver.openInputStream(uri) ?: return@withContext ReadResult.Failed
            stream.use { input ->
                val limit = PresetJson.MAX_FILE_BYTES + 1
                val buffer = ByteArray(limit)
                var total = 0
                while (total < limit) {
                    val read = input.read(buffer, total, limit - total)
                    if (read < 0) break
                    total += read
                }
                if (total > PresetJson.MAX_FILE_BYTES) ReadResult.TooLarge else ReadResult.Text(buffer.decodeToString(0, total))
            }
        } catch (e: IOException) {
            Log.w(TAG, "Could not read the preset file", e)
            ReadResult.Failed
        } catch (e: SecurityException) {
            Log.w(TAG, "No access to the preset file", e)
            ReadResult.Failed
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
