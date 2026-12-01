// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DismissTargetTest {

    @Test
    fun place_centresHorizontallyAboveBottomInset() {
        val target = DismissTarget.place(screenWidth = 1080, screenHeight = 2400, bottomInset = 120, size = 200, margin = 40)
        assertEquals(440, target.left)
        assertEquals(2400 - 120 - 40 - 200, target.top)
        assertEquals(540, target.centerX)
        assertEquals(2040 + 100, target.centerY)
    }

    @Test
    fun place_carHeadUnitLandscape() {
        val target = DismissTarget.place(screenWidth = 1024, screenHeight = 600, bottomInset = 0, size = 144, margin = 48)
        assertEquals(440, target.left)
        assertEquals(408, target.top)
    }

    @Test
    fun place_neverAboveTopOfScreen() {
        val target = DismissTarget.place(screenWidth = 300, screenHeight = 200, bottomInset = 100, size = 150, margin = 50)
        assertEquals(0, target.top)
    }

    @Test
    fun captures_insideAndOnRadius() {
        val target = DismissTarget(left = 0, top = 0, size = 200) // centre (100, 100)
        assertTrue(target.captures(100, 100, radius = 50))
        assertTrue(target.captures(130, 140, radius = 50)) // distance exactly 50
        assertTrue(target.captures(100, 150, radius = 50))
    }

    @Test
    fun captures_outsideRadius() {
        val target = DismissTarget(left = 0, top = 0, size = 200)
        assertFalse(target.captures(100, 151, radius = 50))
        assertFalse(target.captures(140, 140, radius = 50))
        assertFalse(target.captures(-1000, 5000, radius = 50))
    }

    @Test
    fun captures_largeCoordinatesDoNotOverflow() {
        val target = DismissTarget(left = 0, top = 0, size = 0)
        assertFalse(target.captures(Int.MAX_VALUE / 2, Int.MAX_VALUE / 2, radius = 100))
    }
}
