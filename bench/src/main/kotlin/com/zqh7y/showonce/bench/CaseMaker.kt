package com.zqh7y.showonce.bench

import com.zqh7y.showonce.bench.pages.Change
import com.zqh7y.showonce.bench.pages.Changes
import com.zqh7y.showonce.bench.pages.Changes.switch
import com.zqh7y.showonce.bench.pages.Draw
import com.zqh7y.showonce.bench.pages.Drawn
import com.zqh7y.showonce.bench.pages.Effect
import com.zqh7y.showonce.bench.pages.El
import com.zqh7y.showonce.bench.pages.Fresh
import com.zqh7y.showonce.bench.pages.Lang
import com.zqh7y.showonce.bench.pages.Page
import com.zqh7y.showonce.bench.pages.Template
import com.zqh7y.showonce.bench.pages.Templates
import com.zqh7y.showonce.bench.pages.Third
import com.zqh7y.showonce.bench.pages.Toolkit
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.Today
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import java.time.LocalDate
import kotlin.math.abs
import kotlin.random.Random

/**
 * Makes the cases: a page, a button, one to three changes. The page types are split once, by name: with 70% of them the
 * numbers of the brain are tuned, the other 30% are the holdout. The brain never saw a page type of the holdout.
 * The holdout was opened to find mistakes, so [freshPages] were written afterwards, by somebody who didn't know the brain.
 */
object CaseMaker {
    internal val hash = WordHash("bench")
    private val context = ShowContext(ownPackage = "com.zqh7y.showonce", launchers = setOf("com.home"), today = LocalDate.of(2026, 12, 25))

    private fun isHoldout(t: Template): Boolean =
        Templates.all.map { it.name }.sortedBy { Random(it.hashCode() + SPLIT).nextInt() }.indexOf(t.name) < Templates.all.size * 3 / 10

    val holdoutPages: List<Template> by lazy { Templates.all.filter(::isHoldout) }
    val tuningPages: List<Template> by lazy { Templates.all - holdoutPages.toSet() }
    val freshPages: List<Template> get() = Fresh.all

    /** The third set, by somebody who knows neither the brain nor a result of it, after the mistakes in the other two had been repaired. */
    val thirdPages: List<Template> get() = Third.all

    fun cases(templates: List<Template>, pagesPerTemplate: Int, casesPerPage: Int): List<Case> = templates.flatMap { t ->
        (0 until pagesPerTemplate).flatMap { n -> page(t, n, casesPerPage) }
    }

    private fun page(t: Template, number: Int, cases: Int): List<Case> {
        val r = Random(t.name.hashCode() * 31L + number)
        val page = make(t, number, r)
        val shown = Draw(page).draw()
        val targets = targets(page, shown)
        if (targets.isEmpty()) return emptyList()
        // First every change once, alone. Then two and three at a time.
        val out = ArrayList<Case>()
        var tries = 0
        while (out.size < cases && tries++ < cases * 6) {
            val target = targets.random(r)
            val count = if (out.size < cases / 2) 1 else r.nextInt(1, 4)
            val start = if (out.size < cases / 2) (number * cases / 2 + out.size + tries) % Changes.all.size else r.nextInt(Changes.all.size)
            val changes = listOf(Changes.all[start]) + Changes.all.shuffled(r).take(count - 1)
            make(t.name, page, shown, target, changes.distinctBy { it.name }, r)?.let(out::add)
        }
        return out
    }

    /** Page number [number] of this type: another language, another toolkit. */
    internal fun make(t: Template, number: Int, r: Random): Page = t.make(r).apply {
        lang = Lang.entries[number % Lang.entries.size]
        if (toolkit == Toolkit.CLASSIC) {
            toolkit = listOf(Toolkit.CLASSIC, Toolkit.CLASSIC, Toolkit.CLASSIC, Toolkit.COMPOSE, Toolkit.COMPOSE, Toolkit.FLUTTER)[(number / 3) % 6]
        }
    }

    /** What can be pressed there and is seen as a whole. */
    internal fun targets(page: Page, drawn: Drawn): List<String> =
        page.root.all().mapNotNull { it.secret }.filter { drawn.nodes(it).isNotEmpty() && !drawn.isCut(it) }.toList()

