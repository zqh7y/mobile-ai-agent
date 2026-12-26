package com.zqh7y.showonce.service.over

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.TextView
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.pen.TaskPicture
import com.zqh7y.showonce.service.Link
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

    /** "Watching", next to the dot. Not everybody can tell red from yellow. */
    private var word: TextView? = null
    private var keyboard: Int? = null

    /** What the user may want to press or write in on the page below. */
    private var wanted = emptyList<Wanted>()

    /** The dot moves by itself at most once for each page, or it would jump about. */
    private var mayMove = true
    private var bar: BarView? = null

    /** "Paused", while nothing of a show is seen. */
    private var strip: BarView? = null
    private var sheet: SheetView? = null
    private var note: SheetView? = null
    private var barOnTop = true

    /** Where the bar begins when it lies at neither end, because he types. */
    private var barAt: Int? = null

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

    // ---- Watching ---------------------------------------------------------------------------------------------------

    fun watching(steps: Int, pressed: () -> Unit) {
        unpause()
        frame(FrameView.Kind.WATCHES)
        val d = dot ?: DotView(paper, pressed, ::drag).also {
            dot = it
            val p = fromCorner(paper.px(DotView.SIZE), paper.px(DotView.SIZE), 0)
            val area = area()
            p.x = area.right - paper.px(DotView.SIZE + EDGE)
            p.y = minOf(area.top + area.height * 2 / 5, lowest(area))
            place(p, mayMove = true)
            put(it, p)
        }
        d.paused = false
        d.count = steps
        word()
    }

    /** Below the dot, or above it when there is no room. The finger goes through it. */
    private fun word() {
        val at = dot?.let { shown[it] } ?: return
        val w = word ?: paper.text(14f, 18f, bold = true, color = paper.ink.onWatches).also {
            word = it
            it.setText(R.string.watching)
            it.setBackgroundColor(paper.ink.watches)
            it.setPadding(paper.px(6f), paper.px(2f), paper.px(6f), paper.px(2f))
            // TalkBack hears it from the frame already.
            it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        w.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val p = shown[w] ?: fromCorner(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, LayoutParams.FLAG_NOT_TOUCHABLE)
        val area = area()
        val size = paper.px(DotView.SIZE)
        val air = paper.px(2f)
        val old = p.x to p.y
        p.x = (at.x + (size - w.measuredWidth) / 2).coerceIn(area.left, maxOf(area.left, area.right - w.measuredWidth))
        val below = at.y + size + air
        p.y = if (below + w.measuredHeight <= minOf(area.bottom, keyboard ?: area.bottom)) below else at.y - air - w.measuredHeight
        if (w !in shown) {
            put(w, p)
        } else if (p.x to p.y != old) {
            move(w)
        }
    }

    /** The frame is gone, and a word says why. Otherwise somebody goes on showing, and nothing is remembered. */
    fun paused(steps: Int, text: String, goOn: Answer) {
        frame(FrameView.Kind.NONE)
        take(word)
        word = null
        // Nobody looks any more, so nobody would say when it goes away.
        keyboard = null
        wanted = emptyList()
        dot?.paused = true
        dot?.count = steps
        val s = strip ?: BarView(paper, null, works = false).also {
            strip = it
            put(it, across(top = true))
        }
        s.say(text, listOf(goOn))
        uncover(s)
    }

    /** "Done" is only behind the dot, so the strip must not hide it. */
    private fun uncover(strip: View) {
        val d = dot ?: return
        val p = shown[d] ?: return
        val area = area()
        strip.measure(View.MeasureSpec.makeMeasureSpec(area.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        val free = minOf(area.top + strip.measuredHeight, lowest(area))
        if (p.y >= free) return
        p.y = free
        move(d)
    }

    fun unpause() {
        take(strip)
        strip = null
    }

    private fun drag(dx: Float, dy: Float) {
        val d = dot ?: return
        val p = shown[d] ?: return
        val area = area()
        p.x = (p.x + dx.toInt()).coerceIn(area.left, area.right - d.width)
        p.y = (p.y + dy.toInt()).coerceIn(area.top, lowest(area))
        move(d)
        // Where he puts it, it stays until the page is another one.
        mayMove = false
        if (word != null) word()
    }

    /** The lowest place for the dot: the end of the screen, or a little above the keyboard. */
    private fun lowest(area: Box): Int {
        val end = area.bottom - paper.px(DotView.SIZE)
        return maxOf(area.top, minOf(end, keyboard?.let { it - paper.px(DotView.SIZE + 8f) } ?: end))
    }

    /** What lies on the page below. Moves nothing. */
    internal fun below(wanted: List<Wanted>, keyboardTop: Int?) {
        if (dot?.paused == true) return
        this.wanted = wanted
        if (keyboardTop != keyboard) mayMove = true
        keyboard = keyboardTop
    }

    /** Whatever changes on the page now, the user did it. So the dot may go out of the way once more. */
    fun newPage() {
        mayMove = true
    }

    /**
     * The dot never covers the keyboard, and nothing that can be pressed as long as there is another place. Nothing moves
     * while a finger is on it, or while its choices are open.
     */
    fun keepAbove(keyboardTop: Int?) {
        below(wanted, keyboardTop)
        val d = dot ?: return
        val p = shown[d] ?: return
        if (d.paused || d.isHeld || sheet != null) return
        if (place(p, mayMove)) {
            mayMove = false
            move(d)
        }
        if (word != null) word()
    }

    /** @return true when it has another place now. */
    private fun place(p: LayoutParams, mayMove: Boolean): Boolean {
        val area = area()
        val size = paper.px(DotView.SIZE)
        val x = p.x.coerceIn(area.left, area.right - size)
        val y = p.y.coerceIn(area.top, lowest(area))
        val at = Box(x, y, x + size, y + size)
        val hasTo = x != p.x || y != p.y
        val room = Box(area.left, area.top, area.right, lowest(area) + size)
        val to = if (mayMove || hasTo) DotPlace.of(at, room, wanted, edge = paper.px(EDGE), air = paper.px(8f)) else at
        if (to == at && !hasTo) return false
        p.x = to.left
        p.y = to.top
        return true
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
            barAt = null
            put(it, across(top = true))
        }
        b.say(text, answers, aloud)
        b.share = share
        // The phone may have been turned, and then the bars of the system are as high as they are there.
        shown[b]?.let { p ->
            val old = p.y
            barAt?.let { at(p, it) } ?: edge(p, barOnTop)
            if (p.y != old) move(b)
        }
    }

    fun noFrame() = frame(FrameView.Kind.NONE)

    /** The ring, and the bar on the side that is farther away. */
    fun ring(box: Box, millis: Long) {
        keepFree(box)
        frame?.ring(box, millis)
    }

    fun ringToType(box: Box?) {
        typing(box)
        box?.let { frame?.ring(it, 0) }
    }

    /**
     * He has to type now, so the bar is at the top. When the field is there, it goes below it, but never onto the keys and,
     * if there is room, not onto a button either. Comes again whenever the page was read.
     */
    internal fun typing(field: Box?, wanted: List<Wanted> = emptyList(), keyboardTop: Int? = null) {
        val b = bar ?: return
        val p = shown[b] ?: return
        if (b.isHeld) return
        val area = area()
        val room = Box(area.left, area.top, area.right, maxOf(area.top + 1, minOf(area.bottom, keyboardTop ?: area.bottom)))
        val high = height(b, area)
        val must = listOfNotNull(field)
        // Without any room it still leaves the keys alone. What he writes can also be read there.
        val y = DotPlace.across(high, room, must, wanted, topFirst = true) ?: maxOf(room.top, room.bottom - high)
        if (y == (barAt ?: if (barOnTop) area.top else area.bottom - high)) return
        barOnTop = y == area.top
        barAt = y.takeIf { !barOnTop && y + high != area.bottom }
        if (barAt == null) edge(p, barOnTop) else at(p, y)
        move(b)
    }

    /** How high it will be on this phone, before it is on the screen. */
    private fun height(view: View, area: Box): Int {
        val most = View.MeasureSpec.makeMeasureSpec(area.height, View.MeasureSpec.AT_MOST)
        view.measure(View.MeasureSpec.makeMeasureSpec(area.width, View.MeasureSpec.EXACTLY), most)
        return view.measuredHeight
    }

    /** Moves the bar to the other edge when it lies near this place. Returns true when it had to move. */
    fun keepFree(box: Box): Boolean {
        val area = area()
        return bar(top = box.centerY > area.top + area.height / 2)
    }

    private fun bar(top: Boolean): Boolean {
        val b = bar ?: return false
        if (b.isHeld || top == barOnTop && barAt == null) return false
        barOnTop = top
        barAt = null
        shown[b]?.let { edge(it, top) }
        move(b)
        return true
    }

    fun clean() {
        frame?.clean()
    }

    // ---- Questions --------------------------------------------------------------------------------------------------

    /**
     * A question at the bottom, or wherever it doesn't cover what it is about. He can move it with his finger, too.
     * @param about these get numbers. [near] has to be seen as well, but gets none.
     * @param onPage the answer is a press on the page, so as much as possible of that has to stay free.
     * @param types he has to write something, so the keyboard stays free as well.
     */
    fun ask(
        text: String,
        answers: List<Answer>,
        about: List<Box> = emptyList(),
        watches: Boolean = false,
        quiet: Boolean = false,
        near: List<Box> = emptyList(),
        onPage: Boolean = false,
        types: Boolean = false,
    ) {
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
        unpause()
        val area = area()
        // Pressing the dot again closes its choices.
        val his = dot?.let { shown[it] }?.let { Box(it.x, it.y, it.x + it.width, it.y + it.height) }
        val end = keyboard?.takeIf { types && it > area.top } ?: area.bottom
        val room = Box(area.left, area.top, area.right, minOf(end, area.bottom))
        val s = SheetView(paper, text, answers, ::pull, ::toEnd)
        s.most = area.height
        sheet = s
        val high = height(s, area)
        val page = if (onPage) wanted else emptyList()
        val y = DotPlace.across(high, room, about + near + listOfNotNull(his), page, topFirst = false)
            ?: DotPlace.across(high, room, about + near, page, topFirst = false)
            ?: maxOf(room.top, room.bottom - high)
        Link.asks(true)
        put(s, across(top = y == area.top).also { if (y != area.top && y + high != area.bottom) at(it, y) })
    }

    /** His finger pulls the question away from what he wants to see. */
    private fun pull(dy: Float) {
        val s = sheet ?: return
        val p = shown[s] ?: return
        val area = area()
        at(p, (top(p, s.height, area) + dy.toInt()).coerceIn(area.top, maxOf(area.top, area.bottom - s.height)))
        move(s)
    }

    /** The same for TalkBack. */
    private fun toEnd(top: Boolean) {
        val s = sheet ?: return
        shown[s]?.let { edge(it, top) }
        move(s)
    }

    fun unask() {
        Link.asks(false)
        take(sheet)
        sheet = null
        frame?.clean()
    }

    /** Some words nobody has to answer. The finger goes through them. */
    fun note(text: String) {
        unnote()
        note = SheetView(paper, text, emptyList()).also {
            put(it, across(top = true, LayoutParams.FLAG_NOT_TOUCHABLE))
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
        for (v in listOf(note, word, dot, bar, sheet)) {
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
        shown.keys.toList().asReversed().forEach(::take)
        frame = null
        dot = null
        word = null
        keyboard = null
        wanted = emptyList()
        mayMove = true
        bar = null
        strip = null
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

    /** A window from side to side, at the top or at the bottom, but not on the bars of the system. */
    private fun across(top: Boolean, flags: Int = 0) =
        window(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, flags, whole = byHand).also { edge(it, top) }

    private fun edge(p: LayoutParams, top: Boolean) {
        p.gravity = if (top) Gravity.TOP else Gravity.BOTTOM
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            p.y = 0
            return
        }
        val whole = windows.maximumWindowMetrics.bounds
        val area = area()
        p.y = if (top) area.top - whole.top else whole.bottom - area.bottom
    }

    /** At any height, counted from the corner of the screen. */
    private fun at(p: LayoutParams, y: Int) {
        p.gravity = Gravity.TOP
        p.y = y - if (byHand) windows.maximumWindowMetrics.bounds.top else area().top
    }

    /** Where such a window begins. */
    private fun top(p: LayoutParams, height: Int, area: Box): Int = when {
        p.gravity == Gravity.BOTTOM -> area.bottom - height
        byHand -> windows.maximumWindowMetrics.bounds.top + p.y
        else -> area.top + p.y
    }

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
        /** Between the dot and the side of the screen, in dp. */
        const val EDGE = 12f
    }
}
