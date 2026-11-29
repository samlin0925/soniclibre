package com.soniclibre.app.overlay

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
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
 */
internal class FloatingPanel(private val service: Service) {

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val expanded = mutableStateOf(false)
    private val screenHeightPx = mutableIntStateOf(0)
    private var root: OverlayRoot? = null
    private var owner: OverlayOwner? = null

    /** Collapsed button position (top-left, px); null until first shown. */
    private var buttonX: Int? = null
    private var buttonY = 0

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
                    onDrag = ::dragBy,
                    onDragEnd = ::snapToEdge,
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

    private fun dragBy(dx: Float, dy: Float) {
        if (expanded.value) return
        buttonX = (buttonX ?: 0) + dx.roundToInt()
        buttonY += dy.roundToInt()
        clampButton()
        update(collapsedParams())
    }

    private fun snapToEdge() {
        val view = root ?: return
        val screen = screenBounds()
        val x = buttonX ?: 0
        buttonX = if (x + view.width / 2 < screen.width() / 2) 0 else screen.width() - view.width
        clampButton()
        update(collapsedParams())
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
        // First show: right edge, a third of the way down.
        x = buttonX ?: screen.width()
        y = if (buttonX == null) screen.height() / 3 else buttonY
        if (buttonX == null) buttonY = y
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
