// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretTapCounterTest {
    private fun SecretTapCounter.tapAt(vararg times: Long): List<Boolean> = times.map { tap(it) }

    @Test
    fun `seventh quick tap triggers`() {
        val results = SecretTapCounter().tapAt(0, 200, 400, 600, 800, 1000, 1200)
        assertEquals(listOf(false, false, false, false, false, false, true), results)
    }

    @Test
    fun `slow tap starts a new run`() {
        val counter = SecretTapCounter()
        counter.tapAt(0, 200, 400, 600, 800, 1000)
        assertFalse(counter.tap(2_500))
        val rest = counter.tapAt(2_700, 2_900, 3_100, 3_300, 3_500, 3_700)
        assertEquals(listOf(false, false, false, false, false, true), rest)
    }

    @Test
    fun `run starts over after triggering`() {
        val counter = SecretTapCounter(requiredTaps = 3)
        assertTrue(counter.tapAt(0, 100, 200).last())
        assertEquals(listOf(false, false, true), counter.tapAt(300, 400, 500))
    }

    @Test
    fun `gap exactly at the limit still counts`() {
        val counter = SecretTapCounter(requiredTaps = 2, maxGapMillis = 1_000)
        counter.tap(0)
        assertTrue(counter.tap(1_000))
    }
}
