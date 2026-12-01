// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.common

import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * A [SliderState] whose value follows [value] from the caller (single source of truth in the
 * ViewModel / local drag state), matching how Material 3's value-based Slider overload works.
 */
@Composable
fun rememberControlledSliderState(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
): SliderState {
    val state = remember(valueRange) { SliderState(value = value.coerceIn(valueRange), trackRange = valueRange) }
    state.value = value.coerceIn(valueRange)
    return state
}
