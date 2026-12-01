// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.soniclibre.app.R

/** Size of the target window; the circle inside grows when the button is captured. */
internal val DismissTargetBoxSize = 112.dp
private val DismissCircleSize = 64.dp
private const val CapturedScale = 1.3f

/**
 * The "drop here to remove" target shown at the bottom centre while the floating button is
 * dragged. A separate overlay window that is not touchable and not focusable, so it never takes
 * input from the app underneath; it only shows where to drop.
 */
internal class DismissTargetWindow(
    private val context: Context,
    private val windowManager: WindowManager,
    private val owner: OverlayOwner,
) {
    private val captured = mutableStateOf(false)
    private var root: FrameLayout? = null

    fun show(target: DismissTarget) {
        if (root != null) return
        captured.value = false
        val compose = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent { OverlayTheme { DismissTargetContent(captured.value) } }
        }
        val newRoot = FrameLayout(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            addView(compose)
        }
        val params = WindowManager.LayoutParams(
            target.size,
            target.size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = target.left
            y = target.top
            title = "SonicLibre dismiss target"
        }
        // Showing the target is cosmetic; dragging still works if the window cannot be added.
        if (runCatching { windowManager.addView(newRoot, params) }.isSuccess) root = newRoot
    }

    fun setCaptured(value: Boolean) {
        captured.value = value
    }

    fun hide() {
        val current = root ?: return
        runCatching { windowManager.removeViewImmediate(current) }
        root = null
    }
}

@Composable
private fun DismissTargetContent(captured: Boolean) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f) }
    val scale by animateFloatAsState(if (captured) CapturedScale else 1f, label = "dismissScale")
    val color by animateColorAsState(
        if (captured) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.inverseSurface,
        label = "dismissColor",
    )
    val contentColor by animateColorAsState(
        if (captured) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.inverseOnSurface,
        label = "dismissContentColor",
    )
    Box(Modifier.fillMaxSize().alpha(appear.value), contentAlignment = Alignment.Center) {
        Surface(
            shape = CircleShape,
            color = color.copy(alpha = 0.92f),
            contentColor = contentColor,
            shadowElevation = 6.dp,
            modifier = Modifier.size(DismissCircleSize).scale(scale),
        ) {
            // Not touchable, so nothing to announce; the drop result is announced by a toast.
            Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.padding(18.dp))
        }
    }
}
