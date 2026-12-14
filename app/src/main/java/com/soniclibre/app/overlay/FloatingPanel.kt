// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.overlay

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.soniclibre.app.domain.model.FloatingButtonPosition
import kotlin.math.roundToInt

/**
 * The floating panel shown over other apps, owned by the foreground service.
 *
 * One overlay window switches between two forms:
 * - Collapsed: a small draggable button that snaps to the nearest side edge. Not focusable, so it
 *   never takes keyboard input from the app underneath; touches elsewhere go to that app.
 * - Expanded: the quick panel (with an optional advanced section). Focusable so the back key can
 *   collapse it; touches outside the panel collapse it and still reach the app underneath.
 *
 * The button position is kept while the service runs and pulled back on screen when the screen
 * size changes.
 *
 * Drag to dismiss: while the button is dragged, a target appears at the bottom centre. Inside its
 * capture radius the button snaps onto it (with a haptic tick); releasing there calls
 * [onDismissRequest]. Releasing elsewhere snaps the button to the nearest side edge as usual.
 * The panel itself has no "hide" action: closing it (X, back, outside) always keeps the button, so
 * a stray tap cannot remove the button and send the user back to Settings to turn it on again.
 */
internal class FloatingPanel(
    private val service: Service,
    private val onDismissRequest: () -> Unit,
    /** Where the user last left the button (saved across restarts); null for the default spot. */
    private val savedPosition: () -> FloatingButtonPosition?,
    private val onPositionChanged: (FloatingButtonPosition) -> Unit,
) {

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val expanded = mutableStateOf(false)
    private val screenHeightPx = mutableIntStateOf(0)
    private var root: OverlayRoot? = null
    private var owner: OverlayOwner? = null

    /** Collapsed button position (top-left, px); null until first shown. */
    private var buttonX: Int? = null
    private var buttonY = 0

    /** Drag state: the finger-following position, before snapping onto the dismiss target. */
    private var dragX = 0
    private var dragY = 0
    private var dragStartX = 0
    private var dragStartY = 0
    private var dismissTarget: DismissTarget? = null
    private var dismissWindow: DismissTargetWindow? = null
    private var captured = false

    val isShown: Boolean get() = root != null

    fun show() {
        if (root != null) return
        val newOwner = OverlayOwner(service.application).also { it.onShow() }
        val compose = ComposeView(service).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                FloatingPanelContent(
                    expanded = expanded.value,
                    screenHeightPx = screenHeightPx.intValue,
                    onExpand = { setExpanded(true) },
                    onCollapse = { setExpanded(false) },
                    onDragStart = ::startDrag,
                    onDrag = ::dragBy,
                    onDragEnd = ::endDrag,
                )
            }
        }
        // Compose looks the owners up from the window's root view, so they go on the root.
        val newRoot = OverlayRoot(service, onDismiss = { setExpanded(false) }).apply {
            setViewTreeLifecycleOwner(newOwner)
            setViewTreeSavedStateRegistryOwner(newOwner)
            setViewTreeViewModelStoreOwner(newOwner)
            addView(compose)
        }
        expanded.value = false
        screenHeightPx.intValue = screenBounds().height()
        try {
            windowManager.addView(newRoot, collapsedParams())
        } catch (e: RuntimeException) {
            // Permission revoked meanwhile, or the window type is not allowed on this device.
            newOwner.onRemove()
            throw e
        }
        root = newRoot
        owner = newOwner
        dismissWindow = DismissTargetWindow(service, windowManager, newOwner)
        // The button size is only known after layout; then put it fully on screen.
        newRoot.post {
            if (root === newRoot && !expanded.value) {
                clampButton()
                update(collapsedParams())
            }
        }
    }

    fun hide() {
        val current = root ?: return
        dismissWindow?.hide()
        dismissWindow = null
        dismissTarget = null
        captured = false
        runCatching { windowManager.removeViewImmediate(current) }
        owner?.onRemove()
        root = null
        owner = null
    }

    /** Keeps the button on screen after rotation or a display size change. */
    fun onScreenChanged() {
        if (root == null) return
        screenHeightPx.intValue = screenBounds().height()
        if (expanded.value) return
        clampButton()
        update(collapsedParams())
    }

    private fun setExpanded(value: Boolean) {
        if (root == null || expanded.value == value) return
        expanded.value = value
        update(if (value) expandedParams() else collapsedParams())
    }

    private fun startDrag() {
        if (root == null || expanded.value) return
        dragStartX = buttonX ?: 0
        dragStartY = buttonY
        dragX = dragStartX
        dragY = dragStartY
        captured = false
        val target = placeDismissTarget()
        dismissTarget = target
        dismissWindow?.show(target)
    }

    private fun dragBy(dx: Float, dy: Float) {
        val view = root ?: return
        if (expanded.value) return
        dragX += dx.roundToInt()
        dragY += dy.roundToInt()
        buttonX = dragX
        buttonY = dragY
        clampButton()
        dragX = buttonX ?: 0
        dragY = buttonY

        val target = dismissTarget
        val nowCaptured = target != null && target.captures(
            x = dragX + view.width / 2,
            y = dragY + view.height / 2,
            radius = target.size,
        )
        if (nowCaptured) {
            // Magnet: centre the button on the target while the finger stays in range.
            buttonX = target.centerX - view.width / 2
            buttonY = target.centerY - view.height / 2
        }
        if (nowCaptured != captured) {
            captured = nowCaptured
            dismissWindow?.setCaptured(nowCaptured)
            if (nowCaptured) view.performHapticFeedback(captureHaptic())
        }
        update(collapsedParams())
    }

    private fun endDrag() {
        dismissWindow?.hide()
        dismissTarget = null
        if (captured) {
            captured = false
            // Next time the button appears where it was before this drag, not on the target.
            buttonX = dragStartX
            buttonY = dragStartY
            onDismissRequest()
            return
        }
        snapToEdge()
    }

    private fun placeDismissTarget(): DismissTarget {
        val screen = screenBounds()
        val density = service.resources.displayMetrics.density
        return DismissTarget.place(
            screenWidth = screen.width(),
            screenHeight = screen.height(),
            bottomInset = bottomInset(),
            size = (DismissTargetBoxSize.value * density).roundToInt(),
            margin = (DISMISS_MARGIN_DP * density).roundToInt(),
        )
    }

    /** Navigation bar and display cutout at the bottom, so the target stays clear of them. */
    private fun bottomInset(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowManager.currentWindowMetrics.windowInsets
            .getInsets(WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout())
            .bottom
    } else {
        0
    }

    private fun captureHaptic() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }

    private fun snapToEdge() {
        val view = root ?: return
        val screen = screenBounds()
        val x = buttonX ?: 0
        val onRight = x + view.width / 2 >= screen.width() / 2
        buttonX = if (onRight) screen.width() - view.width else 0
        clampButton()
        update(collapsedParams())
        // Same measure as on restore (top edge / screen height), so the button returns where it was.
        val height = screen.height().coerceAtLeast(1)
        onPositionChanged(FloatingButtonPosition(onRight, (buttonY.toFloat() / height).coerceIn(0f, 1f)))
    }

    private fun clampButton() {
        val view = root ?: return
        val screen = screenBounds()
        val maxX = (screen.width() - view.width).coerceAtLeast(0)
        val maxY = (screen.height() - view.height).coerceAtLeast(0)
        buttonX = (buttonX ?: maxX).coerceIn(0, maxX)
        buttonY = buttonY.coerceIn(0, maxY)
    }

    private fun update(params: WindowManager.LayoutParams) {
        val view = root ?: return
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun collapsedParams() = baseParams(
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        val screen = screenBounds()
        if (buttonX == null) {
            // First show in this service: the saved spot, or the right edge a third of the way down.
            // clampButton() pulls it fully on screen once its size is known.
            val saved = savedPosition()
            buttonX = if (saved?.onRight == false) 0 else screen.width()
            buttonY = ((saved?.yFraction ?: DEFAULT_Y_FRACTION) * screen.height()).roundToInt()
        }
        x = buttonX ?: 0
        y = buttonY
    }

    private fun expandedParams() = baseParams(
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
    ).apply {
        gravity = Gravity.CENTER
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
    }

    private fun baseParams(flags: Int) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        flags,
        PixelFormat.TRANSLUCENT,
    ).apply { title = "SonicLibre floating panel" }

    private fun screenBounds(): Rect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowManager.currentWindowMetrics.bounds
    } else {
        val metrics = service.resources.displayMetrics
        Rect(0, 0, metrics.widthPixels, metrics.heightPixels)
    }

    private companion object {
        /** Gap between the dismiss target box and the bottom inset. */
        const val DISMISS_MARGIN_DP = 24

        const val DEFAULT_Y_FRACTION = 1f / 3
    }

    /** Collapses the panel on back or on a touch outside it. */
    @SuppressLint("ViewConstructor")
    private class OverlayRoot(context: Context, private val onDismiss: () -> Unit) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) onDismiss()
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onDismiss()
                return true
            }
            return super.dispatchTouchEvent(event)
        }
    }
}
