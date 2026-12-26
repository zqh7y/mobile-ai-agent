package com.zqh7y.showonce.service.over

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.pen.TaskPicture
import com.zqh7y.showonce.service.R
import kotlin.math.abs

/** The line of a task. What is done is black, the rest is pale. */
@SuppressLint("ViewConstructor")
internal class LineView(private val paper: Paper, private val picture: TaskPicture) : View(paper.context) {
    var share: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val done = paper.pen(paper.ink.onWorks, 1f)
    private val open = paper.pen(Ink.PALE_ON_WORKS, 1f)
    private val full = paper.fill(paper.ink.onWorks)
    private val path = Path()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val k = minOf(width / TaskPicture.WIDTH, height / TaskPicture.HEIGHT)
        val dx = (width - TaskPicture.WIDTH * k) / 2
        val dy = (height - TaskPicture.HEIGHT * k) / 2
        done.strokeWidth = TaskPicture.PEN * k * 1.15f
        open.strokeWidth = done.strokeWidth
        canvas.drawPath(picture.stroke.into(path, dx, dy, k), open)
        if (share > 0f) canvas.drawPath(picture.stroke.part(share).into(path, dx, dy, k), done)
        canvas.drawCircle(picture.end.x * k + dx, picture.end.y * k + dy, TaskPicture.POINT * k, if (share >= 1f) full else paper.fill(Ink.PALE_ON_WORKS))
        canvas.drawCircle(picture.start.x * k + dx, picture.start.y * k + dy, TaskPicture.RING * k, paper.fill(paper.ink.works))
        canvas.drawCircle(picture.start.x * k + dx, picture.start.y * k + dy, TaskPicture.RING * k, done)
    }
}

/** A finger lies on the bar. Perhaps it is about to press "Stop", so nothing may be pressed until it is gone. */
interface Hand {
    fun down()

    /** @param chose false when it was next to the words, or when Android took the finger away. */
    fun up(chose: Boolean)
}

/**
 * The yellow bar during a run: the line, what happens, and the words to press.
 * @param works false when nothing is pressed. Yellow would be a lie, so it has the colour of the page.
 */
@SuppressLint("ViewConstructor")
internal class BarView(private val paper: Paper, picture: TaskPicture?, private val hand: Hand? = null, works: Boolean = true) : LinearLayout(paper.context) {
    private val pen = if (works) paper.ink.onWorks else paper.ink.ink
    private val edge = paper.fill(pen)
    private val line = picture?.let { LineView(paper, it) }
    private val words = paper.text(20f, 26f, bold = true, color = pen)
    private val scroller = Scroller(paper.context)
    private val choices = Flow(paper)
    private var answers = emptyList<Answer>()
    private var chose = false
    private var isLong: Boolean? = null

    /** Nobody wants to aim at something that jumps away. */
    var isHeld = false
        private set

