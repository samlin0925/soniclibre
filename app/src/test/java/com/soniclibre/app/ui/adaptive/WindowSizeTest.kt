// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowSizeTest {

    @Test
    fun breakpoints() {
        assertEquals(SizeClass.Compact, WindowSize(599.9f, 800f).width)
        assertEquals(SizeClass.Medium, WindowSize(600f, 800f).width)
        assertEquals(SizeClass.Medium, WindowSize(839f, 800f).width)
        assertEquals(SizeClass.Expanded, WindowSize(840f, 800f).width)
        assertEquals(SizeClass.Compact, WindowSize(400f, 479f).height)
        assertEquals(SizeClass.Medium, WindowSize(400f, 480f).height)
        assertEquals(SizeClass.Expanded, WindowSize(400f, 900f).height)
    }

    @Test
    fun portraitPhone_bottomBarSingleColumn() {
        val phone = WindowSize(411f, 891f)
        assertFalse(phone.useNavigationRail)
        assertFalse(phone.useTwoPanes)
        assertFalse(phone.isShort)
    }

    @Test
    fun landscapePhone_railTwoPanesShort() {
        val phone = WindowSize(891f, 411f)
        assertTrue(phone.useNavigationRail)
        assertTrue(phone.useTwoPanes)
        assertTrue(phone.isShort)
    }

    @Test
    fun smallLandscapePhone_mediumWidthStillTwoPanes() {
        val phone = WindowSize(731f, 360f)
        assertTrue(phone.useNavigationRail)
        assertTrue(phone.useTwoPanes)
    }

    @Test
    fun tablets() {
        val portrait = WindowSize(800f, 1280f)
        assertTrue(portrait.useNavigationRail)
        assertFalse(portrait.useTwoPanes) // medium width, tall: single column with rail
        val landscape = WindowSize(1280f, 800f)
        assertTrue(landscape.useNavigationRail)
        assertTrue(landscape.useTwoPanes)
        assertFalse(landscape.isShort)
    }

    @Test
    fun headUnits() {
        // 1024x600 px at mdpi (160 dpi) is 1024x600 dp; at hdpi it is about 683x400 dp.
        val mdpi = WindowSize(1024f, 600f)
        assertTrue(mdpi.useNavigationRail)
        assertTrue(mdpi.useTwoPanes)
        val hdpi = WindowSize(683f, 400f)
        assertTrue(hdpi.useNavigationRail)
        assertTrue(hdpi.useTwoPanes)
        assertTrue(hdpi.isShort)
        // 1920x720 px at mdpi: very wide and short.
        val wide = WindowSize(1920f, 720f)
        assertTrue(wide.useTwoPanes)
    }

    @Test
    fun headUnits_belowShortHeight_fitSlidersToScreen() {
        // 1920x720 px at 240 dpi is 1280x480 dp; the window is a little shorter than the screen.
        val hdpiWide = WindowSize(1232f, 456f)
        assertTrue(hdpiWide.isShort)
        // 1024x600 px at mdpi minus the status bar: medium height class, still short for the EQ.
        val mdpi = WindowSize(944f, 576f)
        assertEquals(SizeClass.Medium, mdpi.height)
        assertTrue(mdpi.isShort)
        assertFalse(WindowSize(1280f, SHORT_HEIGHT_DP).isShort)
    }

    @Test
    fun splitScreenHalf_isCompact() {
        val half = WindowSize(411f, 440f)
        assertTrue(half.useNavigationRail) // short
        assertFalse(half.useTwoPanes)
        assertTrue(half.isShort)
    }

    @Test
    fun sliderHeight_fitsBetweenLimits() {
        assertEquals(200f, bandSliderHeightDp(availableHeightDp = 800f, reservedDp = 100f))
        assertEquals(150f, bandSliderHeightDp(availableHeightDp = 300f, reservedDp = 150f))
        assertEquals(MIN_SLIDER_DP, bandSliderHeightDp(availableHeightDp = 150f, reservedDp = 150f))
    }

    @Test
    fun bandScroll_onlyWhenTooNarrow() {
        assertFalse(bandsNeedScroll(bandCount = 5, availableWidthDp = 200f))
        // Portrait phone: about 296 dp inside the card.
        assertFalse(bandsNeedScroll(bandCount = 10, availableWidthDp = 296f))
        assertTrue(bandsNeedScroll(bandCount = 10, availableWidthDp = 250f))
    }

    @Test
    fun bandScroll_widerColumnsForLargeFonts() {
        // Large fonts need wider columns, so the same width that fit at 100% now scrolls.
        assertTrue(bandsNeedScroll(bandCount = 10, availableWidthDp = 296f, minBandWidthDp = 48f))
        assertFalse(bandsNeedScroll(bandCount = 5, availableWidthDp = 296f, minBandWidthDp = 48f))
    }
}