    private fun make(name: String, page: Page, shown: Drawn, target: String, changes: List<Change>, r: Random): Case? {
        val pressed = shown.nodes(target).minBy { it }
        val after = after(page, target)
        val step = step(shown.screen, pressed, after?.let { Draw(it).draw().screen }, r) ?: return null

        val now = page.copy()
        if (r.nextBoolean()) Changes.drift(now, r)
        val element = now.root.find(target) ?: return null
        val switch = element.switch()
        val wanted = step.values.switchOn
        if (switch != null && wanted != null) switch.on = if (changes.any { it.name == ALREADY }) wanted else !wanted
        var effect = Effect.THERE
        val done = ArrayList<String>()
        for (c in changes) {
            // After the target is gone there is nothing left to change about it.
            if (effect == Effect.GONE) break
            val e = c.apply(now, target, r) ?: continue
            done += c.name
            if (e != Effect.THERE) effect = e
        }
        if (done.isEmpty()) return null
        if (ALREADY in done && wanted == null) return null
        // The button is gone and another one with the same name stands there. Without ids nobody could tell, not even a person.
        val nameless = now.root.all().none { it.id != null && it.id != El.GRID_LINE } || now.toolkit != Toolkit.CLASSIC && now.toolkit != Toolkit.WEB
        if (effect == Effect.GONE && "same thing twice" in done && (nameless || "id changed" in done)) return null
        // Four times "Accept", and the names next to them are gone: nobody could tell which one.
        val mine = page.root.find(target)
        val hasTwin = page.root.all().count { it.press && it.id == mine?.id && it.word === mine?.word && it.desc === mine?.desc } > 1
        if (hasTwin && effect == Effect.THERE && "other neighbours" in done) return null
        val drawn = Draw(now).draw()
        if (effect != Effect.GONE && drawn.nodes(target).isNotEmpty() && drawn.isCut(target)) return null
        // Of two people called the same only one is on the screen. Nobody could know that there is another one further down.
        if ("same name twice" in done && listOf(target, "twin of $target").count { drawn.nodes(it).isNotEmpty() } == 1) return null
        val truth = truth(now, drawn, step, target, effect)
        val title = "$name / $target / ${page.lang} ${page.toolkit}"
        return Case(done.joinToString(" + "), title, shown.screen, pressed, null, drawn.screen, truth, step.kind, step.values, step, Today(context.today))
    }

    /** What the page looks like right after the press, for buttons that say something else then. */
    internal fun after(page: Page, target: String): Page? {
        val p = page.copy()
        val e = p.root.find(target) ?: return null
        val word = e.word?.after ?: e.desc?.after
        val switch = e.switch()
        when {
            word != null -> if (e.word != null) e.word = word else e.desc = word
            switch != null -> switch.on = !switch.on
            else -> return null
        }
        return p
    }

    /** Nobody presses a star where a round button lies on top of it. He presses the part he sees. */
    private fun free(shown: Screen, pressed: Int): Pair<Int, Int> {
        val box = shown.nodes[pressed].box
        val over = shown.nodes.indices.filter { shown.nodes[it].clickable && it > pressed && !shown.isAbove(it, pressed) && !shown.isAbove(pressed, it) }
        val steps = (1..39).sortedBy { abs(it - 20) }
        val places = steps.flatMap { a -> steps.map { b -> a to b } }.sortedBy { (a, b) -> maxOf(abs(a - 20), abs(b - 20)) }
            .map { (a, b) -> box.left + box.width * a / 40 to box.top + box.height * b / 40 }
        return places.firstOrNull { (x, y) -> over.none { shown.nodes[it].box.contains(x, y) } } ?: (box.centerX to box.centerY)
    }

    /** Goes the same way as on the phone: a touch on the button, in the middle if nothing lies there, and the step maker decides what it was. */
    internal fun step(shown: Screen, pressed: Int, after: Screen?, r: Random): Step? {
        val (x, y) = free(shown, pressed)
        val trace = listOf(
            RawScreen(0, shown),
            RawTouch(1_000, TouchKind.TAP, x, y),
            RawScreen(1_600, after ?: shown),
        )
        val step = StepMaker.makeSteps(trace, context, hash).lastOrNull { it.kind != StepKind.OPEN_APP } ?: return null
        val first = step.kind == StepKind.PICK_IN_LIST && step.mark?.row?.position == 0
        return if (first && r.nextInt(3) == 0) step.copy(values = step.values.copy(byPosition = true)) else step
    }

    private fun truth(page: Page, drawn: Drawn, step: Step, target: String, effect: Effect): Truth {
        if (target.startsWith("pay")) return Truth.DontPress
        if (step.values.byPosition) {
            if (page.loading || page.popup != null) return Truth.DontPress
            val kind = target.substringBefore(' ')
            val rows = page.root.all().firstOrNull { it.role.holdsRows }?.kids?.flatMap { if (it.id == El.GRID_LINE) it.kids else listOf(it) }.orEmpty()
            val first = rows.firstOrNull { k ->
                !k.foreign &&
                    k.secret?.let { it == kind || it.startsWith("$kind ") || it.startsWith("new ") || it.startsWith("twin of ") } == true
            }
            return if (first?.enabled == true) seen(page, drawn, first.secret) else Truth.DontPress
        }
        return when (effect) {
            Effect.DONE -> if (seen(page, drawn, target) is Truth.Press) Truth.Skip else Truth.DontPress
            Effect.GONE -> Truth.DontPress
            Effect.THERE -> seen(page, drawn, target)
        }
    }

    private fun seen(page: Page, drawn: Drawn, secret: String?): Truth {
        val nodes = secret?.let(drawn::nodes).orEmpty()
        val keyboard = drawn.screen.keyboard?.box
        val free = nodes.filter { keyboard == null || drawn.screen.nodes[it].box.centerY < keyboard.top }
        // Under the keyboard, scrolled away, or not on the page at all: scroll, close, wait. But don't press.
        return if (nodes.isEmpty() || free.size < nodes.size || page.loading) Truth.DontPress else Truth.Press(free.toSet())
    }

    private const val SPLIT = 7
    private const val ALREADY = "switch is already right"
}