    var share: Float
        get() = line?.share ?: 0f
        set(value) {
            line?.share = value
        }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(if (works) paper.ink.works else paper.ink.page)
        setPadding(paper.px(16f), paper.px(8f), paper.px(16f), paper.px(8f))
        if (line != null) addView(line, LayoutParams(paper.px(39f), paper.px(52f)).apply { marginEnd = paper.px(12f) })
        words.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        scroller.addView(words)
        addView(scroller, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = paper.px(12f) })
        addView(choices, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        setWillNotDraw(false)
    }

    /**
     * With two choices, a long text or a long word they go below each other, so that nothing is cut off.
     * @param aloud false when it is only a number that counts down, so that TalkBack doesn't say every single one.
     */
    fun say(text: String, answers: List<Answer>, aloud: Boolean = true) {
        words.accessibilityLiveRegion = if (aloud) ACCESSIBILITY_LIVE_REGION_POLITE else ACCESSIBILITY_LIVE_REGION_NONE
        if (words.text.toString() != text) scroller.scrollTo(0, 0)
        words.text = text
        // A choice stays where it is as long as it says the same. Otherwise a finger that is just pressing "Stop" loses it.
        if (answers.map { it.word } != this.answers.map { it.word }) {
            choices.removeAllViews()
            answers.forEachIndexed { i, a -> choices.addView(ChoiceView(paper, a.word, acts = false, color = pen) { pressed(i) }) }
        }
        this.answers = answers
        if (width > 0) arrange(width) else requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        arrange(MeasureSpec.getSize(widthMeasureSpec))
        scroller.most = if (isLong == true) roomForWords(MeasureSpec.getSize(widthMeasureSpec)) else Int.MAX_VALUE
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /** Next to each other, or below each other. While only a number counts down, nothing here changes, so "Stop" stays where it is. */
    private fun arrange(wide: Int) {
        val long = answers.size > 1 || words.text.length > LONG || !fits(wide)
        if (long == isLong) return
        isLong = long
        orientation = if (long) VERTICAL else HORIZONTAL
        gravity = if (long) Gravity.START else Gravity.CENTER_VERTICAL
        line?.visibility = if (long) GONE else VISIBLE
        scroller.layoutParams = if (long) {
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = paper.px(8f) }
        } else {
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = paper.px(12f) }
        }
    }

    /** The choices get their place first. The bar covers at most half of the screen, for he may have to type below it. */
    private fun roomForWords(wide: Int): Int {
        choices.measure(MeasureSpec.makeMeasureSpec(wide - paddingLeft - paddingRight, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED)
        val rest = resources.displayMetrics.heightPixels / 2 - paddingTop - paddingBottom - choices.measuredHeight - paper.px(8f)
        return maxOf(rest, words.lineHeight * 3 / 2)
    }

    /** Is there room for the longest word next to the choices? Android would break it in the middle. */
    private fun fits(wide: Int): Boolean {
        val gap = paper.px(12f)
        val inside = wide - paddingLeft - paddingRight
        choices.measure(MeasureSpec.makeMeasureSpec(inside, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED)
        val room = inside - choices.measuredWidth - gap - if (line != null) paper.px(39f) + gap else 0
        return words.text.split(' ', '\n').all { words.paint.measureText(it) < room }
    }

    private fun pressed(i: Int) {
        chose = true
        answers.getOrNull(i)?.pressed?.invoke()
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            isHeld = true
            chose = false
            hand?.down()
        }
        super.dispatchTouchEvent(e)
        // A word is pressed a moment after the finger is gone.
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) post(::letGo)
        return true
    }

    private fun letGo() {
        if (!isHeld) return
        isHeld = false
        hand?.up(chose)
    }

    /** Views that are taken away don't hear when the finger goes up. */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        letGo()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val thin = paper.dp(1f)
        canvas.drawRect(0f, 0f, width.toFloat(), thin, edge)
        canvas.drawRect(0f, height - thin, width.toFloat(), height.toFloat(), edge)
    }

    private companion object {
        const val LONG = 28
    }
}

/** A word that can be pressed, and what happens then. [acts]: the phone goes on pressing. */
class Answer(val word: String, val acts: Boolean = false, val pressed: () -> Unit)

/**
 * A page-coloured sheet with a question or a note. Every answer has to be on the screen. When big letters need more
 * room than there is, they get smaller, but never smaller than on a phone with usual letters. When that isn't enough either,
 * the last answer keeps its place at the bottom and the rest can be moved.
 */
