package com.zqh7y.showonce.e2e

import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.R
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Do our windows lie where they belong while the phone changes below them? It is turned, the keyboard opens, a film takes the
 * whole screen, the buttons at the bottom become swipes. Everything is measured, a finger goes through the glass each time, and
 * every state leaves a picture `top-...png`.
 *
 * All states are played, also after one was wrong. At the end stands what was wrong in which state. While it works, a question may
 * lie there instead. So [Measured] writes down which of them it was, and the bubble without a question has to be there at least once upright and
 * once lying. A state that couldn't be looked at is wrong.
 */
class OnTopTest {
    private val wrong = ArrayList<String>()
    private val measured = Measured()
    private val out = File(Phone.results, "on-top.jsonl")
    private var number = 0

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
        Phone.isTurned(0)
        Phone.navigate(byButtons = false)
        Phone.home()
    }

    @Test
    fun whileItWatches() {
        film()
        OurApp.show(Way.GLASS)
        for (quarters in listOf(0, 1, 3, 0)) {
            turns(quarters)
            watches("turned $quarters")
        }
        for (byButtons in listOf(true, false)) {
            val name = if (byButtons) "buttons" else "swipes"
            if (!Phone.navigate(byButtons)) {
                println("TOP $name: this Android can't change it")
                continue
            }
            for (quarters in listOf(1, 0)) {
                turns(quarters)
                watches("$name, turned $quarters")
            }
        }
        for (quarters in listOf(0, 1)) {
            turns(quarters)
            writes(quarters)
        }
        turns(0)
        press("Full screen")
        val whole = Phone.until(15_000) { Gym.all().any { it.kind == "open" && it.json.optString("page") == "whole" } }
        check(whole) { "the film doesn't take the whole screen: ${Gym.all().takeLast(5)}" }
        for (quarters in listOf(0, 1, 0)) {
            turns(quarters)
            watches("film, turned $quarters")
        }
        OurApp.onMain { OurApp.service.finishShow() }
        nothingLeft()
        assertWithMessage("states that were wrong:\n${wrong.joinToString("\n")}\n").that(wrong).isEmpty()
    }

    @Test
    fun whileItWorks() {
        film()
        OurApp.show()
        press("Film")
        val task = OurApp.done()
        val steps = task.steps.filter { it.kind != StepKind.OPEN_APP }
        // Long enough to look at it. Should it ask instead, the question has to lie right as well.
        val long = task.copy(steps = List(100) { r -> steps.map { it.copy(id = "${it.id}.$r") } }.flatten())
        for (quarters in listOf(0, 1, 3, 0)) {
            for (once in listOf(true, false)) {
                turns(quarters)
                OurApp.start(long)
                check(Phone.until(60_000) { working() != null }) { "the run shows neither the bubble nor a question" }
                // And now below a run that is there already. Phones don't turn upside down.
                if (!once) turns(if (quarters == 1) 3 else (quarters + 1) % 4)
                val state = "works, turned $quarters" + if (once) "" else " and then once more"
                works(state)
                stops(state, long)
                nothingLeft()
            }
        }
        println("TOP what was measured while it works:\n${measured.table()}")
        File(Phone.results, "on-top-works.md").writeText("${measured.table()}\n")
        wrong += measured.missing(BUBBLE)
        assertWithMessage("states that were wrong:\n${wrong.joinToString("\n")}\n").that(wrong).isEmpty()
    }

    // ---- What has to be true --------------------------------------------------------------------------------------------

    private fun watches(state: String) = look(state) { all, faults ->
        val screen = screen()
        val inside = inside()
        val keys = keyboard()
        val frame = only(all, "FrameView", faults)
        if (frame != null && frame != screen) faults += "the frame is $frame, the screen is $screen"
        val dot = only(all, BUBBLE, faults)
        if (dot != null && !inside.contains(dot)) faults += "the bubble $dot isn't inside of $inside"
        if (dot != null && keys != null && Rect.intersects(dot, keys)) faults += "the bubble $dot lies on the keyboard $keys"
        // Words come and go. While they are there, they must not lie on the keys either.
        val word = all.firstOrNull { it.kind == "TextView" }?.box
        if (word != null && !screen.contains(word)) faults += "the word $word isn't inside of $screen"
        if (word != null && keys != null && Rect.intersects(word, keys)) faults += "the word $word lies on the keyboard $keys"
        val glass = only(all, "Glass", faults) ?: return@look
        val end = keys?.top ?: inside.bottom
        if (glass.left > inside.left || glass.right < inside.right || glass.top > inside.top) faults += "the glass $glass doesn't cover $inside"
        if (keys == null && glass.bottom < end) faults += "the glass $glass ends above $end"
        if (keys != null && abs(glass.bottom - end) > NEAR) faults += "the glass $glass doesn't end where the keyboard begins, at $end"
    }

    private fun works(state: String) {
        var kind: String? = null
        look(state) { all, faults -> kind = bar(all, faults) }
        measured.looked(state, lies, kind)
    }

    /** @return what was there and was measured. */
    private fun bar(all: List<Ours.Window>, faults: MutableList<String>): String? {
        val inside = inside()
        val at = working(all)
        if (at == null) {
            faults += "there is neither the bubble nor a question"
            return null
        }
        val (kind, box) = at.kind to at.box
        if (!inside.contains(box)) faults += "$kind $box isn't inside of $inside"
        val frame = all.firstOrNull { it.kind == "FrameView" }?.box
        if (kind == BUBBLE && frame != screen()) faults += "the frame is $frame, the screen is ${screen()}"
        // Also in a question.
        val (x, y) = OurApp.where(OurApp.word(R.string.choice_stop))
        if (!Phone.until(5_000) { Phone.isOursAt(x, y) }) faults += "no finger reaches \"Stop\" at $x,$y. Android says:\n${Phone.reachable()}"
        return kind
    }

    private val lies: Boolean get() = Phone.size.let { it.x > it.y }

    /** What the lists of Android say about "Stop" is one thing. Here a real finger presses it, and it ends the run. */
    private fun stops(state: String, task: Task) {
        if (!OurApp.isBusy) {
            wrong += "$state: the run was over before anybody pressed \"Stop\""
            OurApp.end(task)
            return
        }
        val word = OurApp.word(R.string.choice_stop)
        var felt = OurApp.feel(word)
        var at = OurApp.where(word)
        var up = Phone.tap(at.first, at.second)
        // The bubble went out of the way of the next press just then. A finger that missed has to make it wait, and stays a miss.
        if (felt.down == 0L && Phone.until(STOPS) { OurApp.shows(OurApp.word(R.string.choice_go_on)) }) {
            println("TOP $state: the finger missed \"Stop\" at $at, and the run waits")
            felt = OurApp.feel(word)
            at = OurApp.where(word)
            up = Phone.tap(at.first, at.second)
        }
        val (x, y) = at
        val isOver = Phone.until(STOPS) { !OurApp.isBusy && working() == null }
        val gone = SystemClock.uptimeMillis()
        val told = "\"Stop\" at $x,$y: felt ${felt.down > 0 && felt.up > 0}, everything gone $isOver, ${gone - up} ms after the finger"
        println("TOP $state: $told")
        if (felt.down == 0L || felt.up == 0L || !isOver) wrong += "$state: a real finger on $told. Android says:\n${Phone.reachable()}"
        if (OurApp.isBusy) OurApp.stop()
        val r = OurApp.end(task)
        if (isOver && (r as? RunResult.Stopped)?.reason != StopReason.USER) wrong += "$state: the run ended with $r"
    }

    private fun working(all: List<Ours.Window> = Ours.windows()) = all.firstOrNull {
        it.kind == BUBBLE
    }?.let { if (Link.asking.value) Ours.Window(QUESTION, it.box) else it }

    private fun only(all: List<Ours.Window>, kind: String, faults: MutableList<String>): Rect? {
        val these = all.filter { it.kind == kind }
        if (these.size != 1) faults += "${these.size} windows called $kind"
        return these.firstOrNull()?.box
    }

    /** Windows need a moment to follow. What is still wrong after that stays wrong. */
    private fun look(state: String, check: (List<Ours.Window>, MutableList<String>) -> Unit) {
        val began = SystemClock.uptimeMillis()
        var all = emptyList<Ours.Window>()
        var faults = ArrayList<String>()
        Phone.until(SETTLES) {
            all = Ours.windows()
            faults = ArrayList<String>().also { check(all, it) }
            faults.isEmpty()
        }
        val took = SystemClock.uptimeMillis() - began
        if (faults.isNotEmpty() && OurApp.isShown) println("TOP $state was wrong. Seen last:\n${OurApp.signsInWords().lines().takeLast(12).joinToString("\n")}")
        if (OurApp.isShown) passesOn(faults)
        Phone.picture("top-%02d-%s".format(++number, state.replace(Regex("\\W+"), "-")))
        val line = JSONObject().put("state", state).put("screen", screen().toShortString()).put("inside", inside().toShortString())
            .put("keyboard", keyboard()?.toShortString() ?: JSONObject.NULL).put("windows", "$all").put("millis", took).put("faults", "$faults")
        println("TOP $line")
        out.appendText("$line\n")
        wrong += faults.map { "$state: $it" }
    }

    /** One finger on the film has to be one press for the app, not none and not two. */
    private fun passesOn(faults: MutableList<String>) {
        val before = filmed()
        press("Film")
        if (!Phone.until(10_000) { filmed() > before }) faults += "a finger on the film doesn't reach the app"
        SystemClock.sleep(600)
        if (filmed() > before + 1) faults += "one finger on the film was ${filmed() - before} presses"
    }

    private fun filmed() = Gym.all().count { it.kind == "press" && it.id == "video.film" }

    private fun nothingLeft() {
        val gone = Phone.until(15_000) { Phone.oursOnTop().isEmpty() }
        if (!gone) wrong += "afterwards these windows are left: ${Phone.oursOnTop()}"
    }

    // ---- What happens to the phone --------------------------------------------------------------------------------------

    private fun film() {
        OurApp.service
        Phone.isTurned(0)
        Gym.openFilm()
    }

    private fun turns(quarters: Int) {
        check(Phone.isTurned(quarters)) { "the phone doesn't turn to $quarters, its screen is ${Phone.size}" }
        SystemClock.sleep(1_000)
    }

    private fun writes(quarters: Int) {
        val field = word { it.editable }
        Phone.tap(field.box.centerX(), field.box.centerY())
        check(Phone.until(30_000) { keyboard() != null }) { "the keyboard doesn't open" }
        watches("keyboard, turned $quarters")
        Phone.back()
        check(Phone.until(20_000) { keyboard() == null }) { "the keyboard doesn't close" }
        watches("keyboard gone again, turned $quarters")
    }

    /** Right after turning, a slow phone still tells where things were before. Those places aren't on the screen any more. */
    private fun press(text: String) = word { it.pressable && it.text.equals(text, ignoreCase = true) && screen().contains(it.box) }.box.let { box ->
        // The bubble may lie on the film. A finger next to it is meant for the app.
        val dot = Ours.windows().firstOrNull { it.kind == BUBBLE }?.box
        val x = if (dot != null && dot.contains(box.centerX(), box.centerY())) (box.left + dot.left) / 2 else box.centerX()
        Phone.tap(x, box.centerY())
        if (OurApp.isShown) OurApp.seenAfter(SystemClock.elapsedRealtime())
    }

    private fun word(which: (Phone.Word) -> Boolean): Phone.Word {
        var w: Phone.Word? = null
        Phone.until(20_000) {
            w = Phone.words().flatten().firstOrNull { it.app == GYM && which(it) }
            w != null
        }
        return checkNotNull(w) { "that isn't on the page of the film, only ${Phone.words().flatten().map { it.text }}" }
    }

    private fun screen() = Phone.size.let { Rect(0, 0, it.x, it.y) }

    /** The screen without the bars of the phone and the hole for the camera, whether they show right now or not. */
    private fun inside(): Rect {
        val screen = screen()
        val service = checkNotNull(Link.service.value) { "the service is gone" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val kinds = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            val i = service.getSystemService(WindowManager::class.java).maximumWindowMetrics.windowInsets.getInsetsIgnoringVisibility(kinds)
            return Rect(screen.left + i.left, screen.top + i.top, screen.right - i.right, screen.bottom - i.bottom)
        }
        // Older ones only tell how big a page of an app is. The buttons are below it, or beside it when the phone lies.
        val page = service.resources.displayMetrics
        val top = word { it.id == "video_film" }.box.top.coerceAtMost(screen.height() / 8)
        return Rect(0, top, minOf(screen.right, page.widthPixels), minOf(screen.bottom, top + page.heightPixels))
    }

    private fun keyboard(): Rect? = Link.service.value?.windows.orEmpty().firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        ?.let { w -> Rect().also(w::getBoundsInScreen) }?.takeIf { it.height() > screen().height() / 10 }

    private companion object {
        const val GYM = "com.zqh7y.showonce.gym"
        const val BUBBLE = "BubbleView"
        const val QUESTION = "question"
        const val SETTLES = 8_000L

        /** Virtual phones are slow to tell about a finger. How quick "Stop" has to be is measured in [StopTest]. */
        const val STOPS = 5_000L

        /** Half pixels are rounded here and there. */
        const val NEAR = 2
    }
}
