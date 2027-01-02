package com.zqh7y.showonce.e2e

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

/**
 * One app that nobody prepared anything for. A finger finds its own way through it: two to four presses, a text, a page that is moved. When
 * the same way works twice by hand, it is shown to our app, and our app has to go it three times by itself.
 *
 * `-e app org.example.app`, `-e kind Game`, `-e tasks 3`, `-e seed 1`
 */
class WideTest {
    private val app = checkNotNull(Phone.args.getString("app"))
    private val kind = Phone.args.getString("kind", "").replace('_', ' ')
    private val finger = Finger(app)
    private val out = File(Phone.results, "wide.jsonl")
    private val trace = File(Phone.results, "$app-trace.txt")
    private val began = SystemClock.elapsedRealtime()

    /** What leads out of the app or does nothing. */
    private val bad = HashSet<String>()
    private val realTime = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    private enum class How {
        PRESS,
        HOLD,
        WRITE,
        PLACE,
        BACK,

        /** Moves the page. */
        UP,
        SIDE,
        ;

        val moves get() = this == UP || this == SIDE
    }

    /** @property inside the words that lie in a thing without a name, like the row around a switch */
    private class Spot(val how: How, val word: Phone.Word?, val x: Int, val y: Int, val text: String = "", var inside: Set<String> = emptySet()) {
        /** The words on the same line, for a thing without a name on a page that was moved, like a round button before "Feet". */
        var beside: Set<String> = emptySet()

        /** What the finger really pressed in the show. Of several things without a name it may be another one than on the first way. */
        var shown: Phone.Word? = null

        /** He pressed beside everything that can be pressed, and nothing changed, or into a field without writing. There is nothing to learn from that. */
        var isIdle = false