@SuppressLint("ViewConstructor")
internal class SheetView(
    private val paper: Paper,
    text: String,
    answers: List<Answer>,
    /** So far his finger pulled it down. */
    private val dragged: ((Float) -> Unit)? = null,
    /** TalkBack wants it at the top, or at the bottom. */
    private val toEnd: (top: Boolean) -> Unit = {},
) : LinearLayout(paper.context) {
    private val edge = paper.fill(paper.ink.ink)
    private val words = paper.text(SIZE, LINE, bold = false, color = paper.ink.ink)
    private val choices = answers.map { ChoiceView(paper, it.word, it.acts, pressed = it.pressed) }
    private val flow = Flow(paper)
    private val page = LinearLayout(paper.context)
    private val scroller = Scroller(paper.context)
    private val last = Flow(paper)
    private val gap = paper.px(14f)

    /** Never higher than this, even if Android offers more. */
    var most = Int.MAX_VALUE
    private val slop = ViewConfiguration.get(paper.context).scaledTouchSlop
    private var fromY = 0f
    private var lastY = 0f
    private var pulls = false

    /** The finger came down on a word to press, or on a text that is too long and moves itself. */
    private var isTaken = false

    /** For which width and height everything has its size already. */
    private var fitted: Pair<Int, Int>? = null

    init {
        orientation = VERTICAL
        setBackgroundColor(paper.ink.page)
        setPadding(paper.px(20f), paper.px(18f), paper.px(20f), paper.px(18f))
        words.text = text
        words.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        page.orientation = VERTICAL
        page.addView(words, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        if (choices.isNotEmpty()) {
            choices.forEach(flow::addView)
            page.addView(flow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        }
        if (dragged != null) words.accessibilityDelegate = Mover()
        scroller.addView(page)
        addView(scroller, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        setWillNotDraw(false)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        var high = heightMeasureSpec
        if (MeasureSpec.getMode(high) != MeasureSpec.UNSPECIFIED) {
            if (MeasureSpec.getSize(high) > most) high = MeasureSpec.makeMeasureSpec(most, MeasureSpec.AT_MOST)
            val now = MeasureSpec.getSize(widthMeasureSpec) to MeasureSpec.getSize(high)
            if (now != fitted) {
                fitted = now
                fit(now.first - paddingLeft - paddingRight, now.second - paddingTop - paddingBottom)
            }
        }
        super.onMeasure(widthMeasureSpec, high)
    }

    // ---- Out of the way ---------------------------------------------------------------------------------------------

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            fromY = e.rawY
            lastY = e.rawY
            pulls = false
            isTaken = choices.any { it.isUnder(e) } || scroller.isUnder(e) && (scroller.canScrollVertically(1) || scroller.canScrollVertically(-1))
        }
        return super.dispatchTouchEvent(e)
    }

    private fun View.isUnder(e: MotionEvent): Boolean {
        val r = Rect(0, 0, width, height)
        this@SheetView.offsetDescendantRectToMyCoords(this, r)
        return r.contains(e.x.toInt(), e.y.toInt())
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        pull(e)
        return pulls
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        pull(e)
        return true
    }

    /** The window itself moves, so only the place on the screen counts. */
    private fun pull(e: MotionEvent) {
        if (e.actionMasked != MotionEvent.ACTION_MOVE || isTaken || dragged == null) return
        if (!pulls && abs(e.rawY - fromY) > slop) pulls = true
        if (!pulls) return
        dragged.invoke(e.rawY - lastY)
        lastY = e.rawY
    }

    /** What the finger does, for people who can't see where it lies. */
    private inner class Mover : AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.move_to_top, resources.getString(R.string.move_to_top)))
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.move_to_bottom, resources.getString(R.string.move_to_bottom)))
        }

        override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
            if (action != R.id.move_to_top && action != R.id.move_to_bottom) return super.performAccessibilityAction(host, action, args)
            toEnd(action == R.id.move_to_top)
            return true
        }
    }

    private fun fit(wide: Int, high: Int) {
        val smallest = 1 / resources.configuration.fontScale
        val part = generateSequence(1f) { it - 0.05f }.takeWhile { it == 1f || it >= smallest }.firstOrNull { heightAt(it, wide) <= high }
        if (part != null || choices.isEmpty()) return
        scale(1f)
        val stays = choices.last()
        if (stays.parent === flow) {
            flow.removeView(stays)
            last.addView(stays)
            addView(last, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        }
        last.measure(MeasureSpec.makeMeasureSpec(wide, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED)
        scroller.most = maxOf(high - last.measuredHeight - gap, words.lineHeight)
    }

    private fun scale(part: Float) {
        val like = paper.text(SIZE * part, LINE * part, bold = false, color = paper.ink.ink)
        words.setTextSize(TypedValue.COMPLEX_UNIT_PX, like.textSize)
        words.setLineSpacing(like.lineSpacingExtra, 1f)
        choices.forEach { it.scale(part) }
    }

    private fun heightAt(part: Float, wide: Int): Int {
        scale(part)
        page.measure(MeasureSpec.makeMeasureSpec(wide, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED)
        return page.measuredHeight
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val thin = paper.dp(1.5f)
        canvas.drawRect(0f, 0f, width.toFloat(), thin, edge)
        canvas.drawRect(0f, height - thin, width.toFloat(), height.toFloat(), edge)
    }

    private companion object {
        const val SIZE = 22f
        const val LINE = 30f
    }
}
