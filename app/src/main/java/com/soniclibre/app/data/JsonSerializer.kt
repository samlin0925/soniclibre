// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import java.io.InputStream
import java.io.OutputStream

/**
 * DataStore [Serializer] for a kotlinx.serialization model stored as UTF-8 JSON. A file that is
 * not valid JSON for the model throws [CorruptionException], which the DataStore's corruption
 * handler turns into [defaultValue] instead of crashing.
 */
internal class JsonSerializer<T>(
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
) : Serializer<T> {

    override suspend fun readFrom(input: InputStream): T {
        val text = input.readBytes().decodeToString()
        if (text.isBlank()) return defaultValue
        return try {
            StorageJson.decodeFromString(serializer, text)
        } catch (e: SerializationException) {
            throw CorruptionException("Unreadable ${serializer.descriptor.serialName}", e)
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("Invalid ${serializer.descriptor.serialName}", e)
        }
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(StorageJson.encodeToString(serializer, t).encodeToByteArray())
    }
}
