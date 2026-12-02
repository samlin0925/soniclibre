// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.geometry.Size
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

private val TRACK_WIDTH = 8.dp
private val THUMB_WIDTH = 28.dp
private val THUMB_HEIGHT = 12.dp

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
    val zeroMarkColor = colors.outline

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
                    down.consume()
                    var dragged = currentValue
                    drag(down.id) { change ->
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
                val centerX = size.width / 2
                val trackWidth = TRACK_WIDTH.toPx()
                val radius = CornerRadius(trackWidth / 2)

                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(centerX - trackWidth / 2, inset),
                    size = Size(trackWidth, usable),
                    cornerRadius = radius,
                )
                val zeroY = yFor(0f)
                val valueY = yFor(currentValue)
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(centerX - trackWidth / 2, min(zeroY, valueY)),
                    size = Size(trackWidth, max(abs(zeroY - valueY), 0f)),
                    cornerRadius = radius,
                )
                val markHalf = trackWidth
                drawLine(
                    zeroMarkColor,
                    Offset(centerX - markHalf, zeroY),
                    Offset(centerX + markHalf, zeroY),
                    strokeWidth = 1.dp.toPx(),
                )

                val thumbWidth = THUMB_WIDTH.toPx()
                val thumbHeight = THUMB_HEIGHT.toPx()
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(centerX - thumbWidth / 2, valueY - thumbHeight / 2),
                    size = Size(thumbWidth, thumbHeight),
                    cornerRadius = CornerRadius(thumbHeight / 2),
                )
            },
    )
}
