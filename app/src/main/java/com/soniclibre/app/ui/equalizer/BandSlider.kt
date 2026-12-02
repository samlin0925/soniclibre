// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// Same proportions as Material 3's slider (used for preamp and effect strength), turned upright.
private val TRACK_WIDTH = 16.dp
private val THUMB_WIDTH = 44.dp
private val THUMB_HEIGHT = 4.dp
private val THUMB_GAP = 6.dp
private val INNER_CORNER = 2.dp
private val MIN_ACTIVE = 12.dp

/** How far from the thumb's center a touch still grabs it (48 dp touch target). */
private val THUMB_GRAB_RADIUS = 24.dp

/**
 * Vertical slider (bottom = min, top = max) that only reacts when the drag starts on the thumb.
 * A touch anywhere else on the track is left to the parent, so swiping over the band sliders
 * scrolls the page instead of changing gains. Dragging moves the value by the finger's travel,
 * never jumping to where the finger landed. The active part of the track runs from 0 to the
 * value, so boosts and cuts read at a glance.
 */
@Composable
internal fun BandSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val currentValue by rememberUpdatedState(value.coerceIn(valueRange))
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val span = valueRange.endInclusive - valueRange.start

    val colors = MaterialTheme.colorScheme
    val activeColor = if (enabled) colors.primary else colors.onSurface.copy(alpha = 0.38f)
    val inactiveColor = if (enabled) colors.secondaryContainer else colors.onSurface.copy(alpha = 0.12f)

    Spacer(
        modifier = modifier
            .width(THUMB_GRAB_RADIUS * 2)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(currentValue, valueRange)
                if (enabled) {
                    setProgress { target ->
                        currentOnChange(target.coerceIn(valueRange))
                        currentOnFinished()
                        true
                    }
                } else {
                    disabled()
                }
            }
            .pointerInput(enabled, valueRange) {
                if (!enabled || span <= 0f) return@pointerInput
                val inset = THUMB_HEIGHT.toPx() / 2
                val grabRadius = THUMB_GRAB_RADIUS.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val usable = size.height - 2 * inset
                    if (usable <= 0f) return@awaitEachGesture
                    val thumbY = inset + usable * (1f - (currentValue - valueRange.start) / span)
                    // Not on the thumb: leave the touch to the parent (page scrolling).
                    if (abs(down.position.y - thumbY) > grabRadius) return@awaitEachGesture
                    val startValue = currentValue
                    var dragged = startValue
                    // Take the gesture only once it moves vertically past the touch slop. A
                    // sideways swipe that starts on a thumb is left to the parent, so a band row
                    // that scrolls horizontally still scrolls. The slop distance counts too, so
                    // the thumb stays under the finger instead of trailing it.
                    val started = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                        val moved = change.position.y - down.position.y
                        dragged = (startValue - moved / usable * span).coerceIn(valueRange)
                        currentOnChange(dragged)
                    } ?: return@awaitEachGesture
                    drag(started.id) { change ->
                        dragged = (dragged - change.positionChange().y / usable * span).coerceIn(valueRange)
                        currentOnChange(dragged)
                        change.consume()
                    }
                    currentOnFinished()
                }
            }
            .drawBehind {
                val inset = THUMB_HEIGHT.toPx() / 2
                val usable = size.height - 2 * inset
                if (usable <= 0f || span <= 0f) return@drawBehind
                fun yFor(v: Float) = inset + usable * (1f - (v.coerceIn(valueRange) - valueRange.start) / span)
                val trackWidth = min(TRACK_WIDTH.toPx(), size.width)
                val left = (size.width - trackWidth) / 2
                val right = left + trackWidth
                val top = inset
                val bottom = inset + usable
                val outer = CornerRadius(trackWidth / 2)
                val inner = CornerRadius(INNER_CORNER.toPx())
                val gap = THUMB_GAP.toPx() + THUMB_HEIGHT.toPx() / 2

                val valueY = yFor(currentValue)
                val zeroY = yFor(0f)

                // Track split by the thumb, like Material 3's slider: outer ends fully round,
                // ends next to the thumb only slightly round.
                fun segment(from: Float, to: Float, color: Color, roundTop: Boolean, roundBottom: Boolean) {
                    if (to - from <= 0f) return
                    val path = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = left, top = from, right = right, bottom = to,
                                topLeftCornerRadius = if (roundTop) outer else inner,
                                topRightCornerRadius = if (roundTop) outer else inner,
                                bottomLeftCornerRadius = if (roundBottom) outer else inner,
                                bottomRightCornerRadius = if (roundBottom) outer else inner,
                            ),
                        )
                    }
                    drawPath(path, color)
                }
                segment(top, valueY - gap, inactiveColor, roundTop = true, roundBottom = false)
                segment(valueY + gap, bottom, inactiveColor, roundTop = false, roundBottom = true)

                // Active part from 0 dB to the thumb, so boosts and cuts read at a glance. A sliver
                // next to the thumb reads as a second thumb, so short ones are left out.
                val minActive = MIN_ACTIVE.toPx()
                if (zeroY - (valueY + gap) >= minActive) {
                    segment(valueY + gap, zeroY, activeColor, roundTop = false, roundBottom = false)
                } else if ((valueY - gap) - zeroY >= minActive) {
                    segment(zeroY, valueY - gap, activeColor, roundTop = false, roundBottom = false)
                }
                // Narrow columns (10 bands on a phone): keep thumbs of neighboring bands apart.
                val thumbWidth = min(THUMB_WIDTH.toPx(), size.width - 8.dp.toPx()).coerceAtLeast(trackWidth)
                val thumbHeight = THUMB_HEIGHT.toPx()
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset((size.width - thumbWidth) / 2, valueY - thumbHeight / 2),
                    size = Size(thumbWidth, thumbHeight),
                    cornerRadius = CornerRadius(thumbHeight / 2),
                )
            },
    )
}