        val name = word?.run { text.ifBlank { if (id.isNotEmpty()) "@$id" else "no name" }.take(40) } ?: "$how"
        override fun toString() = when (how) {
            How.WRITE -> "$name=$text"
            How.HOLD -> "$name held"
            else -> name
        }
    }

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
        turnBack()
        Looks.usual()
    }

    private fun turnBack() = Phone.shell("date @${(realTime + SystemClock.elapsedRealtime()) / 1000}")

    @Test
    fun tasks() {
        Phone.speak(LabTask.ENGLISH)
        finger.empties(emptyList())
        finger.allowsAll()
        Phone.shell("settings put secure immersive_mode_confirmations confirmed")
        try {
            finger.opens()
            hasItsPage()
            comesToItsPage()
            trace("is on its page")
        } catch (e: IllegalStateException) {
            note(JSONObject().put("trouble", "it doesn't start: ${e.message}"))
            return
        }
        if (!Phone.isInFront(app)) {
            note(JSONObject().put("trouble", "it doesn't stay open"))
            return
        }
        Phone.picture("wide-$app")
        finger.keeps(KEPT)
        trace("kept")
        val seed = Phone.args.getString("seed", "1").toInt()
        val known = HashSet<String>()
        repeat(Phone.args.getString("tasks", "3").toInt()) { n ->
            val way = (0 until MOST_WAYS).firstNotNullOfOrNull { k -> way(Random(app.hashCode() * 31 + seed * 1000 + n * 100 + k), 2 + n % 3) }
            if (way == null || !known.add("$way")) {
                note(JSONObject().put("task", n).put("trouble", "no way through it was found"))
            } else {
                play(n, way)
            }
        }
    }

    /** Also what broke below it, and where. */
    private fun why(e: Throwable, most: Int): String =
        "${e.message}".take(most) +
            e.cause?.let { c -> " <- $c at " + c.stackTrace.take(4).joinToString(" < ") { "${it.fileName}:${it.lineNumber}" } }.orEmpty().take(400)

    private fun note(l: JSONObject) {
        l.put("app", app).put("kind", kind)
        println("WIDE $l")
        trace("$l")
        out.appendText("$l\n")
    }

    /** Past the pages of the first start, like somebody who wants to be done with them. */
    private fun comesToItsPage() {
        repeat(MOST_PAGES) {
            val page = quiet()
            val next = page.firstOrNull { it.pressable && it.text.trim().lowercase(Locale.ROOT).trimEnd('!', '.', '>', '→', ' ') in ONWARD }
            when {
                next != null -> Phone.tap(next.box.centerX(), next.box.centerY())
                !Phone.isInFront(app) -> Phone.back()
                else -> return
            }
            SystemClock.sleep(1_000)
        }
    }

    private fun words(): List<Phone.Word> = Phone.words(nameless = true).flatten().filter { it.app != Phone.context.packageName && it.app !in SYSTEM }

    private fun print(l: List<Phone.Word>) = l.map { "${it.text}|${it.id}|${it.box}|${it.checked}" }

    /** What this test does and when, for finding out where the time goes. */
    private fun trace(what: String) = trace.appendText("${(SystemClock.elapsedRealtime() - began) / 100 / 10.0} $what\n")

    /** The page when it stands still, or after a while as it is: some games never stand still. */
    private fun quiet(): List<Phone.Word> {
        var last = words()
        Phone.until(3_000) {
            SystemClock.sleep(300)
            val now = words()
            (print(now) == print(last)).also { last = now }
        }
        return last
    }

    /** What a finger could press here. */
    private fun choices(page: List<Phone.Word>): List<Phone.Word> {
        val whole = Phone.size
        val end = Phone.keyboardTop
        return page.filter { w ->
            val b = w.box
            w.pressable && w.app == app && b.width() > SMALL && b.height() > SMALL && b.width().toLong() * b.height() < whole.x.toLong() * whole.y / 3 &&
                b.centerY() < minOf(end, whole.y - EDGE) && b.centerY() > EDGE &&
                AWAY.none { it in w.text.lowercase(Locale.ROOT) || it in w.id.lowercase(Locale.ROOT) }
        }.distinctBy { it.box }.filter { w -> page.none { o -> o !== w && o.pressable && o.box != w.box && w.box.contains(o.box) && o.box.contains(w.x, w.y) } }
    }

    private val Phone.Word.x get() = box.centerX()
    private val Phone.Word.y get() = box.centerY()

    private fun key(w: Phone.Word) = "${w.text}|${w.id}|${w.box.width()}"

    /** @return a way that did something with every press, stayed inside the app, and was the same the second time. Null when there is none. */
    private fun way(r: Random, length: Int): List<Spot>? {
        begins()
        val way = ArrayList<Spot>()
        var tries = 0
        var page = quiet()
        while (way.size < length && ++tries < MOST_TRIES) {
            val there = choices(page)
            // A field is filled in once.
            val all = there.filter { w ->
                !(w.editable && way.any { it.how == How.WRITE }) && key(w) !in bad &&
                    way.none { it.word?.box == w.box && it.word.text == w.text }
            }
            val spot = when {
                there.isEmpty() && page.count { it.app == app && it.text.isNotBlank() } < FEW -> {
                    Spot(How.PLACE, null, Phone.size.x * r.nextInt(2, 9) / 10, Phone.size.y * r.nextInt(3, 9) / 10)
                }

                all.isEmpty() -> break

                // The first press is always a real one. After that a page is moved, or somebody goes back, now and then.
                way.isNotEmpty() && way.last().how == How.PRESS && r.nextInt(4) == 0 ->
                    Spot(listOf(How.UP, How.UP, How.SIDE, How.BACK)[r.nextInt(4)], null, 0, 0)

                else -> {
                    val w = all[r.nextInt(all.size)]
                    when {
                        w.editable -> Spot(How.WRITE, w, w.x, w.y, "milk ${r.nextInt(10, 99)}")
                        r.nextInt(12) == 0 -> Spot(How.HOLD, w, w.x, w.y)
                        else -> Spot(How.PRESS, w, w.x, w.y, inside = if (w.text.isBlank()) wordsIn(w, page) else emptySet())
                    }
                }
            }
            val before = print(page) to pixels()
            val line = spot.word?.box ?: Rect(0, spot.y, Phone.size.x, spot.y + 1)
            spot.beside = wordsBeside(line, page)
            goes(spot)
            page = quiet()
            trace("$spot of ${all.size}")
            if (!Phone.isInFront(app)) {
                spot.word?.let { bad += key(it) }
                return null
            }
            // Nobody shows a press that does nothing.
            if (print(page) != before.first || !isAlike(before.second, pixels())) way += spot else spot.word?.let { bad += key(it) }
        }
        if (way.size < 2 || way.last().how.moves || way.last().how == How.BACK) return null
        // The same way once more. An app that is another one every time can't be learned by anybody.
        trace("once more $way")
        begins()
        for (s in way) {
            quiet()
            if (s.word != null && !Phone.until(PATIENT) { find(s) != null }) {
                trace("$s isn't there the second time")
                return null
            }
            goes(find(s)?.let { Spot(s.how, it, it.x, it.y, s.text) } ?: s)
        }
        quiet()
        return way.takeIf { Phone.isInFront(app) }
    }

    private fun wordsIn(w: Phone.Word, page: List<Phone.Word>) =
        page.filter { it.text.isNotBlank() && w.box.contains(it.box) }.map { it.text.lowercase(Locale.ROOT).trim() }.toSet()

    private fun wordsBeside(line: Rect, page: List<Phone.Word>) =
        page.filter { it.text.isNotBlank() && it.box.top < line.bottom && it.box.bottom > line.top }.map { it.text.lowercase(Locale.ROOT).trim() }.toSet()

    /** As it was after the first start, closed, and opened from the home screen. */
    private fun begins() {
        reset()
        finger.opens()
        hasItsPage()
        trace("opened")
    }

    /** Nobody presses the picture that an app shows while it starts. A page that tells nothing about itself gets a while. */
    private fun hasItsPage() {
        if (!Phone.until(if (isBare) BARE else FIRST_PAGE) { choices(words()).isNotEmpty() }) isBare = true
    }

    private var isBare = false

    private fun reset() {
        turnBack()
        Looks.are(dark = false, letters = "1.0")
        finger.returns(KEPT)
        Phone.home()
    }

    /** From where to where the finger goes. */
    private fun across(how: How): List<Int> {
        val w = Phone.size.x
        // Nobody scrolls across the keyboard: it takes the way of the finger for a word.
        val h = Phone.keyboardTop
        return if (how == How.UP) listOf(w / 2, h * 3 / 4, w / 2, h / 4) else listOf(w * 4 / 5, h / 2, w / 5, h / 2)
    }

    private fun goes(s: Spot) {
        when (s.how) {
            How.UP, How.SIDE -> across(s.how).let { Phone.swipe(it[0], it[1], it[2], it[3], 400) }
            How.BACK -> Phone.back()
            How.HOLD -> Phone.hold(s.x, s.y)
            else -> Phone.tap(s.x, s.y)
        }
        SystemClock.sleep(700)
        if (s.how == How.WRITE) Phone.write(s.text)
    }

    /** The same thing on the page as it is now. */
    private fun find(s: Spot): Phone.Word? {
        val w = s.word ?: return null
        val same = words().filter { it.pressable && it.app == app && it.id == w.id && it.text == w.text }
        return same.minByOrNull { abs(it.x - w.x) + abs(it.y - w.y) }
    }

    private fun play(n: Int, way: List<Spot>) {
        val line = JSONObject().put("task", n).put("way", "$way").put("places", way.count { it.how == How.PLACE })
        OurApp.about = "$app-$n-show"
        var end = emptyList<String>()
        var missed = 0
        val task = try {
            reset()
            finger.forget()
            OurApp.settings = OurApp.settings.copy(hiding = OurApp.hiding.toSet())
            trace("shows $way")
            OurApp.show(fromHome = true)
            finger.opens()
            hasItsPage()
            for (s in way) {
                quiet()
                val here = Phone.words().flatten().filter { it.app == app }
                val (x, y) = find(s)?.let { it.x to it.y } ?: (s.x to s.y)
                find(s)?.takeIf { it.text.isBlank() }?.let { w ->
                    s.inside = wordsIn(w, here)
                    s.beside = wordsBeside(w.box, here)
                }
                val before = if (s.how == How.PLACE) dots() else null
                when (s.how) {
                    How.PLACE -> {
                        // The page has its words by now. Tomorrow the same row may lie lower.
                        val page = words()
                        page.filter { it.pressable && it.box.contains(s.x, s.y) }.minByOrNull { it.box.width() * it.box.height() }?.let {
                            s.inside =
                                wordsIn(it, page)
                        }
                        finger.place(s.x, s.y)
                    }

                    How.UP, How.SIDE -> finger.moves(across(s.how))

                    How.BACK -> Phone.backByFinger().also { SystemClock.sleep(BACK_MILLIS) }

                    else -> finger.press(s.name, s.how == How.HOLD) { find(s)?.also { s.shown = it } }
                }
                if (s.how == How.WRITE) finger.write(s.text)
                s.isIdle = if (s.how == How.WRITE) isNoField(s.text) else s.how in listOf(How.PRESS, How.HOLD, How.PLACE) && isIdle(x, y, here, before)
            }
            end = texts()
            missed = OurApp.ordersSince(0).count { it is Order.Missed }
            OurApp.done("Test $n")
        } catch (e: IllegalStateException) {
            if (OurApp.isBusy) OurApp.stop()
            Phone.picture("wide-$app-$n-show")
            note(line.put("outcome", "not learned").put("why", why(e, 300)).put("missed", OurApp.ordersSince(0).count { it is Order.Missed }))
            return
        }
        // Moving a page and going back may be left out, a press may not.
        val shown = way.count { !it.how.moves && it.how != How.BACK && !it.isIdle }
        val learned = OurApp.learnt.count { it.kind !in setOf(StepKind.OPEN_APP, StepKind.SWIPE, StepKind.BACK, StepKind.HOME, StepKind.ENTER) }
        line.put("learned", "$learned of $shown")
        line.put("steps", "${OurApp.words(task)}").put("missed", missed).put("doubt", "${OurApp.doubted}").put(
            "asks",
            "${OurApp.ordersSince(0).count {
                it is Order.Which
            }}",
        )
        for (day in listOf("again", "later", "left open")) note(JSONObject("$line").put("day", day).also { run(n, way, task, end, day, it) })
    }

    /** @param before the colours of the page, taken only for a tap on a mere place: a game tells nothing else about itself */
    private fun isIdle(x: Int, y: Int, here: List<Phone.Word>, before: IntArray?): Boolean {
        val under = here.filter { it.box.contains(x, y) }
        // A button inside a field, like the one that shows the password, opens no keyboard.
        if (under.any { it.editable }) return Phone.until(KEYBOARD) { Phone.keyboardTop < Phone.size.y }
        if (under.any { it.pressable }) return false
        if (here.count { it.pressable } < A_PAGE) {
            SystemClock.sleep(SETTLED)
            if (before == null || dots()?.let { isSame(before, it) } != true) return false
        }
        return Phone.words().flatten().filter { it.app == app }.map { it.text } == here.map { it.text }
    }

    /** The colours of the page, every few dots. Our own bar counts the steps, so what lies under it is left out. */
    private fun dots(): IntArray? {
        val ours = Phone.words().flatten().filter { it.app == Phone.context.packageName }.map { w -> Rect(w.box).apply { inset(-AROUND, -AROUND) } }
        val b = Phone.shot() ?: return null
        val soft = b.copy(Bitmap.Config.ARGB_8888, false)
        b.recycle()
        val top = soft.height / BARS
        val all = (top until soft.height - top step DOTS).flatMap { y ->
            (0 until soft.width step DOTS).map { x -> if (ours.any { it.contains(x, y) }) HIDDEN else soft.getPixel(x, y) }
        }
        soft.recycle()
        return all.toIntArray()
    }

    private fun isSame(a: IntArray, b: IntArray): Boolean =
        a.size == b.size && a.indices.count { a[it] != HIDDEN && b[it] != HIDDEN && a[it] != b[it] } <= FEW_DOTS

    /** Some menus that open below a line call themselves a field. Nothing can be written there, so nothing was. */
    private fun isNoField(text: String): Boolean =
        Phone.keyboardTop >= Phone.size.y && Phone.words().flatten().filter { it.app == app }.none { text in it.text || '•' in it.text }

    private fun texts() = quiet().filter { it.app == app }.map { it.text }.filter { it.isNotBlank() }

    private fun run(n: Int, way: List<Spot>, task: Task, end: List<String>, day: String, line: JSONObject) {
        OurApp.about = "$app-$n-${day.replace(' ', '-')}"
        try {
            reset()
            if (day == "later") {
                Looks.are(dark = true, letters = "1.15")
                Phone.shell("date @${System.currentTimeMillis() / 1000 + DAY}")
            }
            if (day == "left open") {
                finger.opens()
                hasItsPage()
                quiet()
                goes(way.first().let { s -> find(s)?.let { Spot(s.how, it, it.x, it.y, s.text) } ?: s })
                quiet()
                Phone.home()
            }
            val pressed = ArrayList<String>()
            val strange = ArrayList<String>()
            var isLast = false
            OurApp.hears = { e -> if (e is RunEffect.Act) isLast = heard(e, way, pressed, strange) }
            OurApp.letGo = {
                if (isLast) pressed.removeAt(pressed.lastIndex)
                isLast = false
            }
            val r = OurApp.run(task, seconds = 120, asks = false)
            OurApp.hears = {}
            OurApp.letGo = {}
            val now = texts()
            val alike = if (end.isEmpty()) 1.0 else end.count { it in now } * 1.0 / end.size
            val outcome = when {
                strange.isNotEmpty() -> "wrong"

                r !is RunResult.Done && OurApp.asked != null -> "asked"

                r !is RunResult.Done -> "gave up"

                // It says that it is done. Is it where the show ended?
                alike < ALIKE && !Phone.isInFront(app) -> "not done"

                line.getString("learned").split(" of ").let { it[0].toInt() < it[1].toInt() } -> "left out"

                else -> "right"
            }
            line.put("outcome", outcome).put("asked", OurApp.asked ?: "").put("result", "$r".take(260)).put("pressed", "$pressed")
                .put("strange", "$strange").put("alike", "%.2f".format(Locale.ROOT, alike))
            if (outcome != "right" || alike < ALIKE) Phone.picture("wide-$app-$n-${day.replace(' ', '-')}")
        } catch (e: IllegalStateException) {
            if (OurApp.isBusy) OurApp.stop()
            Phone.picture("wide-$app-$n-${day.replace(' ', '-')}")
            line.put("outcome", "trouble").put("why", why(e, 300))
        }
    }

    /** @return true when it was a press. */
    private fun heard(e: RunEffect.Act, way: List<Spot>, pressed: MutableList<String>, strange: MutableList<String>): Boolean {
        when (val a = e.action) {
            is Action.Press -> {
                val l = e.look ?: return false
                val node = l.screen.nodes[a.node]
                val b = node.box
                val name = listOfNotNull(l.face(a.node).name, node.viewId?.let { "@" + it.substringAfter('/') }).joinToString(" ").ifEmpty { "no name" }
                pressed += name
                val box = Rect(b.left, b.top, b.right, b.bottom)
                // A row has many words, and he may have aimed at any of them.
                val inside = l.screen.nodes.filter { n -> n.box.let { box.contains(it.left, it.top, it.right, it.bottom) } }
                    .flatMap { listOfNotNull(it.text, it.description) }.map { it.lowercase(Locale.ROOT).trim() }
                val beside = l.screen.nodes.filter { n -> n.box.top < b.bottom && n.box.bottom > b.top && maxOf(b.height, n.box.height) < Phone.size.y / 8 }
                    .flatMap { listOfNotNull(it.text, it.description) }.map { it.lowercase(Locale.ROOT).trim() }
                val fits = way.any { s ->
                    val w = s.shown ?: s.word
                    if (w?.text.isNullOrBlank() && s.beside.isNotEmpty() && s.beside.all { it in beside }) return@any true
                    when {
                        // Android takes a swipe to the side for a press on the row, as long as the finger never leaves it.
                        s.how == How.SIDE -> across(s.how).let { box.contains(it[0], it[1]) && box.contains(it[2], it[3]) }

                        w == null -> s.how == How.PLACE && (box.contains(s.x, s.y) || s.inside.isNotEmpty() && s.inside.all { it in inside })

                        w.text.isNotBlank() && w.text.lowercase(Locale.ROOT).trim() in inside -> true

                        s.inside.isNotEmpty() && s.inside.all { it in inside } -> true

                        else -> isSame(w, box, name, node.viewId?.substringAfter('/').orEmpty())
                    }
                }
                if (!fits) strange += "$name $box"
                return true
            }

            is Action.PressPlace -> {
                pressed += "a place"
                // The page may lie on its side.
                val x = a.x * (e.look?.screen?.width ?: Phone.size.x)
                val y = a.y * (e.look?.screen?.height ?: Phone.size.y)
                if (way.none { abs(it.x - x) < Phone.size.x / 12 && abs(it.y - y) < Phone.size.x / 12 }) strange += "a place $x $y"
                return true
            }

            is Action.Write -> {
                pressed += "=${a.text}"
                // A field for numbers leaves out the letters.
                val number = a.text.filter { it.isDigit() }
                if (way.none { it.text == a.text || number.isNotEmpty() && number.endsWith(it.text.filter(Char::isDigit).ifEmpty { "-" }) }) {
                    strange +=
                        "=${a.text}"
                }
                return true
            }

            else -> return false
        }
    }

    /** Its words are the same, or it is the same nameless thing at about the same place. */
    private fun isSame(w: Phone.Word, box: Rect, name: String, id: String): Boolean {
        val words = w.text.lowercase(Locale.ROOT).trim()
        val says = name.lowercase(Locale.ROOT)
        val hasPlace = Rect.intersects(w.box, box)
        if (words.isNotEmpty() && (words in says || says.substringBefore(" @") in words)) return true
        // A counter or a clock on it says something else today.
        // With bigger letters everything lies a bit further down.
        val isNear = abs(w.x - box.centerX()) < Phone.size.x / 10 && abs(w.y - box.centerY()) < Phone.size.y / 12
        if (words.isEmpty() && w.id.isEmpty() && isNear && abs(w.box.width() - box.width()) < box.width() / 3) return true
        return hasPlace && (id == w.id || words.isEmpty()) || id.isNotEmpty() && id == w.id && words.isEmpty()
    }

    /** The screen as a few grey squares. */
    private fun pixels(): IntArray {
        val b = Phone.shot() ?: return IntArray(0)
        val small = Bitmap.createScaledBitmap(b.copy(Bitmap.Config.ARGB_8888, false), WIDE, HIGH, true)
        // Not the clock at the top.
        return IntArray(WIDE * (HIGH - 2)) { i -> small.getPixel(i % WIDE, i / WIDE + 2).let { (it shr 16 and 255) + (it shr 8 and 255) + (it and 255) } }
    }

    private fun isAlike(a: IntArray, b: IntArray) = a.size == b.size && a.indices.count { abs(a[it] - b[it]) > 24 } <= a.size / 200

    private companion object {
        const val KEPT = "wide"
        const val DAY = 24 * 60 * 60L
        const val PATIENT = 6_000L
        const val MOST_WAYS = 5
        const val FIRST_PAGE = 15_000L
        const val BARE = 7_000L
        const val MOST_TRIES = 10
        const val MOST_PAGES = 14
        const val BACK_MILLIS = 700L
        const val SMALL = 30
        const val EDGE = 90
        const val A_PAGE = 3
        const val KEYBOARD = 1_500L
        const val FEW = 4
        const val SETTLED = 700L
        const val AROUND = 60
        const val BARS = 16
        const val DOTS = 12
        const val FEW_DOTS = 3

        /** No page has this colour: nothing on a screen is seen through. */
        const val HIDDEN = 0
        const val ALIKE = 0.5
        const val WIDE = 36
        const val HIGH = 80
        val SYSTEM = setOf("com.android.systemui", "rkr.simplekeyboard.inputmethod")

        /** On the pages of the first start. */
        val ONWARD = setOf(
            "next", "continue", "ok", "okay", "got it", "skip", "agree", "i agree", "accept", "allow", "start", "done", "close", "not now", "later",
            "i understand", "understood", "while using the app", "only this time", "get started", "let's go", "let's start", "finish", "no thanks", "no",
            "dismiss", "maybe later", "accept & continue", "accept and continue", "agree and continue", "skip tutorial", "skip for now", "cancel", "proceed",
            "don't allow", "yes, i agree", "begin", "ready", "use without account", "continue without account", "no, thanks",
        )

        /** Leads out of the app, or nobody would show it. */
        val AWAY = listOf(
            "donat", "share", "rate", "github", "website", "sponsor", "exit", "quit", "log in", "login", "sign in", "sign up", "e-mail", "email", "feedback",
            "privacy", "licen", "http", "import", "export", "backup", "restore", "browse", "camera", "record", "permission", "language", "uninstall", "buy",
        )
    }
}
