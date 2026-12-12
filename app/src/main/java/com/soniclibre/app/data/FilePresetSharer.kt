// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import android.util.Log
import androidx.core.content.FileProvider
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetFileName
import com.soniclibre.app.domain.repository.PresetSharer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Writes the presets to the app's cache and exposes that one folder through a [FileProvider]; the
 * app chosen in the share sheet gets read access to the shared file only.
 */
class FilePresetSharer(context: Context) : PresetSharer {

    private val appContext = context.applicationContext

    override suspend fun prepare(presets: List<Preset.Custom>): String? = withContext(Dispatchers.IO) {
        try {
            val directory = File(appContext.cacheDir, DIRECTORY).apply { mkdirs() }
            // Older files are removed later, not at once: the receiving app may still be reading one.
            val expired = System.currentTimeMillis() - KEEP_MILLIS
            directory.listFiles()?.filter { it.lastModified() < expired }?.forEach { it.delete() }

            val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
            val file = File(directory, PresetFileName.forShare(presets.map { it.name }, date))
            file.writeText(PresetJson.encode(presets, BuildConfig.VERSION_NAME, Instant.now().toString()))
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.share", file).toString()
        } catch (e: IOException) {
            Log.w(TAG, "Could not write the preset file to share", e)
            null
        } catch (e: IllegalArgumentException) {
            // FileProvider: the file is outside the configured folder.
            Log.w(TAG, "Could not share the preset file", e)
            null
        }
    }

    private companion object {
        const val TAG = "SonicLibre"

        /** Must match res/xml/share_paths.xml. */
        const val DIRECTORY = "shared"
        const val KEEP_MILLIS = 24 * 60 * 60 * 1000L
    }
}
