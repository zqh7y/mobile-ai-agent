package com.zqh7y.showonce.gym

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import org.json.JSONObject
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowLog

/** A phone on the desk: opens the gym, looks at it like an accessibility service and touches it like a finger. */
internal class Phone<T : ComponentActivity>(val controller: ActivityController<T>) {
    /** Not always the same one. When the phone is turned, Android makes a new one. */
    val activity: T get() = controller.get()

    init {
        val manager = activity.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        shadowOf(manager).setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))
        inFront()
    }

    /** Like on a real phone, the window in front has the focus. Without it no keyboard can write. */
    private fun inFront() {
        controller.windowFocusChanged(true)
        settle()
    }

    fun show(request: GymRequest) {
        ShadowLog.clear()
        GymScreen.show(activity, request)
        settle()
    }

    /** Holds the phone sideways. The new activity is empty, so the screen has to be shown after this. */
    fun turn() {
        RuntimeEnvironment.setQualifiers("+land")
        controller.configurationChange().visible()
        inFront()
    }

    /** Lets everything happen that is due now. */
    fun settle() = shadowOf(Looper.getMainLooper()).idle()

    fun later(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(millis))

    /** The windows on the screen, the one on top last. */
    fun windows(): List<View> = WindowInspector.getGlobalWindowViews().filter { it.isAttachedToWindow }

    /** All nodes of all windows, the way show-once gets them. */
    fun nodes(): List<AccessibilityNodeInfo> = windows().flatMap { window ->
        val root = window.createAccessibilityNodeInfo()
        // Without this a node only knows its children when a real accessibility service asks.
        root.setQueryFromAppProcessEnabled(window, true)
        buildList { collect(root, this) }
    }

    private fun collect(node: AccessibilityNodeInfo, into: MutableList<AccessibilityNodeInfo>) {
        into += node
        for (i in 0 until node.childCount) node.getChild(i)?.let { collect(it, into) }
    }

    fun thing(id: String): GymThing? = GymScreen.layout().firstOrNull { it.id == id }

    fun tap(id: String) {
        val box = checkNotNull(thing(id)) { "$id is not on the screen: ${GymScreen.layout().map { it.id }}" }.box
        tap(box.centerX(), box.centerY())
    }

    fun tap(x: Int, y: Int) {
        touch(MotionEvent.ACTION_DOWN, x, y)
        touch(MotionEvent.ACTION_UP, x, y)
        // A list shows the touch for a moment before it presses the line. In Robolectric that takes 125 ms.
        later(150)
    }

    fun hold(id: String) {
        val box = checkNotNull(thing(id)) { "$id is not on the screen" }.box
        touch(MotionEvent.ACTION_DOWN, box.centerX(), box.centerY())
        later(1_000)
        // Compose measures this with a real clock and not with the one of Robolectric.
        Thread.sleep(LONG_PRESS)
        settle()
        touch(MotionEvent.ACTION_UP, box.centerX(), box.centerY())
        settle()
    }

    /** Real keys, the way `adb shell input text` sends them. */
    fun type(text: String) {
        val keys = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(text.toCharArray())
        checkNotNull(keys) { "no keys for $text" }.forEach { windows().last().dispatchKeyEvent(it) }
        settle()
    }

    /** The line a keyboard on the screen writes through. Null when no field has the cursor. */
    fun keyboard(): InputConnection? = windows().last().findFocus()?.onCreateInputConnection(EditorInfo())

    /** All texts that an accessibility service can read. */
    fun texts(): List<String> = nodes().mapNotNull { it.text?.toString() }

    fun swipe(fromX: Int, fromY: Int, toX: Int, toY: Int) {
        touch(MotionEvent.ACTION_DOWN, fromX, fromY)
        for (i in 1..10) {
            later(16)
            touch(MotionEvent.ACTION_MOVE, fromX + (toX - fromX) * i / 10, fromY + (toY - fromY) * i / 10)
        }
        touch(MotionEvent.ACTION_UP, toX, toY)
        later(1_000)
    }

    /** Everything that can be scrolled: what lies on top comes first, and in there the innermost list. */
    fun lists(): List<AccessibilityNodeInfo> = nodes().filter { it.isScrollable && it.isVisibleToUser }.asReversed()

    /** Scrolls the first of these lists that still moves. False when none of them does. */
    fun scroll(lists: List<AccessibilityNodeInfo> = lists()): Boolean {
        val moved = lists.any { it.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) }
        roll()
        return moved
    }

    /** Lets a list roll on. Classic views only do that while they are drawn, and Robolectric doesn't draw by itself. */
    fun roll() = repeat(8) {
        later(60)
        look {}
    }

    /** The same with a finger, for pages that tell nobody what can be scrolled. A [shelf] is pulled sideways. */
    fun pull(shelf: Rect?): Boolean {
        val (width, height) = activity.screen.width() to activity.screen.height()
        val moved = shelf != null &&
            changes { swipe(width * 7 / 10, shelf.centerY(), width * 3 / 10, shelf.centerY()) }
        return moved || changes { swipe(width / 2, height * 6 / 10, width / 2, height * 4 / 10) }
    }

    /** Does the screen look different afterwards? */
    private fun changes(action: () -> Unit): Boolean = look { before ->
        action()
        look { after -> !after.sameAs(before) }
    }

    /** What the screen shows, with all its windows. The picture is gone afterwards, because it needs 10 MB. */
    fun <R> look(use: (Bitmap) -> R): R {
        val picture = activity.screen.run { Bitmap.createBitmap(width(), height(), Bitmap.Config.ARGB_8888) }
        val canvas = Canvas(picture)
        try {
            draw(canvas)
            return use(picture)
        } finally {
            // The memory isn't free as long as the canvas still knows the picture.
            canvas.setBitmap(null)
            picture.recycle()
        }
    }

    private fun draw(canvas: Canvas) = windows().forEachIndexed { i, window ->
        if (i > 0) canvas.drawColor(Color.argb(150, 0, 0, 0))
        val corner = window.onScreen()
        canvas.save()
        canvas.translate(corner.left.toFloat(), corner.top.toFloat())
        window.draw(canvas)
        canvas.restore()
    }

    private var downAt = 0L

    private fun touch(action: Int, x: Int, y: Int) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downAt = now
        val window = windows().last { it.onScreen().contains(x, y) }
        val corner = window.onScreen()
        val event = MotionEvent.obtain(downAt, now, action, x.toFloat(), y.toFloat(), 0)
        // The event keeps its place on the screen and gets another one inside the window.
        event.offsetLocation(-corner.left.toFloat(), -corner.top.toFloat())
        window.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun View.onScreen(): Rect {
        val corner = IntArray(2).also { getLocationOnScreen(it) }
        return Rect(corner[0], corner[1], corner[0] + width, corner[1] + height)
    }

    /** What the gym wrote to logcat, only the lines of one kind if [event] is given. */
    fun log(event: String? = null): List<JSONObject> = ShadowLog.getLogsForTag("GYM").map { JSONObject(it.msg) }
        .filter { event == null || it.getString("e") == event }

    fun pressed(): List<String> = log("press").map { it.getString("id") }

    /**
     * The last line matters. When a test ends in the middle of something that Compose has begun, Compose never wakes up
     * again in this process, and all screens of later tests stay empty.
     */
    fun close() {
        GymScreen.close()
        controller.pause().stop().destroy()
        settle()
    }

    companion object {
        fun start(): Phone<ComponentActivity> = Phone(Robolectric.buildActivity(ComponentActivity::class.java).setup())

        const val SIZE = "w411dp-h914dp-420dpi"
        private const val LONG_PRESS = 700L
    }
}

internal fun AccessibilityNodeInfo.box() = Rect().also { getBoundsInScreen(it) }

internal val Activity.screen: Rect get() = resources.displayMetrics.let { Rect(0, 0, it.widthPixels, it.heightPixels) }
