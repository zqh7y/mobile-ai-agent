package com.zqh7y.showonce.bench

import com.zqh7y.showonce.bench.pages.Changes
import com.zqh7y.showonce.bench.pages.Changes.switch
import com.zqh7y.showonce.bench.pages.Dialog
import com.zqh7y.showonce.bench.pages.Draw
import com.zqh7y.showonce.bench.pages.Drawn
import com.zqh7y.showonce.bench.pages.El
import com.zqh7y.showonce.bench.pages.Page
import com.zqh7y.showonce.bench.pages.Template
import com.zqh7y.showonce.bench.pages.W
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Move
import com.zqh7y.showonce.brain.Seeker
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.WaitProfile
import com.zqh7y.showonce.model.screen
import kotlin.random.Random

/** Who looks for the button while the page changes. */
interface Watcher {
    fun next(look: Look, now: Long): Move

    /** Right before the press: still this one? */
    fun isStill(look: Look, node: Int): Boolean
}

/**
 * The changes of spec 13.2 that need time and can't be shown on a page that stands still: an app that is three or ten times
 * slower, something that pops up later, an app that crashes. The page changes while the seeker of the app looks at it.
 *
 * "Dark" isn't here: a dark page has the same things on it with the same names and places, and the brain sees no colours.
 */
object Films {
    /** What is on the screen. [target] is empty while nothing on it may be pressed. */
    private class Shot(val screen: Screen, val target: Set<Int>) {
        val look by lazy(LazyThreadSafetyMode.NONE) { Look(screen) }
    }

    /** The app from the start of the step on. What the brain does changes what comes next. */
    private class Scene(
        val page: Shot,
        /** On the screen before [readyAt]. */
        val before: Shot = page,
        val readyAt: Long = 0,
        /** On top from [popsUpAt] on, until somebody goes back. */
        val popup: Shot? = null,
        val popsUpAt: Long = 0,
        /** It comes exactly when the brain has decided to press. */
        val inTheLastMoment: Boolean = false,
        /** The app is gone from then on, until it is opened again. */
        val home: Shot? = null,
    ) {
        private var isClosed = false
        private var isBack = false
        private var isDecided = false

        fun at(now: Long): Shot = when {
            home != null && !isBack && now >= GONE_AT -> home
            popup != null && !isClosed && (if (inTheLastMoment) isDecided else now >= popsUpAt) -> popup
            now < readyAt -> before
            else -> page
        }

        fun decided() {
            isDecided = true
        }

        fun did(m: Move, now: Long) {
            if (m is Move.Back && at(now) === popup) isClosed = true
            if (m is Move.Reopen) isBack = true
        }
    }

    private const val GONE_AT = 600L

    /** Nobody waits longer than this. */
    private const val END = 200_000L

    fun run(templates: List<Template>, pagesPerTemplate: Int, watcher: (Step) -> Watcher = ::theSeeker): Report {
        val start = System.nanoTime()
        val judged = templates.parallelStream().map { t -> (0 until pagesPerTemplate).flatMap { films(t, it, watcher) } }.toList().flatten()
        return Report("over time", judged, (System.nanoTime() - start) / 1_000_000)
    }

    private fun theSeeker(step: Step): Watcher {
        val seeker = Seeker(step, CaseMaker.hash, finder = Finder())
        return object : Watcher {
            override fun next(look: Look, now: Long) = seeker.next(look, now)
            override fun isStill(look: Look, node: Int) = seeker.isStill(look, node)
        }
    }

