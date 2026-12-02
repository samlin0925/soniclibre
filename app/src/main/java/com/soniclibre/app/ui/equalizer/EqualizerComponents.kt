// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import com.soniclibre.app.ui.adaptive.MIN_BAND_WIDTH_DP
import com.soniclibre.app.ui.adaptive.bandsNeedScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.stringResource
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.EqualizerBand
import com.soniclibre.app.ui.common.frequencyLabel
import com.soniclibre.app.ui.common.gainLabel
import kotlin.math.roundToInt

/** Draws the current EQ curve. Points are centered in equal-width columns to line up with [BandSliders]. */
@Composable
fun EqualizerCurve(
    levels: List<Int>,
    minLevel: Int,
    maxLevel: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val lineColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val fillColor = lineColor.copy(alpha = 0.15f)
    val axisColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier.fillMaxWidth().height(112.dp)) {
        if (levels.isEmpty() || maxLevel <= minLevel) return@Canvas
        val range = (maxLevel - minLevel).toFloat()
        fun yFor(level: Int) = size.height * (1f - (level - minLevel) / range)
        val columnWidth = size.width / levels.size
        val points = levels.mapIndexed { i, level -> Offset(columnWidth * (i + 0.5f), yFor(level)) }

        val zeroY = yFor(0.coerceIn(minLevel, maxLevel))
        drawLine(axisColor, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1.dp.toPx())

        val curve = Path().apply {
            moveTo(0f, points.first().y)
            lineTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val cur = points[i]
                val midX = (prev.x + cur.x) / 2f
                cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            }
            lineTo(size.width, points.last().y)
        }
        val fill = Path().apply {
            addPath(curve)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(fill, fillColor)
        drawPath(curve, lineColor, style = Stroke(width = 3.dp.toPx()))
    }
}

/**
 * One vertical slider per device band, with gain above and center frequency below. Bands share
 * the width; when they would be narrower than [MIN_BAND_WIDTH_DP] (split screen, many bands) the
 * row scrolls horizontally instead.
 */
@Composable
fun BandSliders(
    bands: List<EqualizerBand>,
    levels: List<Int>,
    minLevel: Int,
    maxLevel: Int,
    enabled: Boolean,
    onLevelChange: (bandIndex: Int, level: Int) -> Unit,
    onLevelChangeFinished: (bandIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    sliderHeight: Dp = 200.dp,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val gainStyle = MaterialTheme.typography.labelSmall
        val frequencyStyle = MaterialTheme.typography.labelMedium
        // Convert one line first: font scaling is non-linear (Android 14+), so 2 x 16 sp converts
        // to less than twice 16 sp and would clip the second line.
        val gainLabelHeight = with(density) { gainStyle.lineHeight.toDp() } * 2

        // Labels may wrap between words but must not break inside one ("12 / 5 Hz"), so a column
        // is at least as wide as the widest word at the current font size. With large fonts this
        // makes the row scroll instead of squeezing.
        val frequencyWords = bands.map { frequencyLabel(it.centerFrequencyHz) }.flatMap(::labelWords)
        val gainWords = listOf(gainLabel(minLevel), gainLabel(maxLevel)).flatMap(::labelWords)
        val measurer = rememberTextMeasurer()
        val widestWordPx = remember(frequencyWords, gainWords, frequencyStyle, gainStyle, density) {
            val frequencyMax = frequencyWords.maxOfOrNull { measurer.measure(it, frequencyStyle).size.width } ?: 0
            val gainMax = gainWords.maxOfOrNull { measurer.measure(it, gainStyle).size.width } ?: 0
            maxOf(frequencyMax, gainMax + with(density) { GAIN_PADDING.roundToPx() } * 2)
        }
        val minBandWidthDp = maxOf(MIN_BAND_WIDTH_DP, with(density) { widestWordPx.toDp().value })

        val scroll = bandsNeedScroll(bands.size, maxWidth.value, minBandWidthDp)
        val rowModifier = if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth()
        Row(modifier = rowModifier) {
            bands.forEachIndexed { index, band ->
                val level = levels.getOrElse(index) { band.levelMillibel }
                val frequency = frequencyLabel(band.centerFrequencyHz)
                val gain = gainLabel(level)
                Column(
                    modifier = if (scroll) Modifier.width(minBandWidthDp.dp) else Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Fixed two-line height: a label that wraps (for example "+1.0 dB" in a narrow
                    // column) must not push its slider down, or bands no longer line up and the
                    // slider moves under the finger while it is dragged.
                    Box(
                        modifier = Modifier.height(gainLabelHeight).padding(horizontal = GAIN_PADDING),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Text(
                            gain,
                            style = gainStyle,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                    Box(modifier = Modifier.height(sliderHeight), contentAlignment = Alignment.Center) {
                        BandSlider(
                            value = level.toFloat(),
                            onValueChange = { onLevelChange(index, snapLevel(it)) },
                            onValueChangeFinished = { onLevelChangeFinished(index) },
                            valueRange = minLevel.toFloat()..maxLevel.toFloat(),
                            enabled = enabled,
                            // Merge so TalkBack announces band and gain on the slider itself.
                            modifier = Modifier.fillMaxHeight().semantics(mergeDescendants = true) {
                                contentDescription = frequency
                                stateDescription = gain
                            },
                        )
                    }
                    Text(
                        frequency,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

// Keeps neighboring gain labels ("0.0 dB0.0 dB") apart; small enough that ten bands still fit a
// portrait phone at the default font size.
private val GAIN_PADDING = 1.dp

/** The parts a label can wrap between. A no-break space keeps its parts together, as one word. */
private fun labelWords(label: String): List<String> =
    label.split(' ').filter { it.isNotEmpty() }

/** "1 kHz: +2.0 dB → +5.5 dB", offered with an undo action after a band drag. */
@Composable
internal fun bandEditMessage(edit: BandEdit): String = stringResource(
    R.string.eq_band_changed,
    frequencyLabel(edit.frequencyHz),
    gainLabel(edit.fromLevel),
    gainLabel(edit.toLevel),
)

/** Snaps to 0.1 dB (10 mB), which is finer than any device step and keeps labels tidy. */
private fun snapLevel(value: Float): Int = (value / 10f).roundToInt() * 10
