// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.overlay

/**
 * Placement and hit test of the drag-to-dismiss target, in the same window coordinates as the
 * floating button. Pure logic so it can be unit tested.
 *
 * [left]/[top] are the top-left of a [size] × [size] square; the target circle is drawn centred
 * in it.
 */
internal data class DismissTarget(val left: Int, val top: Int, val size: Int) {

    val centerX: Int get() = left + size / 2
    val centerY: Int get() = top + size / 2

    /** True when the point ([x], [y]) is within [radius] of the target centre. */
    fun captures(x: Int, y: Int, radius: Int): Boolean {
        val dx = (x - centerX).toLong()
        val dy = (y - centerY).toLong()
        return dx * dx + dy * dy <= radius.toLong() * radius
    }

    companion object {
        /**
         * Centred horizontally, [margin] above the bottom system inset (navigation bar / cutout),
         * and never above the top of the screen.
         */
        fun place(screenWidth: Int, screenHeight: Int, bottomInset: Int, size: Int, margin: Int) = DismissTarget(
            left = (screenWidth - size) / 2,
            top = (screenHeight - bottomInset - margin - size).coerceAtLeast(0),
            size = size,
        )
    }
}
