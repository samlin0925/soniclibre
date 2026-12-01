// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import com.soniclibre.app.domain.model.SessionRegistry.Entry
import com.soniclibre.app.domain.model.SessionRegistry.OpenResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSessionsTest {

    @Test
    fun open_addsSessionsInOrder() {
        val registry = SessionRegistry()
        assertEquals(OpenResult.Opened(Entry(10, "a"), evicted = null), registry.open(10, "a"))
        registry.open(20, "b")
        assertEquals(listOf(Entry(10, "a"), Entry(20, "b")), registry.entries)
    }

    @Test
    fun open_rejectsGlobalMixAndNegativeIds() {
        val registry = SessionRegistry()
        assertEquals(OpenResult.Invalid, registry.open(0, "a"))
        assertEquals(OpenResult.Invalid, registry.open(-1, "a"))
        assertTrue(registry.entries.isEmpty())
    }

    @Test
    fun open_sameIdTwice_isAlreadyOpen() {
        val registry = SessionRegistry()
        registry.open(10, "a")
        assertEquals(OpenResult.AlreadyOpen, registry.open(10, "a"))
        assertEquals(1, registry.entries.size)
    }

    @Test
    fun open_atLimit_evictsOldest() {
        val registry = SessionRegistry(maxSessions = 2)
        registry.open(1, "a")
        registry.open(2, "b")
        val result = registry.open(3, "c")
        assertEquals(OpenResult.Opened(Entry(3, "c"), evicted = Entry(1, "a")), result)
        assertEquals(listOf(2, 3), registry.entries.map { it.sessionId })
    }

    @Test
    fun open_allowsNullPackage() {
        val registry = SessionRegistry()
        registry.open(5, null)
        assertEquals(listOf(Entry(5, null)), registry.entries)
    }

    @Test
    fun close_removesAndReturnsEntry_unknownIsNull() {
        val registry = SessionRegistry()
        registry.open(10, "a")
        assertEquals(Entry(10, "a"), registry.close(10))
        assertNull(registry.close(10))
        assertNull(registry.close(99))
        assertTrue(registry.entries.isEmpty())
    }

    @Test
    fun close_thenReopen_isOpenedAgain() {
        val registry = SessionRegistry()
        registry.open(10, "a")
        registry.close(10)
        assertTrue(registry.open(10, "a") is OpenResult.Opened)
    }

    @Test
    fun defaultLimit_isEight() {
        val registry = SessionRegistry()
        repeat(SessionRegistry.MAX_SESSIONS) { registry.open(it + 1, null) }
        val result = registry.open(100, null) as OpenResult.Opened
        assertEquals(1, result.evicted?.sessionId)
        assertEquals(SessionRegistry.MAX_SESSIONS, registry.entries.size)
    }

    @Test
    fun aggregateSessionStatus_prefersActiveThenNoControl() {
        assertNull(aggregateSessionStatus(emptyList()))
        assertEquals(
            EffectStatus.Active,
            aggregateSessionStatus(listOf(SessionStatus.Error, SessionStatus.NoControl, SessionStatus.Active)),
        )
        assertEquals(
            EffectStatus.NoControl,
            aggregateSessionStatus(listOf(SessionStatus.Error, SessionStatus.NoControl)),
        )
        assertEquals(EffectStatus.Error, aggregateSessionStatus(listOf(SessionStatus.Error)))
    }

    @Test
    fun aggregateSessionStatus_ignoresBypassedSessions() {
        assertNull(aggregateSessionStatus(listOf(SessionStatus.Bypassed, SessionStatus.Bypassed)))
        assertEquals(EffectStatus.Error, aggregateSessionStatus(listOf(SessionStatus.Bypassed, SessionStatus.Error)))
    }
}
