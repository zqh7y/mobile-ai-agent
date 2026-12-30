package com.zqh7y.showonce.service.over

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.TextView
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.Aloud
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.R
import kotlin.math.hypot

/**
 * All windows this app puts on top of others. Only used on the main thread. Every window goes through [put] and [take],
 * so [clear] always leaves nothing behind.
 */
class Overlays(private val service: AccessibilityService, private val paper: Paper) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val shown = LinkedHashMap<View, LayoutParams>()

    /** Said by TalkBack when it comes to one of these windows. */
    private val name = service.applicationInfo.loadLabel(service.packageManager)

    private val aloud = Aloud(service)
    private var frame: FrameView? = null

    /** What watches, works and asks. One view in one window for all of it, so that a finger on "Stop" never loses it. */
    private var bubble: BubbleView? = null
    private var now: Bubble? = null

    /** What it shows again after a question. */
    private var calm: Bubble? = null

    /** It shows [now] only when the finger on it is gone. */
    private var late = false

    /** It lies below the glass for so long. */
    private var sunk = false

    /** Some words nobody has to answer. */
    private var note: TextView? = null
    private var keyboard: Int? = null

    /** What the user may want to press or write in on the page below. */
    private var wanted = emptyList<Wanted>()

    /** The bubble never lies on this: the next press, the field, what a question is about. */
    private var must = emptyList<Box>()

    /** The bubble moves by itself at most once for each page, or it would jump about. */
    private var mayMove = true

    /** Left plus right of the bubble, for it grows to both sides. */
    private var middle = 0
    private var placedIn: Box? = null

    /** Where it lies when it asks nothing, as [middle] and top. Null means at home. */
    private var spot: Pair<Int, Int>? = null

    /** He put it at [spot] himself. When it has to go away from there, it stays near that place. */
    private var isHis = false
    private var pulled = 0f
    private var restX = 0f
    private var restY = 0f

    /** Hears when a finger comes down on the bubble. */
    var hand: Hand? = null

    /** Somebody is about to press something on the bubble. */
    val isHeld: Boolean get() = bubble?.isHeld == true

    /** Something on the bubble is just being read aloud, or a finger that explores the screen is on it. */
    val isRead: Boolean get() = aloud.isOn && bubble?.parts().orEmpty().any { it.isAccessibilityFocused || it.isHovered }

    private fun View.parts(): Sequence<View> =
        sequenceOf(this) + if (this is ViewGroup) (0 until childCount).asSequence().flatMap { getChildAt(it).parts() } else emptySequence()

    private val finger = object : Hand {
        override fun down() {
            pulled = 0f
            hand?.down()
        }

        override fun up(chose: Boolean) {
            // Whoever pulled it away wanted just that. A finger that only slipped off "Stop" didn't.
            hand?.up(chose || pulled >= paper.dp(BubbleView.FINGER))
            bubble?.post(::free)
        }
    }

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

    /**
     * From Android 13 on a window that was only moved doesn't always hear where it is now. Whoever reads the screen aloud would
     * look for "Stop" in the old place, so it is laid out once more.
     */
    private fun move(view: View) {
        val p = shown[view] ?: return
        try {
            windows.updateViewLayout(view, p)
            view.post(view::requestLayout)
        } catch (_: RuntimeException) {
            shown.remove(view)
        }
    }

    // ---- The bubble -------------------------------------------------------------------------------------------------

    private fun say(new: Bubble) {
        val asked = now is Bubble.Asking
        now = new
        if (new !is Bubble.Asking) calm = new
        if (isHeld) {
            late = true
            return
        }
        late = false
        val b = bubble ?: BubbleView(paper, finger, ::toEnd, ::drag).also { bubble = it }
        b.show(new)
        if (new is Bubble.Asking) {
            b.parts().filterIsInstance<PillView>().zip(new.answers.asSequence()).forEach { (pill, a) ->
                pill.contentDescription = a.spoken
            }
        }
        val isFirst = b !in shown
        place(fresh = isFirst || asked != new is Bubble.Asking, wanted = if (isFirst) wanted else emptyList())
    }

    /** The finger is gone, so everything that had to wait for it happens now. */
    private fun free() {
        if (isHeld) return
        if (sunk) raise()
        if (late) now?.let(::say)
    }

    /** An answer counts only for the question that he saw. */
    private fun asking(text: String, answers: List<Answer>, works: Boolean, aloud: Boolean, stop: (() -> Unit)?): Bubble {
        var mine: Bubble? = null
        val safe = answers.map { a -> Answer(a.word, a.acts, a.spoken) { if (now === mine || (now as? Bubble.Asking)?.aloud == false) a.pressed() } }
        return Bubble.Asking(text, safe, works, aloud, stop).also { mine = it }
    }

    /** The screen without the bars of the system and without the keyboard. */
    private fun room(area: Box) = Box(area.left, area.top, area.right, maxOf(area.top + 1, minOf(area.bottom, keyboard ?: area.bottom)))

    /**
     * Looks whether it lies in the way, and only then moves it.
     * @param fresh it is seen for the first time in this size, so where it is right now doesn't count.
     * @return true when it has another place now.
     */
    private fun place(fresh: Boolean = false, wanted: List<Wanted> = emptyList()): Boolean {
        val b = bubble ?: return false
        val area = area()
        val isTurned = area != placedIn
        if (isTurned) {
            spot = null
            isHis = false
        }
        placedIn = area
        val room = room(area)
        b.most = room.height
        b.measure(
            View.MeasureSpec.makeMeasureSpec(area.width, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(area.height, View.MeasureSpec.AT_MOST),
        )
        fun at(middle: Int, top: Int): Box = ((middle - b.measuredWidth) / 2).let { Box(it, top, it + b.measuredWidth, top + b.measuredHeight) }
        val air = paper.px(AIR)
        val home = at(area.left + area.right, area.top + air)
        val old = shown[b]
        val here = if (fresh || isTurned || old == null) spot?.let { (x, y) -> at(x, y) } ?: home else at(middle, old.y)
        val to = DotPlace.near(if (isHis) here else home, here, room, must, wanted, air)
        if (here != to || old == null || isTurned) middle = to.left + to.right
        if (now !is Bubble.Asking) spot = middle to to.top
        val p = old ?: fromCorner(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, 0)
        val moved = old == null || p.x != to.left || p.y != to.top
        p.x = to.left
        p.y = to.top
        if (old == null) {
            put(b, p)
        } else if (moved) {
            move(b)
        }
        placeNote()
        return moved
    }

    /** His finger pulls it. Where he puts it, it stays until the page is another one. */
    private fun drag(dx: Float, dy: Float) {
        val b = bubble ?: return
        val p = shown[b] ?: return
        pulled += hypot(dx, dy)
        restX += dx
        restY += dy
        val x = restX.toInt()
        val y = restY.toInt()
        restX -= x
        restY -= y
        put(b, p, p.x + x, p.y + y)
    }

    /** The same for TalkBack. */
    private fun toEnd(top: Boolean) {
        val b = bubble ?: return
        shown[b]?.let { put(b, it, it.x, if (top) 0 else Int.MAX_VALUE / 2) }
    }

    private fun put(b: BubbleView, p: LayoutParams, x: Int, y: Int) {
        val room = room(area())
        p.x = x.coerceIn(room.left, maxOf(room.left, room.right - b.measuredWidth))
        p.y = y.coerceIn(room.top, maxOf(room.top, room.bottom - b.measuredHeight))
        middle = 2 * p.x + b.measuredWidth
        spot = middle to p.y
        isHis = true
        mayMove = false
        move(b)
        placeNote()
    }

    // ---- Watching ---------------------------------------------------------------------------------------------------

    /** @param more opens the question with everything else he can do. */
    fun watching(steps: Int, pause: () -> Unit, more: () -> Unit, done: () -> Unit) {
        frame(FrameView.Kind.WATCHES)
        say(Bubble.Watching(steps, pause, more, done))
    }

    /** The frame is gone, and the bubble says why. Otherwise somebody goes on showing, and nothing is remembered. */
    fun paused(steps: Int, goOn: () -> Unit, done: () -> Unit) {
        frame(FrameView.Kind.NONE)
        // Nobody looks any more, so nobody would say when it goes away.
        keyboard = null
        wanted = emptyList()
        say(Bubble.Paused(steps, goOn, done))
        @Suppress("DEPRECATION")
        bubble?.announceForAccessibility(paper.context.getString(R.string.paused_watching))
    }

    /** What lies on the page below. Moves nothing. */
    internal fun below(wanted: List<Wanted>, keyboardTop: Int?) {
        if (now is Bubble.Paused) return
        this.wanted = wanted
        if (keyboardTop != keyboard) mayMove = true
        keyboard = keyboardTop
    }

    /** Whatever changes on the page now, the user did it. So the bubble may go out of the way once more. */
    fun newPage() {
        mayMove = true
    }

    /**
     * The bubble never covers the keyboard, and nothing that can be pressed as long as there is another place. Nothing moves
     * while a finger is on it, and a question only when the keyboard comes.
     */
    fun keepAbove(keyboardTop: Int?) {
        below(wanted, keyboardTop)
        val b = bubble ?: return
        val p = shown[b] ?: return
        if (now is Bubble.Paused || isHeld) return
        if (now is Bubble.Asking) {
            if (p.y + b.measuredHeight > room(area()).bottom) place()
        } else if (place(wanted = if (mayMove) wanted else emptyList())) {
            mayMove = false
        }
    }

    // ---- Working ----------------------------------------------------------------------------------------------------

    /** @param text a few words, like "4 of 6". */
    fun working(text: String, share: Float, stop: () -> Unit) {
        frame(FrameView.Kind.WORKS)
        Link.asks(false)
        // Nobody types while the app presses.
        keyboard = null
        // A whole sentence has no room between the slime and "Stop".
        if (text.length > SHORT) return say(asking(text, emptyList(), works = true, aloud = true, stop))
        say(Bubble.Working(text, share, stop = stop))
    }

    /**
     * A whole sentence, with words to press or without.
     * @param works it is part of a run that goes on, so the frame is there.
     * @param aloud false when it only counts down.
     */
    fun bar(text: String, answers: List<Answer>, works: Boolean, aloud: Boolean = true, stop: () -> Unit) {
        if (works) frame(FrameView.Kind.WORKS)
        Link.asks(false)
        say(asking(text, answers, works, aloud, stop))
    }

    fun noFrame() = frame(FrameView.Kind.NONE)

    /** The ring, and the bubble somewhere else. */
    fun ring(box: Box, millis: Long) {
        if (!isHeld) {
            must += box.wider()
            place()
        }
        frame?.ring(box, millis)
    }

    fun ringToType(box: Box?) {
        typing(box)
        box?.let { frame?.ring(it, 0) }
    }

    /**
     * He has to type now. So it lies neither on the field nor on the keys and, if there is room, not on a button either.
     * Comes again whenever the page was read.
     */
    internal fun typing(field: Box?, wanted: List<Wanted> = emptyList(), keyboardTop: Int? = null) {
        if (isHeld) return
        must = listOfNotNull(field)
        keyboard = keyboardTop
        place(fresh = true, wanted = wanted)
    }

    /** No press of ours may land on the bubble, so it goes away from there. Returns true when it had to move. */
    fun keepFree(box: Box): Boolean {
        if (isHeld) return false
        // Only this counts now. Another thing next to it must not push the bubble onto it.
        must = listOf(box.wider())
        return place()
    }

    private fun Box.wider() = paper.px(AIR).let { Box(left - it, top - it, right + it, bottom + it) }

    fun clean() {
        must = emptyList()
        frame?.clean()
    }

    // ---- Questions --------------------------------------------------------------------------------------------------

    /**
     * A question, where it doesn't cover what it is about. He can move it with his finger, too.
     * @param stop has to be there in every question of a run.
     * @param about these get numbers. [near] has to be seen as well, but gets none.
     * @param onPage the answer is a press on the page, so as much as possible of that has to stay free.
     */
    fun ask(
        text: String,
        answers: List<Answer>,
        stop: (() -> Unit)? = null,
        about: List<Box> = emptyList(),
        watches: Boolean = false,
        quiet: Boolean = false,
        near: List<Box> = emptyList(),
        onPage: Boolean = false,
    ) {
        frame?.clean()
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
        must = about + near
        Link.asks(true)
        say(asking(text, answers, works = stop != null, aloud = true, stop))
        if (!isHeld) place(fresh = true, wanted = if (onPage) wanted else emptyList())
    }

    /** Back to what it was before the question. A run always keeps its "Stop". */
    fun unask() {
        Link.asks(false)
        clean()
        val question = now as? Bubble.Asking ?: return
        val next = calm ?: question.stop?.let { Bubble.Working(paper.context.getString(R.string.working), 0f, stop = it) }
        if (next != null) return say(next)
        val b = bubble
        bubble = null
        now = null
        take(b)
    }

    /**
     * Some words nobody has to answer. The finger goes through them.
     * @param spoken is read aloud in their place.
     */
    fun note(text: String, spoken: String? = null) {
        unnote()
        note = paper.text(16f, 23f, bold = false, color = Ink.ON_NIGHT).also {
            it.text = text
            it.contentDescription = spoken
            it.background = GradientDrawable().apply {
                setColor(Ink.NIGHT)
                cornerRadius = paper.dp(20f)
            }
            it.setPadding(paper.px(18f), paper.px(12f), paper.px(18f), paper.px(12f))
            it.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        placeNote()
    }

    /** Next to the bubble, and never on it. */
    private fun placeNote() {
        val n = note ?: return
        val area = area()
        val room = room(area)
        val air = paper.px(AIR)
        n.maxWidth = minOf(area.width - 2 * paper.px(BubbleView.BESIDE), paper.px(420f))
        n.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val b = bubble?.let { v -> shown[v]?.let { Box(it.x, it.y, it.x + v.measuredWidth, it.y + v.measuredHeight) } }
        val left = ((b?.let { it.left + it.right } ?: (area.left + area.right)) - n.measuredWidth) / 2
        val top = (b?.bottom ?: area.top) + air
        val home = Box(left, top, left + n.measuredWidth, top + n.measuredHeight)
        val to = DotPlace.near(home, home, room, listOfNotNull(b) + must, emptyList(), air)
        val old = shown[n]
        if (old != null && old.x == to.left && old.y == to.top) return
        val p = old ?: fromCorner(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, LayoutParams.FLAG_NOT_TOUCHABLE)
        p.x = to.left
        p.y = to.top
        if (old == null) put(n, p) else move(n)
    }

    fun unnote() {
        take(note)
        note = null
    }

    // ---- Things without a look --------------------------------------------------------------------------------------

    /** A window that belongs to the watcher: the glass or the sensor. */
    fun add(view: View, p: LayoutParams): Boolean = put(view, p)

    /** The glass covers the app, but never our own bubble. Whatever is added last lies on top. */
    fun addBelow(view: View, p: LayoutParams): Boolean {
        if (!put(view, p)) return false
        // A window that is taken away loses its finger, and perhaps that one is on "Stop". It keeps it below the glass, too.
        if (isHeld) sunk = true else raise()
        return true
    }

    private fun raise() {
        sunk = false
        for (v in listOf(note, bubble)) {
            val old = v?.let { shown[it] } ?: continue
            take(v)
            put(v, old)
        }
    }

    fun change(view: View, how: (LayoutParams) -> Unit) {
        shown[view]?.let(how) ?: return
        move(view)
    }

    /** Puts it exactly there, counted from the corner of the screen. Does nothing when it is there already. */
    @android.annotation.SuppressLint("RtlHardcoded")
    fun fit(view: View, box: Box) {
        val p = shown[view] ?: return
        if (p.x == box.left && p.y == box.top && p.width == box.width && p.height == box.height) return
        p.gravity = Gravity.TOP or Gravity.LEFT
        p.x = box.left
        p.y = box.top
        p.width = box.width
        p.height = box.height
        move(view)
    }

    fun remove(view: View) = take(view)

    /** Everything is gone after this, whatever was there before. */
    fun clear() {
        Link.asks(false)
        bubble = null
        now = null
        calm = null
        late = false
        sunk = false
        shown.keys.toList().asReversed().forEach(::take)
        frame = null
        note = null
        keyboard = null
        wanted = emptyList()
        must = emptyList()
        mayMove = true
        placedIn = null
        spot = null
        isHis = false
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
            (bubble ?: f).announce(words)
        }
        // While something is pressed the screen must not go off, and not while a run listens for his answer.
        shown[f]?.let { p ->
            val on = kind == FrameView.Kind.WORKS || kind == FrameView.Kind.WATCHES && hand != null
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

    /**
     * A small window whose place is counted from the corner of the screen, like everything that is read from it. Otherwise
     * Android counts from below the status bar up to version 11, and from the corner later. Places are counted from the left in
     * every language, so it isn't the start of a line.
     */
    @android.annotation.SuppressLint("RtlHardcoded")
    private fun fromCorner(width: Int, height: Int, flags: Int) =
        window(width, height, flags or LayoutParams.FLAG_LAYOUT_IN_SCREEN, whole = true).apply { gravity = Gravity.TOP or Gravity.LEFT }

    /**
     * Where apps get their fingers, for the glass: everything except the bars of the system that can be seen right now. Null
     * where Android keeps the glass off them by itself, up to version 11.
     */
    fun appArea(): Box? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val m = windows.maximumWindowMetrics
        val i = m.windowInsets.getInsets(android.view.WindowInsets.Type.systemBars())
        return Box(m.bounds.left + i.left, m.bounds.top + i.top, m.bounds.right - i.right, m.bounds.bottom - i.bottom)
    }

    /** Up to version 11 Android keeps such windows off the bars. On 13 the bar with "Stop" lay on the bar for swipes. */
    private val byHand get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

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

    private companion object {
        /** "112 of 112" is short. */
        const val SHORT = 14

        /** Between the bubble and what it must not cover, and above it at home, in dp. */
        const val AIR = 8f
    }
}
