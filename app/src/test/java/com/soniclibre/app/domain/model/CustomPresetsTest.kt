// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CustomPresetsTest {

    private val curve = PresetCurve(listOf(60), listOf(0))
    private val a = Preset.Custom("a", "A", curve)
    private val b = Preset.Custom("b", "B", curve)
    private val c = Preset.Custom("c", "C", curve)

    @Test
    fun add_appends() {
        assertEquals(listOf(a, b), CustomPresets.add(listOf(a), b))
    }

    @Test
    fun rename_and_updateCurve_changeOnlyTarget() {
        val renamed = CustomPresets.rename(listOf(a, b), "b", "Bee")
        assertEquals(listOf("A", "Bee"), renamed.map { it.name })
        val newCurve = PresetCurve(listOf(100, 200), listOf(300, 400), -100)
        val updated = CustomPresets.updateCurve(listOf(a, b), "a", newCurve)
        assertEquals(newCurve, updated[0].curve)
        assertEquals(curve, updated[1].curve)
    }

    @Test
    fun delete_thenRestore_returnsToPosition() {
        val list = listOf(a, b, c)
        val deleted = CustomPresets.delete(list, "b")
        assertEquals(listOf(a, c), deleted)
        assertEquals(list, CustomPresets.restore(deleted, b, 1))
    }

    @Test
    fun restore_clampsIndexAndIgnoresDuplicates() {
        assertEquals(listOf(a, b), CustomPresets.restore(listOf(a), b, 99))
        val list = listOf(a, b)
        assertSame(list, CustomPresets.restore(list, b, 0))
    }
}
