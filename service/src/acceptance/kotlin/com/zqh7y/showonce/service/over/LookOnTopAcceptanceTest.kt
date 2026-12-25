package com.zqh7y.showonce.service.over

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.TextView
import com.google.common.truth.Expect
import com.zqh7y.showonce.pen.Dot
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.pen.TaskPicture
import com.zqh7y.showonce.service.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/**
 * What lies on top of other apps, on a small phone, in both languages, with the text of the phone at 100% and at 200%.
 * What was asked for: "Text up to 200% without cut words or hidden choices", "a choice is a word with a thin black pen
 * line around it, like someone circled it on paper", "a yellow bar with the line, 3 of 6 and Stop".
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26, 36], qualifiers = "w360dp-h640dp-xhdpi")
class LookOnTopAcceptanceTest {
    @get:Rule
    val expect: Expect = Expect.create()

    private class Phone(val language: String, val scale: Float, val paper: Paper) {
        val words: Context get() = paper.context
        override fun toString() = "$language, text at ${(scale * 100).toInt()}%"
    }

    private fun phone(language: String, scale: Float): Phone {
        val app = RuntimeEnvironment.getApplication()
        val how = Configuration(app.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language))
            fontScale = scale
        }
        return Phone(language, scale, Paper(app.createConfigurationContext(how), Ink.LIGHT))
    }

    private val phones get() = listOf("en", "ru").flatMap { l -> listOf(1f, 2f).map { phone(l, it) } }

    /** 28 letters are the most a name gets in "What did you press?". */
    private fun longName(p: Phone) = if (p.language == "ru") "Заказы и доставка на сегодня" else "Orders and delivery tomorrow"

    /** Like a window does it: a choice is as wide as it needs, the bar and the sheet are as wide as the screen ([whole]). */
    private fun lay(p: Phone, v: View, width: Float, high: Float, whole: Boolean = true): View {
        val wide = if (whole) MeasureSpec.EXACTLY else MeasureSpec.AT_MOST
        v.measure(MeasureSpec.makeMeasureSpec(p.paper.px(width), wide), MeasureSpec.makeMeasureSpec(p.paper.px(high), MeasureSpec.AT_MOST))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        return v
    }

    private fun all(v: View): List<View> = if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else listOf(v)

    // ---- 4.5: a line around the word, not through it ----------------------------------------------------------------

    /** Buttons can be called like this. "What did you press?" shows such names with a line around them. */
    private val names = mapOf(
        "en" to listOf("Show something new", "Do it in my real apps", "Show this step again", "Send the report", "Start the shift now"),
        "ru" to listOf("Показать шаг 3 заново", "Буду нажимать я", "Написать «Уже еду»", "Отправить отчёт", "Включить раздачу интернета"),
    )

    /** Counts the places where the line and a letter lie on each other. */
    private fun cut(p: Phone, word: String): Int {
        val v = ChoiceView(p.paper, word, acts = false) {}
        lay(p, v, 320f, ROOM, whole = false)
        val letters = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        Canvas(letters).let {
            it.translate(v.totalPaddingLeft.toFloat(), v.totalPaddingTop.toFloat())
            v.layout.draw(it)
        }
        val line = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.setTextColor(Color.TRANSPARENT)
        v.draw(Canvas(line))
        var letterDots = 0
        var lineDots = 0
        var both = 0
        for (y in 0 until v.height) {
            for (x in 0 until v.width) {
                val a = Color.alpha(letters.getPixel(x, y)) > 128
                val b = Color.alpha(line.getPixel(x, y)) > 128
                if (a) letterDots++
                if (b) lineDots++
                if (a && b) both++
            }
        }
        check(letterDots > 100 && lineDots > 100) { "Nothing was drawn for $word" }
        return both
    }

    @Test
    fun `the pen line goes around the word and never through its letters`() {
        for (p in phones) {
            val words = listOf(
                R.string.choice_done, R.string.choice_undo, R.string.choice_pause, R.string.choice_cancel, R.string.choice_go_on, R.string.choice_other,
                R.string.choice_stop, R.string.choice_none, R.string.choice_yes, R.string.choice_no, R.string.choice_replace, R.string.choice_leave,
                R.string.choice_now, R.string.choice_not_today, R.string.choice_run,
            ).map(p.words::getString)
            for (w in words + names.getValue(p.language) + longName(p)) expect.withMessage("$p: dots of “$w” under the line").that(cut(p, w)).isEqualTo(0)
        }
    }

    // ---- 4.11: no cut words, no hidden choices ----------------------------------------------------------------------

    private val picture = TaskPicture.through(listOf(Dot(0.2f, 0.3f), Dot(0.7f, 0.4f), Dot(0.4f, 0.8f)))

    private fun bar(p: Phone, text: String, choices: List<Int>) =
        BarView(p.paper, picture).also { b -> b.say(text, choices.map { Answer(p.words.getString(it)) {} }) }

    /** The places where a line ends in the middle of a word. */
    private fun broken(v: View): List<String> = all(v).filterIsInstance<TextView>().flatMap { t ->
        (0 until t.layout.lineCount - 1).mapNotNull { i ->
            val end = t.layout.getLineEnd(i)
            if (t.text[end - 1].isLetterOrDigit() && t.text[end].isLetterOrDigit()) t.text.substring(t.layout.getLineStart(i), end) else null
        }
    }

    @Test
    fun `the bar breaks no word in the middle`() {
        for (p in phones) {
            val name = if (p.language == "ru") "Утро" else "Morning"
            val said = listOf(
                p.words.getString(R.string.step_of, 12, 14) to listOf(R.string.choice_stop),
                p.words.getString(R.string.starts_in, name, 3) to listOf(R.string.choice_stop),
                p.words.getString(R.string.slow) to listOf(R.string.choice_stop),
                p.words.getString(R.string.touched) to listOf(R.string.choice_go_on, R.string.choice_stop),
                p.words.getString(R.string.your_password) to listOf(R.string.choice_go_on, R.string.choice_stop),
                p.words.getString(R.string.your_enter) to listOf(R.string.choice_go_on, R.string.choice_stop),
            )
            for ((text, choices) in said) {
                val b = lay(p, bar(p, text, choices), 360f, ROOM)
                expect.withMessage("$p: lines of “$text” that end inside a word").that(broken(b)).isEmpty()
            }
        }
    }

    /** Every choice must be on the screen, as a whole. */
    private fun hidden(p: Phone, v: View): List<String> {
        lay(p, v, 360f, ROOM)
        return all(v).filterIsInstance<ChoiceView>().filter { c ->
            var top = 0
            var at: View = c
            while (at !== v) {
                top += at.top
                at = at.parent as View
            }
            c.height < p.paper.px(48f) || c.height < c.layout.height || top + c.height > v.height
        }.map { it.text.toString() }
    }

    @Test
    fun `stop stays on the screen, also when the user has to type a long text himself`() {
        val texts = mapOf(
            "en" to "Good morning, I’m online. Please send me the orders in the centre first, my car is parked at the station until two o’clock. " +
                "After that I drive to the harbour, and in the evening I’m back at the old bridge.",
            "ru" to "Доброе утро, я на линии. Сначала присылайте, пожалуйста, заказы в центре, машина до двух часов стоит у вокзала. " +
                "Потом я еду в порт, а вечером возвращаюсь к старому мосту и работаю там до десяти.",
        )
        for (p in phones) {
            val b = bar(p, p.words.getString(R.string.your_text, texts.getValue(p.language)), listOf(R.string.choice_go_on, R.string.choice_stop))
            expect.withMessage("$p: choices that can’t be seen").that(hidden(p, b)).isEmpty()
        }
    }

    @Test
    fun `every answer to what did you press is on the screen`() {
        for (p in phones) {
            val answers = List(4) { longName(p) } + p.words.getString(R.string.choice_other)
            val sheet = SheetView(p.paper, p.words.getString(R.string.what_pressed), answers.map { Answer(it) {} })
            expect.withMessage("$p: choices that can’t be seen").that(hidden(p, sheet)).isEmpty()
        }
    }

    private companion object {
        /** What is left of the height of a small phone between the status bar and three buttons at the bottom, in dp. */
        const val ROOM = 640f - 24f - 48f
    }
}
