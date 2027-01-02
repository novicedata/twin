package com.novicedata.twin

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager


/** On Home with the status bar hidden, send the first top-edge pull directly to Android. */
internal class PullStrip(private val service: AccessibilityService, private val wm: WindowManager, private val onPull: (ShadePanel) -> Unit) {
    private var view: View? = null
    private val density get() = service.resources.displayMetrics.density

    fun add() {
        if (view != null) return
        val slop = ViewConfiguration.get(service).scaledTouchSlop.toFloat()
        val strip = object : View(service) {
            private var downX = 0f
            private var downY = 0f
            private var fired = false
            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y; fired = false }
                    // Fired on the way down, not on release: the system cancels a touch that goes about 25 dp, so a later trigger never fires.
                    // A quick swipe can jump from the edge to past that point between two events, so the first thing the strip sees
                    // after the touch down is the cancel (or the lift) already far down: that counts as the pull too.
                    MotionEvent.ACTION_MOVE, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP -> if (!fired && isPullDown(event.x - downX, event.y - downY, slop)) {
                        fired = true
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onPull(pullPanel(downX, width.toFloat()))
                    }
                }
                return true
            }
        }.apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        val statusBar = runCatching { wm.currentWindowMetrics.windowInsets.getInsets(android.view.WindowInsets.Type.statusBars()).top }.getOrDefault(0)
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, pullStripHeight(statusBar, density),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        if (runCatching { wm.addView(strip, params) }.isSuccess) view = strip
    }

    fun remove() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }
}

internal fun pullPanel(x: Float, width: Float): ShadePanel = if (x < width / 2f) ShadePanel.NOTIFICATIONS else ShadePanel.QUICK_SETTINGS
internal fun isPullDown(dx: Float, dy: Float, slop: Float): Boolean = dy > slop * 1.5f && dy > kotlin.math.abs(dx) * .5f
internal fun pullStripHeight(statusBarPx: Int, density: Float): Int = statusBarPx.coerceIn((24 * density).toInt(), (48 * density).toInt())
internal fun homeStripWanted(twinInFront: Boolean, verticalStatus: Boolean) = twinInFront && verticalStatus
