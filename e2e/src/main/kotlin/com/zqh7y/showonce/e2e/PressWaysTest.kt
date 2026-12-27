package com.zqh7y.showonce.e2e

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.service.Events
import com.zqh7y.showonce.service.PhoneClock
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.press.Reason
import com.zqh7y.showonce.service.press.Target
import com.zqh7y.showonce.service.read.ScreenReader
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File

/**
 * The two ways to press a button, compared: Android's own "click this" and a finger made by our service. Both go through the
 * one [Press], as in a run. The practice app tells which button it felt, and how often.
 *
 * `-e n 100` presses of each way for each kind of app, `-e only views,web` some kinds. The practice app has no real Flutter or
 * React Native. React Native makes ordinary Android views, and "canvas" stands for an app that shows its buttons to nobody: there
 * only a finger on a place is possible.
 */
class PressWaysTest {
    private class Count(val kit: String, val way: String) {
        var right = 0
        var nothing = 0
        var wrong = 0
        var twice = 0
        val took = ArrayList<Long>()

        /** What our own [Press] said about it. */
        val said = sortedMapOf<String, Int>()
        val all get() = right + nothing + wrong + twice
        val middle get() = took.sorted().getOrNull(took.size / 2)
    }

    private val n = Phone.args.getString("n", "100").toInt()
    private val kits = Phone.args.getString("only", "views,compose,web,canvas").split(',')
    private val out = File(Phone.results, "press-ways.jsonl")

    @Test
    fun clickOrFinger() {
        val counts = kits.flatMap { kit -> WAYS.filter { it == FINGER || kit != "canvas" }.map { way -> count(kit, way) } }
        val table = (listOf(ROW.format("app", "way", "right", "nothing", "wrong", "twice", "middle", "worst")) + counts.map(::row)).joinToString("\n")
        println(table)
        OurApp.keep("press-ways", table)
        for (c in counts) {
            assertWithMessage("${c.kit}, ${c.way}: presses that hit another button\n$table").that(c.wrong).isEqualTo(0)
            assertWithMessage("${c.kit}, ${c.way}: buttons that felt it twice\n$table").that(c.twice).isEqualTo(0)
        }
        // A run needs one way that can be trusted. Which one that is, may differ.
        val weak = counts.groupBy { it.kit }.filterValues { ways -> ways.none { it.right * 100 >= it.all * 99 } }.keys
        assertWithMessage("kinds of apps without a way that is right 99 times of 100\n$table").that(weak).isEmpty()
    }

    private fun count(kit: String, way: String): Count {
        Gym.open("tabs", kit)
        val page = Gym.quietPage()
        val places = TABS.map { id -> checkNotNull(page[id]) { "the page in $kit has no $id, only ${page.things.map { it.id }}" }.box }
        val service = OurApp.service
        hears(true)
        val clock = PhoneClock(Phone.context)
        val press = Press(service, Handler(Looper.getMainLooper()), clock, { true }, { emptySet() }, {})
        val c = Count(kit, way)
        fun read() = ScreenReader(service, clock::running) { service.serviceInfo = service.serviceInfo }.read()
        repeat(n) { i ->
            val id = TABS[i % TABS.size]
            val box = places[i % TABS.size]
            var seen = read()
            var look = Look(seen.screen)
            // A web page tells Android about its buttons a moment after it is drawn. A run waits for that too.
            if (kit != "canvas") {
                Phone.until(15_000) {
                    (button(look, box.centerX(), box.centerY()) != null).also { there ->
                        if (!there) seen = read().also { look = Look(it.screen) }
                    }
                }
            }
            val target = if (kit == "canvas") {
                Target.Place(look, box.exactCenterX(), box.exactCenterY())
            } else {
                val node = checkNotNull(button(look, box.centerX(), box.centerY())) {
                    Phone.picture("press-$kit-$way-${i + 1}")
                    val all = look.screen.nodes.filter { it.clickable || it.text != null }.joinToString("\n") { "${it.text} ${it.clickable} ${it.box}" }
                    "our service sees no button in $kit where $id is, at $box. It sees\n$all"
                }
                Target.Thing(seen, look, node, byFinger = way == FINGER)
            }
            Gym.forget()
            val from = SystemClock.uptimeMillis()
            val said = press.press(target, Reason.RUN)
            c.said.merge(said.name, 1, Int::plus)
            Phone.until(PATIENT) { presses().isNotEmpty() }
            // A second one would come right after it.
            SystemClock.sleep(AFTER)
            val felt = presses()
            val how = when {
                felt.any { it.id != id } -> "wrong".also { c.wrong++ }
                felt.size > 1 -> "twice".also { c.twice++ }
                felt.isEmpty() -> "nothing".also { c.nothing++ }
                else -> "right".also { c.right++ }
            }
            felt.firstOrNull()?.let { c.took += it.at - from }
            if (how != "right") Phone.picture("press-$kit-$way-${i + 1}-$how")
            if (how != "right") println("PRESS $kit $way ${i + 1}: $how, wanted $id, felt ${felt.map { it.id }}, we said $said")
        }
        val line = JSONObject().put("kit", kit).put("way", way).put("right", c.right).put("nothing", c.nothing).put("wrong", c.wrong).put("twice", c.twice)
            .put("millis", c.middle ?: JSONObject.NULL).put("worst", c.took.maxOrNull() ?: JSONObject.NULL).put("said", JSONObject(c.said.toMap()))
        out.appendText("$line\n")
        return c
    }

    @After
    fun sleepsAgain() = hears(false)

    /** Every run wakes the service first. For one that sleeps, the browser of Android 16 calls nothing on a page a button. */
    private fun hears(all: Boolean) {
        val service = OurApp.service
        service.serviceInfo = service.serviceInfo.apply { eventTypes = if (all) Events.ALL else Events.NONE }
    }

    private fun presses() = Gym.truth().filter { it.kind == "press" }

    /** The smallest thing at this place that can be pressed. */
    private fun button(look: Look, x: Int, y: Int): Int? = look.screen.nodes.let { all ->
        all.indices.filter { all[it].clickable && all[it].box.contains(x, y) && look.visible(it) }.minByOrNull { all[it].box.area }
    }

    private fun row(c: Count): String {
        val row = ROW.format(c.kit, c.way, c.right, c.nothing, c.wrong, c.twice, "${c.middle ?: "-"} ms", "${c.took.maxOrNull() ?: "-"} ms")
        return "$row  ${c.said}"
    }

    private companion object {
        const val CLICK = "click"
        const val FINGER = "finger"
        val WAYS = listOf(CLICK, FINGER)
        val TABS = listOf("tabs.week", "tabs.saved", "tabs.today")
        const val PATIENT = 5_000L
        const val AFTER = 400L
        const val ROW = "%-10s%-8s%7s%9s%7s%7s%10s%10s"
    }
}
