package com.zqh7y.showonce.service.over

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.google.common.truth.Expect
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.TestService
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/**
 * What lies on top of other apps, on a small phone, in both languages, with the text of the phone at 100% and at 200%.
 * What was asked for: "Text up to 200% without cut words or hidden choices" and "Stop" in everything a run says.
 *
 * The dot, the bar and the sheet are one bubble now, so all of this is asked of the bubble. The pen line around a word went
 * with them: a choice is a white pill, and a filled pill has no line that could go through a letter. What stays of that
 * promise is that every word can be read on what lies behind it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26, 36], qualifiers = "w360dp-h640dp-xhdpi")
class LookOnTopAcceptanceTest {
    @get:Rule
    val expect: Expect = Expect.create()

    private val service = Robolectric.buildService(TestService::class.java).create().get()

    private inner class Phone(val language: String, val scale: Float) {
        val paper = Paper(
            RuntimeEnvironment.getApplication().let { app ->
                app.createConfigurationContext(
                    Configuration(app.resources.configuration).apply {
                        setLocale(Locale.forLanguageTag(language))
                        fontScale = scale
                    },
                )
            },
            Ink.LIGHT,
        )
        val overlays = Overlays(service, paper)
        val area: Box get() = overlays.area()
        val bubble: BubbleView get() = overlays.bubbles.single()

        fun say(id: Int, vararg with: Any): String = paper.context.getString(id, *with)
        fun answer(id: Int) = Answer(say(id)) {}

        /** Shows it like a phone does, and gives the bubble as it lies there. */
        fun look(show: Overlays.() -> Unit): BubbleView {
            overlays.clear()
            overlays.show()
            shadowOf(Looper.getMainLooper()).idle()
            return bubble.also {
                overlays.placeOf(it)
                it.layout(0, 0, it.measuredWidth, it.measuredHeight)
            }
        }

        override fun toString() = "$language, text at ${(scale * 100).toInt()}%"
    }

    private val phones get() = listOf("en", "ru").flatMap { l -> listOf(1f, 2f).map { Phone(l, it) } }

    /** 28 letters are the most a name gets in "What did you press?". */
    private fun longName(p: Phone) = if (p.language == "ru") "Заказы и доставка на сегодня" else "Orders and delivery tomorrow"

    /** Everything the bubble says in a run. */
    private fun run(p: Phone): Map<String, Overlays.() -> Unit> {
        val name = if (p.language == "ru") "Утро" else "Morning"
        fun bar(text: String, vararg answers: Int, works: Boolean = true): Pair<String, Overlays.() -> Unit> =
            text to { bar(text, answers.map(p::answer), works) {} }

        fun ask(text: String, vararg answers: Int): Pair<String, Overlays.() -> Unit> = text to { ask(text, answers.map(p::answer), stop = {}) }
        return mapOf(
            "far" to { working(p.say(R.string.bubble_of, 12, 14), 0.8f) {} },
            "slow" to { working(p.say(R.string.slow), 0.8f) {} },
            bar(p.say(R.string.starts_in, name, 3)),
            bar(p.say(R.string.touched), R.string.choice_go_on, works = false),
            bar(p.say(R.string.your_password), R.string.choice_go_on),
            bar(p.say(R.string.your_enter), R.string.choice_go_on),
            bar(p.say(R.string.your_turn, longName(p))),
            ask(p.say(R.string.did_it_work, longName(p)), R.string.choice_yes, R.string.choice_no),
            ask(p.say(R.string.field_in_use), R.string.choice_replace, R.string.choice_leave),
            ask(p.say(R.string.where, longName(p)), R.string.choice_none),
        )
    }

    /** Everything it says while somebody shows, and when a planned time has come. */
    private fun rest(p: Phone): Map<String, Overlays.() -> Unit> = mapOf(
        "watching" to { watching(112, {}, {}, {}) },
        "paused" to { paused(112, {}, {}) },
        "menu" to {
            val all = listOf(R.string.choice_undo, R.string.bubble_again, R.string.choice_cancel, R.string.choice_go_on)
            ask(p.paper.context.resources.getQuantityString(R.plurals.so_far, 5, 5), all.map(p::answer), watches = true)
        },
        "planned" to { ask(p.say(R.string.its_time, longName(p)), listOf(p.answer(R.string.choice_run), p.answer(R.string.choice_not_today)), quiet = true) },
    )

    private fun words(v: View) = v.seen().filterIsInstance<TextView>().filter { it.text.isNotEmpty() }

    private fun buttons(v: View) = v.seen().filter { it.isClickable && it !is ViewGroup }

    private fun nameOf(v: View) = (v.contentDescription ?: (v as? TextView)?.text)?.toString().orEmpty()

    private fun placeIn(all: View, v: View): Box {
        var x = 0
        var y = 0
        var at = v
        while (at !== all) {
            x += at.left - (at.parent as View).scrollX
            y += at.top - (at.parent as View).scrollY
            at = at.parent as View
        }
        return Box(x, y, x + v.width, y + v.height)
    }

    // ---- 4.11: no cut words, no hidden choices ----------------------------------------------------------------------

    /** The places where a line ends in the middle of a word. */
    private fun broken(v: View): List<String> = words(v).flatMap { t ->
        (0 until t.layout.lineCount - 1).mapNotNull { i ->
            val end = t.layout.getLineEnd(i)
            if (t.text[end - 1].isLetterOrDigit() && t.text[end].isLetterOrDigit()) t.text.substring(t.layout.getLineStart(i), end) else null
        }
    }

    /** Words that need more room than they have. The long ones can be moved with a finger, so only that place has to be big enough. */
    private fun cut(v: View): List<String> = words(v).filter { t ->
        val l = t.layout
        val wide = (0 until l.lineCount).maxOf { l.getLineMax(it) }
        val high = (t.parent as? Scroller)?.height ?: t.height
        l.height > t.height - t.paddingTop - t.paddingBottom || wide > t.width - t.paddingLeft - t.paddingRight + 1 || high < l.getLineBottom(0)
    }.map { it.text.toString() }

    @Test
    fun `the bubble breaks no word in the middle and cuts none off`() {
        for (p in phones) {
            for ((what, show) in run(p) + rest(p)) {
                val b = p.look(show)
                expect.withMessage("$p: lines of “$what” that end inside a word").that(broken(b)).isEmpty()
                expect.withMessage("$p: words of “$what” that are cut off").that(cut(b)).isEmpty()
            }
        }
    }

    /** The narrowest phones, and others where everything was made bigger in the settings. */
    @Test
    @Config(sdk = [26, 36], qualifiers = "w320dp-h568dp-xhdpi")
    fun `the same on the narrowest screen`() = `the bubble breaks no word in the middle and cuts none off`()

    /** Every choice must be on the screen, as a whole, and big enough for a finger. */
    private fun hidden(p: Phone, b: BubbleView): List<String> {
        val least = p.paper.px(48f)
        val whole = Box(0, 0, b.width, minOf(b.height, p.area.height))
        return buttons(b).filter { c ->
            val at = placeIn(b, c)
            at.width < least || at.height < least || at.intersect(whole) != at || c is TextView && c.height < c.layout.height
        }.map(::nameOf)
    }

    @Test
    fun `stop is there in everything a run says, and everything to press is big enough`() {
        for (p in phones) {
            for ((what, show) in run(p)) {
                val b = p.look(show)
                expect.withMessage("$p: “$what” has Stop").that(b.button(p.say(R.string.choice_stop))).isNotNull()
                expect.withMessage("$p: “$what”, choices that can’t be seen or are too small").that(hidden(p, b)).isEmpty()
            }
            for ((what, show) in rest(p)) expect.withMessage("$p: “$what”, choices that can’t be seen or are too small").that(hidden(p, p.look(show))).isEmpty()
        }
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
            val b = p.look { bar(p.say(R.string.your_text, texts.getValue(p.language)), listOf(p.answer(R.string.choice_go_on)), works = true) {} }
            expect.withMessage("$p: choices that can’t be seen").that(hidden(p, b)).isEmpty()
            expect.withMessage("$p").that(buttons(b).map(::nameOf)).containsExactly(p.say(R.string.choice_stop), p.say(R.string.choice_go_on))
            // He has to read all of it, for he types it himself.
            expect.withMessage("$p: words that can’t be reached").that(cut(b)).isEmpty()
        }
    }

    @Test
    fun `every answer to what did you press is on the screen`() {
        for (p in phones) {
            val answers = List(4) { longName(p) } + p.say(R.string.choice_other)
            val b = p.look { ask(p.say(R.string.what_pressed), answers.map { Answer(it) {} }, watches = true) }
            expect.withMessage("$p").that(buttons(b).map(::nameOf)).containsExactlyElementsIn(answers)
            expect.withMessage("$p: choices that can’t be seen").that(hidden(p, b)).isEmpty()
        }
    }

    // ---- 4.8 and 4.11: readable, also without eyes ------------------------------------------------------------------

    private fun contrast(a: Int, b: Int): Double {
        val (x, y) = listOf(a, b).map { Color.luminance(it) + 0.05 }.sortedDescending()
        return x / y
    }

    private fun picture(b: View) = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888).also { b.draw(Canvas(it)) }

    /** How often each colour comes in this place, the most frequent one first. */
    private fun Bitmap.colours(at: Box): List<Int> =
        (at.top until at.bottom).flatMap { y -> (at.left until at.right).map { x -> getPixel(x, y) } }.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }.map { it.key }

    @Test
    fun `every word and every sign stands out from what lies behind it`() {
        for (p in phones) {
            for ((what, show) in run(p) + rest(p)) {
                val b = p.look(show)
                val drawn = picture(b)
                // The app below may have any colour, so nothing of it may shine through.
                expect.withMessage("$p: “$what” is solid").that(Color.alpha(drawn.getPixel(b.width / 2, b.height - p.paper.px(3f)))).isEqualTo(255)
                for (t in words(b)) {
                    val at = placeIn(b, t).intersect(placeIn(b, t.parent as View)) ?: continue
                    val heart = Box(at.left + t.paddingLeft, at.top + at.height / 4, at.right - t.paddingRight, at.bottom - at.height / 4)
                    expect.withMessage("$p: “${t.text}” on its background").that(contrast(t.currentTextColor, drawn.colours(heart).first())).isAtLeast(4.5)
                }
                for (s in buttons(b).filterIsInstance<SignView>()) {
                    val at = placeIn(b, s)
                    val r = p.paper.px(9f)
                    val heart = Box(at.centerX - r, at.centerY - r, at.centerX + r, at.centerY + r)
                    val (one, two) = drawn.colours(heart)
                    expect.withMessage("$p: the sign “${nameOf(s)}”").that(contrast(one, two)).isAtLeast(3.0)
                }
            }
        }
    }

    @Test
    fun `whoever only hears the screen finds a name on everything he can press`() {
        for (p in phones) {
            for ((what, show) in run(p) + rest(p)) {
                val b = p.look(show)
                val (told, silent) = buttons(b).partition { it.importantForAccessibility != View.IMPORTANT_FOR_ACCESSIBILITY_NO }
                expect.withMessage("$p: “$what”").that(told.map(::nameOf)).doesNotContain("")
                expect.withMessage("$p: “$what” says nothing twice").that(told.map(::nameOf)).containsNoDuplicates()
                // The slime may be silent only when it does the same as "Go on" next to it.
                if (silent.isNotEmpty()) expect.withMessage("$p: “$what”").that(b.button(p.say(R.string.choice_go_on))).isNotNull()
            }
        }
    }

    /** "Move to the top" and "Move to the bottom": what lies below a question can be reached without seeing it. */
    @Test
    fun `whoever only hears the screen can move a question away`() {
        val p = Phone("en", 1f)
        val b = p.look(run(p).values.last())
        val question = words(b).first { it.parent is Scroller }
        val top = p.overlays.placeOf(b).top
        question.performAccessibilityAction(R.id.move_to_bottom, null)
        expect.that(p.overlays.placeOf(b).bottom).isEqualTo(p.area.bottom)
        question.performAccessibilityAction(R.id.move_to_top, null)
        expect.that(p.overlays.placeOf(b).top).isAtMost(top)
    }
}
