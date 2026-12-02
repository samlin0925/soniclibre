// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.soniclibre.app.domain.model.FloatingButtonPosition
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import com.soniclibre.app.domain.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/**
 * The DataStore repositories on a real device: values written by one instance are read back by a
 * new instance on the same file, as after an app restart. Each test uses its own file so the
 * app's own settings and presets are never touched.
 */
@RunWith(AndroidJUnit4::class)
class DataStoreRepositoriesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val fileName = "test-" + UUID.randomUUID()
    private val scopes = mutableListOf<CoroutineScope>()

    @After
    // Explicit Unit: the last expression is Unit?, which would compile to a non-void method that
    // JUnit rejects ("Method tearDown() should be void").
    fun tearDown(): Unit = runBlocking {
        scopes.forEach { it.coroutineContext.job.cancelAndJoin() }
        File(context.filesDir, "datastore").listFiles { f -> f.name.startsWith(fileName) }?.forEach { it.delete() }
    }

    private fun newScope() = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scopes += it }

    @Test
    fun settings_surviveRestart(): Unit = runBlocking {
        val writeScope = newScope()
        val storeScope = newScope()
        val first = DataStoreSettingsRepository(context, writeScope, fileName, storeScope)
        first.setThemeMode(ThemeMode.Dark)
        first.setDynamicColor(true)
        first.setFloatingPanelEnabled(true)
        first.setFloatingButtonPosition(FloatingButtonPosition(onRight = false, yFraction = 0.25f))

        // Settings writes are the only jobs in writeScope; then close the file like a dead process.
        withTimeout(TIMEOUT_MS) { writeScope.coroutineContext.job.children.toList().joinAll() }
        storeScope.coroutineContext.job.cancelAndJoin()

        val second = DataStoreSettingsRepository(context, newScope(), fileName, newScope())
        val restored = second.settings.value
        assertEquals(ThemeMode.Dark, restored.themeMode)
        assertTrue(restored.dynamicColor)
        assertTrue(restored.floatingPanelEnabled)
        assertEquals(FloatingButtonPosition(onRight = false, yFraction = 0.25f), restored.floatingButtonPosition)
    }

    @Test
    fun customPresets_surviveRestart(): Unit = runBlocking {
        val storeScope = newScope()
        val first = DataStorePresetRepository(context, newScope(), fileName = fileName, dataStoreScope = storeScope)
        val curve = PresetCurve(
            frequenciesHz = listOf(60, 230, 910, 3600, 14000),
            levelsMillibel = listOf(300, 0, -150, 200, 450),
            preampMillibel = -200,
        )
        val created = first.createCustom("Road trip", curve)
        first.rename(created.id, "Night drive")

        // The repository scope also holds the file collector, so wait for the file itself.
        val file = File(context.filesDir, "datastore/$fileName")
        withTimeout(TIMEOUT_MS) {
            while (!(file.exists() && file.readText().contains("Night drive"))) delay(POLL_MS)
        }
        storeScope.coroutineContext.job.cancelAndJoin()

        val second = DataStorePresetRepository(context, newScope(), fileName = fileName, dataStoreScope = newScope())
        val restored = withTimeout(TIMEOUT_MS) {
            second.presets.first { list -> list.any { it is Preset.Custom } }
        }.filterIsInstance<Preset.Custom>()
        assertEquals(listOf(Preset.Custom(created.id, "Night drive", curve)), restored)
    }

    @Test
    fun corruptPresetFile_fallsBackToBuiltIns(): Unit = runBlocking {
        val file = File(context.filesDir, "datastore/$fileName")
        file.parentFile?.mkdirs()
        file.writeText("{ not json")

        val repository = DataStorePresetRepository(context, newScope(), fileName = fileName, dataStoreScope = newScope())
        // Give the first read time to hit the corrupt file and replace it.
        withTimeout(TIMEOUT_MS) {
            while (file.readText().startsWith("{ not")) delay(POLL_MS)
        }
        val presets = repository.presets.value
        assertTrue(presets.isNotEmpty())
        assertTrue(presets.none { it is Preset.Custom })
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val POLL_MS = 20L
    }
}
