// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.adaptive

import androidx.compose.runtime.staticCompositionLocalOf

/** Window size buckets with the Material 3 breakpoints (in dp). */
enum class SizeClass { Compact, Medium, Expanded }

/**
 * The current window size, from the window itself (not the device type), so split screen and
 * resizable windows get the right layout. Pure logic so it can be unit tested.
 */
data class WindowSize(val widthDp: Float, val heightDp: Float) {

    /** Compact < 600 dp ≤ Medium < 840 dp ≤ Expanded. */
    val width: SizeClass = when {
        widthDp < 600f -> SizeClass.Compact
        widthDp < 840f -> SizeClass.Medium
        else -> SizeClass.Expanded
    }

    /** Compact < 480 dp ≤ Medium < 900 dp ≤ Expanded. */
    val height: SizeClass = when {
        heightDp < 480f -> SizeClass.Compact
        heightDp < 900f -> SizeClass.Medium
        else -> SizeClass.Expanded
    }

    /** Side navigation rail on wide windows and on short ones (landscape phones, head units). */
    val useNavigationRail: Boolean get() = width != SizeClass.Compact || height == SizeClass.Compact

    /** Equalizer: bands on one side, the other controls on the other side. */
    val useTwoPanes: Boolean get() = width == SizeClass.Expanded || (width == SizeClass.Medium && height == SizeClass.Compact)

    /**
     * Short window: hide the curve and size the band sliders to fit without scrolling. Taller
     * than the compact height class, so head units around 480–600 dp tall (for example
     * 1920×720 px at 240 dpi) also keep the sliders on the first screen.
     */
    val isShort: Boolean get() = heightDp < SHORT_HEIGHT_DP

    companion object {
        /** A typical portrait phone, used for previews and before the first measurement. */
        val Default = WindowSize(widthDp = 400f, heightDp = 800f)
    }
}

/**
 * Height for the vertical band sliders: as tall as fits in [availableHeightDp] after
 * [reservedDp] for labels and other rows, between [MIN_SLIDER_DP] and [MAX_SLIDER_DP].
 */
fun bandSliderHeightDp(availableHeightDp: Float, reservedDp: Float): Float =
    (availableHeightDp - reservedDp).coerceIn(MIN_SLIDER_DP, MAX_SLIDER_DP)

/** Below this height the curve and full-height sliders no longer fit on the first screen. */
const val SHORT_HEIGHT_DP = 600f

/** Below this a slider is hard to operate precisely. */
const val MIN_SLIDER_DP = 96f

/** The regular slider height on roomy windows. */
const val MAX_SLIDER_DP = 200f

/**
 * Minimum width per band before the band row scrolls horizontally instead of squeezing. Ten
 * bands still fit a portrait phone (about 30 dp each); narrower windows such as split screen
 * scroll so labels stay readable.
 */
const val MIN_BAND_WIDTH_DP = 28f

/**
 * Whether [bandCount] bands need horizontal scrolling in [availableWidthDp]. [minBandWidthDp] is
 * raised above [MIN_BAND_WIDTH_DP] when large fonts need wider columns for their labels.
 */
fun bandsNeedScroll(bandCount: Int, availableWidthDp: Float, minBandWidthDp: Float = MIN_BAND_WIDTH_DP): Boolean =
    bandCount * minBandWidthDp > availableWidthDp

val LocalWindowSize = staticCompositionLocalOf { WindowSize.Default }
