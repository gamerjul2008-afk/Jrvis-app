package com.jarvis.assistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * JARVIS AccessibilityService — grants screen reading + touch control.
 * Enable once in Settings → Accessibility → JARVIS.
 */
class JarvisAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
            private set
        val isRunning: Boolean get() = instance != null
        private val main = Handler(Looper.getMainLooper())
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    /* ================= Screen reading ================= */

    /** All visible text on the current screen, line by line. */
    fun readScreen(): String {
        val sb = StringBuilder()
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null) return
            node.text?.let { if (it.isNotBlank()) sb.appendLine(it.toString().trim()) }
            node.contentDescription?.let { if (it.isNotBlank()) sb.appendLine(it.toString().trim()) }
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        walk(rootInActiveWindow)
        return sb.toString().trim().ifEmpty { "(no readable text on screen right now)" }
    }

    /* ================= Gestures ================= */

    private fun gesture(path: Path, startMs: Long, durMs: Long, done: (() -> Unit)? = null) {
        val desc = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, startMs, durMs))
            .build()
        dispatchGesture(desc, object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) { done?.invoke() }
            override fun onCancelled(g: GestureDescription?) { done?.invoke() }
        }, null)
    }

    /** Tap the center of the screen, or a specific fraction (0..1) of width/height. */
    fun tap(fx: Float = 0.5f, fy: Float = 0.5f, done: (() -> Unit)? = null) {
        val m = resources.displayMetrics
        val p = Path().apply { moveTo(m.widthPixels * fx, m.heightPixels * fy) }
        gesture(p, 0, 60, done)
    }

    /** Find a node containing [text] and tap its center. Returns success. */
    fun tapOnText(text: String, done: (() -> Unit)? = null): Boolean {
        val r = findNodeBounds(text) ?: return false
        val p = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
        gesture(p, 0, 60, done)
        return true
    }

    /** Vertical swipe: fy1 -> fy2 (fractions). Positive delta scrolls down. */
    fun swipe(fx: Float, fy1: Float, fy2: Float, done: (() -> Unit)? = null) {
        val m = resources.displayMetrics
        val p = Path().apply {
            moveTo(m.widthPixels * fx, m.heightPixels * fy1)
            lineTo(m.widthPixels * fx, m.heightPixels * fy2)
        }
        gesture(p, 0, 300, done)
    }

    fun goHome() = performGlobalAction(GLOBAL_ACTION_HOME)
    fun goBack() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun openRecents() = performGlobalAction(GLOBAL_ACTION_RECENTS)
    fun openNotifications() = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    /* ================= Helpers ================= */

    private fun findNodeBounds(text: String): Rect? {
        val root = rootInActiveWindow ?: return null
        val nodes = root.findAccessibilityNodeInfosByText(text)
        for (n in nodes) {
            var t: AccessibilityNodeInfo? = n
            while (t != null && !t.isClickable) t = t.parent
            val target = t ?: n
            val r = Rect()
            target.getBoundsInScreen(r)
            if (!r.isEmpty) return r
        }
        return null
    }
}
