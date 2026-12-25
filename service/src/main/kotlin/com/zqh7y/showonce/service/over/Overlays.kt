package com.zqh7y.showonce.service.over

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.pen.TaskPicture
import com.zqh7y.showonce.service.R

/**
 * All windows this app puts on top of others. Only used on the main thread. Every window goes through [put] and [take],
 * so [clear] always leaves nothing behind.
 */
class Overlays(private val service: AccessibilityService, private val paper: Paper) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val shown = LinkedHashMap<View, LayoutParams>()

    /** Said by TalkBack when it comes to one of these windows. */
    private val name = service.applicationInfo.loadLabel(service.packageManager)

    private var frame: FrameView? = null
    private var dot: DotView? = null
    private var bar: BarView? = null
    private var sheet: SheetView? = null
    private var note: SheetView? = null
    private var barOnTop = true

    /** Hears when a finger comes down on the bar. */
    var hand: Hand? = null

    /** For the tests that nothing stays behind, and to press something in them. */
    val count: Int get() = shown.size
    internal val views: Set<View> get() = shown.keys

    private fun put(view: View, p: LayoutParams): Boolean {
        if (view in shown) return true
        return try {
            windows.addView(view, p)
            shown[view] = p
            true
        } catch (_: RuntimeException) {
            // The service was switched off a moment ago.
            false
        }
    }

    private fun take(view: View?) {
        if (view == null || shown.remove(view) == null) return
        try {
            windows.removeViewImmediate(view)
        } catch (_: RuntimeException) {
            // Already gone together with the service.
        }
    }

    private fun move(view: View) {
        val p = shown[view] ?: return
        try {
            windows.updateViewLayout(view, p)
        } catch (_: RuntimeException) {
            shown.remove(view)
        }
    }

    // ---- Watching ---------------------------------------------------------------------------------------------------

    fun watching(steps: Int, pressed: () -> Unit) {
        frame(FrameView.Kind.WATCHES)
        val d = dot ?: DotView(paper, pressed, ::drag).also {
            dot = it
            val p = window(paper.px(DotView.SIZE), paper.px(DotView.SIZE), 0)
            p.gravity = Gravity.TOP or Gravity.START
            val area = area()
            p.x = area.right - paper.px(DotView.SIZE + 12f)
            p.y = area.top + area.height * 2 / 5
            put(it, p)
        }
        d.paused = false
        d.count = steps
    }

    fun paused(steps: Int) {
        frame(FrameView.Kind.NONE)
        dot?.paused = true
        dot?.count = steps
    }

    private fun drag(dx: Float, dy: Float) {
        val d = dot ?: return
        val p = shown[d] ?: return
        val area = area()
        p.x = (p.x + dx.toInt()).coerceIn(area.left, area.right - d.width)
        p.y = (p.y + dy.toInt()).coerceIn(area.top, area.bottom - d.height)
        move(d)
    }

    /** The dot never covers the keyboard. */
    fun keepAbove(keyboardTop: Int?) {
        val d = dot ?: return
        val p = shown[d] ?: return
        if (keyboardTop != null && p.y + paper.px(DotView.SIZE) > keyboardTop) {
            p.y = (keyboardTop - paper.px(DotView.SIZE + 8f)).coerceAtLeast(0)
            move(d)
        }
    }

    // ---- Working ----------------------------------------------------------------------------------------------------

    fun working(picture: TaskPicture?, text: String, share: Float, answers: List<Answer>) {
        frame(FrameView.Kind.WORKS)
        bar(picture, text, share, answers)
    }

    fun bar(picture: TaskPicture?, text: String, share: Float, answers: List<Answer>, aloud: Boolean = true) {
        val b = bar ?: BarView(paper, picture, hand).also {
            bar = it
            barOnTop = true
            put(it, window(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, 0).apply { gravity = Gravity.TOP })
        }
        b.say(text, answers, aloud)
        b.share = share
    }

    fun noFrame() = frame(FrameView.Kind.NONE)

    /** The ring, and the bar on the side that is farther away. */
    fun ring(box: Box, millis: Long) {
        keepFree(box)
        frame?.ring(box, millis)
    }

    /** Moves the bar to the other edge when it lies near this place. Returns true when it had to move. */
    fun keepFree(box: Box): Boolean {
        val b = bar ?: return false
        val area = area()
        val top = box.centerY > area.top + area.height / 2
        if (top == barOnTop || b.isHeld) return false
        barOnTop = top
        shown[b]?.gravity = if (top) Gravity.TOP else Gravity.BOTTOM
        move(b)
        return true
    }

    fun clean() {
        frame?.clean()
    }

    // ---- Questions --------------------------------------------------------------------------------------------------

    /** A question at the bottom, or at the top when the buttons it is about are at the bottom. */
    fun ask(text: String, answers: List<Answer>, about: List<Box> = emptyList(), watches: Boolean = false, quiet: Boolean = false) {
        unask()
        frame(
            if (quiet) {
                FrameView.Kind.NONE
            } else if (watches) {
                FrameView.Kind.WATCHES
            } else {
                FrameView.Kind.WORKS
            },
        )
        frame?.number(about)
        take(bar)
        bar = null
        val area = area()
        val low = about.any { it.centerY > area.top + area.height * 3 / 5 }
        sheet = SheetView(paper, text, answers).also {
            put(it, window(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, 0).apply { gravity = if (low) Gravity.TOP else Gravity.BOTTOM })
        }
    }

    fun unask() {
        take(sheet)
        sheet = null
        frame?.clean()
    }

    /** Some words nobody has to answer. The finger goes through them. */
    fun note(text: String) {
        unnote()
        note = SheetView(paper, text, emptyList()).also {
            put(it, window(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, LayoutParams.FLAG_NOT_TOUCHABLE).apply { gravity = Gravity.TOP })
        }
    }

    fun unnote() {
        take(note)
        note = null
    }

    // ---- Things without a look --------------------------------------------------------------------------------------

    /** A window that belongs to the watcher: the glass or the sensor. */
    fun add(view: View, p: LayoutParams): Boolean = put(view, p)

    /** The glass covers the app, but never our own dot, bar or questions. Whatever is added last lies on top. */
    fun addBelow(view: View, p: LayoutParams): Boolean {
        if (!put(view, p)) return false
        for (v in listOf(note, dot, bar, sheet)) {
            val old = v?.let { shown[it] } ?: continue
            take(v)
            put(v, old)
        }
        return true
    }

    fun change(view: View, how: (LayoutParams) -> Unit) {
        shown[view]?.let(how) ?: return
        move(view)
    }

    fun remove(view: View) = take(view)

    /** Everything is gone after this, whatever was there before. */
    fun clear() {
        shown.keys.toList().asReversed().forEach(::take)
        frame = null
        dot = null
        bar = null
        sheet = null
        note = null
        hand = null
    }

    // ---- Windows ----------------------------------------------------------------------------------------------------

    private fun frame(kind: FrameView.Kind) {
        val f = frame ?: FrameView(paper).also {
            frame = it
            val flags = LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS
            put(it, window(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, flags, whole = true))
        }
        if (f.kind != kind) {
            f.kind = kind
            val words = when (kind) {
                FrameView.Kind.WATCHES -> R.string.watching
                FrameView.Kind.WORKS -> R.string.working
                FrameView.Kind.NONE -> null
            }
            // For people who can't see the frame.
            (dot ?: f).announce(words)
        }
        // While something is pressed the screen must not go off.
        shown[f]?.let { p ->
            val on = kind == FrameView.Kind.WORKS
            if (on != (p.flags and LayoutParams.FLAG_KEEP_SCREEN_ON != 0)) {
                p.flags = p.flags xor LayoutParams.FLAG_KEEP_SCREEN_ON
                move(f)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun View.announce(words: Int?) {
        if (words != null) announceForAccessibility(paper.context.getString(words))
    }

    /** Where nothing of the system is drawn: no status bar, no buttons, no hole for the camera. */
    fun area(): Box {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val m = windows.maximumWindowMetrics
            val i = m.windowInsets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
            return Box(m.bounds.left + i.left, m.bounds.top + i.top, m.bounds.right - i.right, m.bounds.bottom - i.bottom)
        }
        val size = android.graphics.Point()
        @Suppress("DEPRECATION")
        windows.defaultDisplay.getRealSize(size)
        val metrics = service.resources.displayMetrics
        return Box(0, bar("status_bar_height"), size.x, minOf(size.y, bar("status_bar_height") + metrics.heightPixels))
    }

    @android.annotation.SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun bar(name: String): Int {
        val id = service.resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) service.resources.getDimensionPixelSize(id) else 0
    }

    /** Every window of this app is made here. None of them ever takes the keyboard away from the app below. */
    fun window(width: Int, height: Int, flags: Int, whole: Boolean = false): LayoutParams {
        val all = flags or LayoutParams.FLAG_NOT_FOCUSABLE
        return LayoutParams(width, height, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, all, PixelFormat.TRANSLUCENT).apply {
            title = name
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                if (whole) fitInsetsTypes = 0
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && whole) {
                layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }
}