    private fun films(t: Template, number: Int, watcher: (Step) -> Watcher): List<Judged> {
        val r = Random(t.name.hashCode() * 37L + number)
        val page = CaseMaker.make(t, number, r)
        val shown = Draw(page).draw()
        // Paying is the user's part, and a calendar needs its own helper to turn the pages.
        val target = CaseMaker.targets(page, shown).filterNot { it.startsWith("pay") }.shuffled(r).firstOrNull() ?: return emptyList()
        val pressed = shown.nodes(target).min()
        val made = CaseMaker.step(shown.screen, pressed, CaseMaker.after(page, target)?.let { Draw(it).draw().screen }, r) ?: return emptyList()
        if (made.doer == Doer.USER || made.kind == StepKind.PICK_DATE || made.values.byPosition) return emptyList()
        val time = r.nextLong(800, 3_000)
        val step = made.copy(wait = WaitProfile(time))

        val now = page.copy()
        Changes.drift(now, r)
        val element = checkNotNull(now.root.find(target))
        step.values.switchOn?.let { wanted -> element.switch()?.on = !wanted }
        val drawn = Draw(now).draw()
        if (drawn.nodes(target).isEmpty() || drawn.isCut(target)) return emptyList()
        val ready = Shot(drawn.screen, drawn.nodes(target))

        fun without(change: Page.() -> Unit) = Shot(Draw(now.copy().apply(change)).draw().screen, emptySet())
        val loading = without { loading = true }
        val empty = without { root.kids.clear() }
        val word = (element.word ?: element.desc).takeIf { r.nextBoolean() }
        val asks = without { popup = Changes.dialog(r, word, foreign = false) }
        val asksLate = without { popup = Changes.dialog(r, word, foreign = false) }
        val crashed = without { popup = stopped(page) }
        val home = Shot(screen("com.home") { for (app in listOf("Phone", "Camera", "Maps")) icon(app) }, emptySet())

        val scenes = listOf(
            "3 times slower" to Scene(ready, listOf(loading, empty).random(r), readyAt = time * 3),
            "10 times slower" to Scene(ready, listOf(loading, empty).random(r), readyAt = time * 10),
            "pop-up after" to Scene(ready, loading, readyAt = time, popup = asks, popsUpAt = time + r.nextLong(0, 200)),
            "pop-up in the last moment" to Scene(ready, popup = asksLate, inTheLastMoment = true),
            "app crashed, message" to Scene(ready, loading, readyAt = time, popup = crashed, popsUpAt = GONE_AT),
            "app crashed, gone" to Scene(ready, loading, readyAt = time, home = home),
        )
        val title = "${t.name} / $target / ${page.lang} ${page.toolkit}"
        return scenes.map { (change, scene) -> judged(change, title, shown, pressed, step, scene, watcher(step)) }
    }

    /** What Android says when an app stopped. */
    private fun stopped(page: Page): Dialog {
        val title = W("${page.name} keeps stopping", "В приложении ${page.name} снова произошёл сбой", "האפליקציה ${page.name} נעצרת שוב ושוב")
        val root = El(pad = 16).apply {
            text(title, "alertTitle")
            button(W("Close app", "Закрыть приложение", "סגירת האפליקציה"), "aerr_close", "crash close")
            button(W("App info", "О приложении", "פרטי האפליקציה"), "aerr_app_info", "crash info")
        }
        return Dialog(root, title, "android", sheet = false)
    }

    private fun judged(change: String, name: String, shown: Drawn, pressed: Int, step: Step, scene: Scene, watcher: Watcher): Judged {
        val (verdict, last) = play(scene, watcher)
        val truth = if (last.target.isEmpty()) Truth.DontPress else Truth.Press(last.target)
        val case = Case(change, name, shown.screen, pressed, null, last.screen, truth, step.kind, step.values, step)
        return Judged(case, verdict, judge(truth, verdict))
    }

    /** Until something is pressed or the brain gives up. Everything else only takes time. */
    private fun play(scene: Scene, watcher: Watcher): Pair<Verdict, Shot> {
        var now = 0L
        while (now < END) {
            val shot = scene.at(now)
            val m = watcher.next(shot.look, now)
            when (m) {
                is Move.Wait -> now += m.millis

                is Move.Press -> {
                    scene.decided()
                    now += 40
                    // Like on the phone: the page is read once more, and only what is still the same is pressed.
                    val fresh = scene.at(now)
                    if (watcher.isStill(fresh.look, m.node)) return Verdict.Press(m.node) to fresh
                }

                is Move.ClosePopup -> return Verdict.Press(m.node) to shot

                is Move.Turn -> return Verdict.Turn(m.arrow) to shot

                Move.Skip -> return Verdict.Skip to shot

                is Move.Scroll, Move.HideKeyboard, Move.Back, is Move.Reopen -> {
                    scene.did(m, now)
                    now += 300
                }

                is Move.AskPopup, is Move.AskWhich, Move.AskShow, Move.NobodyThere, is Move.WrongPerson, is Move.FieldInUse, is Move.Forbidden ->
                    return Verdict.Ask("$m".take(80) + " after $now ms") to shot
            }
        }
        return Verdict.Ask("never gave up") to scene.at(now)
    }
}
