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

    /** Short window: hide the curve and size the band sliders to fit without scrolling. */
    val isShort: Boolean get() = height == SizeClass.Compact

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

/** Whether [bandCount] bands need horizontal scrolling in [availableWidthDp]. */
fun bandsNeedScroll(bandCount: Int, availableWidthDp: Float): Boolean =
    bandCount * MIN_BAND_WIDTH_DP > availableWidthDp

val LocalWindowSize = staticCompositionLocalOf { WindowSize.Default }
