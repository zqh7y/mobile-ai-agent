package com.zqh7y.showonce.service.over

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Path
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.pen.TaskPicture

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

/** The yellow bar during a run: the line, what happens, and the words to press. */
@SuppressLint("ViewConstructor")
internal class BarView(private val paper: Paper, picture: TaskPicture?, private val hand: Hand? = null) : LinearLayout(paper.context) {
    private val edge = paper.fill(paper.ink.onWorks)
    private val line = picture?.let { LineView(paper, it) }
    private val words = paper.text(20f, 26f, bold = true, color = paper.ink.onWorks)
    private val choices = Flow(paper)
    private var answers = emptyList<Answer>()
    private var chose = false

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
        setBackgroundColor(paper.ink.works)
        setPadding(paper.px(16f), paper.px(8f), paper.px(16f), paper.px(8f))
        if (line != null) addView(line, LayoutParams(paper.px(39f), paper.px(52f)).apply { marginEnd = paper.px(12f) })
        words.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        addView(words, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = paper.px(12f) })
        addView(choices, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        setWillNotDraw(false)
    }

    /**
     * With two choices or a long text the words go below each other, so that nothing is cut off.
     * @param aloud false when it is only a number that counts down, so that TalkBack doesn't say every single one.
     */
    fun say(text: String, answers: List<Answer>, aloud: Boolean = true) {
        words.accessibilityLiveRegion = if (aloud) ACCESSIBILITY_LIVE_REGION_POLITE else ACCESSIBILITY_LIVE_REGION_NONE
        words.text = text
        // A choice stays where it is as long as it says the same. Otherwise a finger that is just pressing "Stop" loses it.
        if (answers.map { it.word } != this.answers.map { it.word }) {
            choices.removeAllViews()
            answers.forEachIndexed { i, a -> choices.addView(ChoiceView(paper, a.word, acts = false, color = paper.ink.onWorks) { pressed(i) }) }
        }
        this.answers = answers
        val long = answers.size > 1 || text.length > LONG
        orientation = if (long) VERTICAL else HORIZONTAL
        gravity = if (long) Gravity.START else Gravity.CENTER_VERTICAL
        line?.visibility = if (long) GONE else VISIBLE
        words.layoutParams = if (long) {
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = paper.px(8f) }
        } else {
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = paper.px(12f) }
        }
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

/** A page-coloured sheet with a question or a note. */
@SuppressLint("ViewConstructor")
internal class SheetView(private val paper: Paper, text: String, answers: List<Answer>) : LinearLayout(paper.context) {
    private val edge = paper.fill(paper.ink.ink)

    init {
        orientation = VERTICAL
        setBackgroundColor(paper.ink.page)
        setPadding(paper.px(20f), paper.px(18f), paper.px(20f), paper.px(18f))
        val words = paper.text(22f, 30f, bold = false, color = paper.ink.ink)
        words.text = text
        words.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        addView(words, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        if (answers.isNotEmpty()) {
            val flow = Flow(paper)
            for (a in answers) flow.addView(ChoiceView(paper, a.word, a.acts, pressed = a.pressed))
            addView(flow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = paper.px(14f) })
        }
        setWillNotDraw(false)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val thin = paper.dp(1.5f)
        canvas.drawRect(0f, 0f, width.toFloat(), thin, edge)
        canvas.drawRect(0f, height - thin, width.toFloat(), height.toFloat(), edge)
    }
}
