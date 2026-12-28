package com.zqh7y.showonce.e2e

import android.graphics.Rect
import android.os.SystemClock
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File
import kotlin.math.hypot
import kotlin.random.Random

/**
 * How many presses are caught, and with the right button? Real fingers on all kinds of pages, and
 * the practice app knows what was really pressed. Measures, and only fails when something breaks.
 */
class WaysTest {
    /** One finger, and the thing it was on. */
    private class Finger(val id: String, val x: Float, val y: Float, val share: Float, val arrived: Boolean, val millis: Long) {
        /** "What did you press?" and "Press it again." */
        var asked = false
        var told = false
    }

    private val width = Phone.size.x
    private val height = Phone.size.y

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    @Test
    fun presses() {
        val ways = Phone.args.getString("ways", "BOTH").split(",").map { Way.valueOf(it) }
        val kits = Phone.args.getString("kits", "views,compose,web").split(",")
        val screens = Phone.args.getString("screens", "go_online,messages,settings,tabs,sheet,feed,calendar,sends,icons,nested").split(",")
        val n = Phone.args.getString("n", "5").toInt()
        val seed = Phone.args.getString("seed", "1").toInt()
        for (kit in kits) for (way in ways) for (screen in screens) one(kit, way, screen, n, seed)
    }

    private fun one(kit: String, way: Way, screen: String, n: Int, seed: Int) {
        val random = Random(seed * 1_000 + screen.hashCode())
        Gym.open(screen, kit, seed = seed)
        Gym.quietPage()
        OurApp.show(way)
        val fingers = ArrayList<Finger>()
        var last = ""
        repeat(n) {
            val page = Gym.quietPage()
            // A second press on the same thing at once is another test. Fields only become a step when something is typed.
            val possible = page.things.filter { t ->
                t.enabled && t.id != last && "field" !in t.id && t.box.top >= 0 && t.box.bottom < height * 15 / 16 &&
                    !underBubble(t)
            }
            val t = possible.randomOrNull(random) ?: return@repeat
            last = t.id
            Gym.forget()
            val orders = OurApp.orderCount
            val at = SystemClock.uptimeMillis()
            val began = SystemClock.elapsedRealtime()
            // Nobody hits the middle every time.
            val x = t.box.centerX() + t.box.width() * random.nextInt(-20, 21) / 100
            val y = t.box.centerY() + t.box.height() * random.nextInt(-20, 21) / 100
            Phone.tap(x, y)
            val arrived = Phone.until(8_000) { Gym.truth().any { it.kind == "press" || it.kind == "miss" || it.kind == "hold" } }
            val first = Gym.truth().firstOrNull { it.kind == "press" || it.kind == "miss" || it.kind == "hold" }
            val area = t.box.width().toFloat() * t.box.height() / (width.toFloat() * height)
            fingers +=
                Finger(t.id, x.toFloat() / width, y.toFloat() / height, area, arrived && first?.id == t.id, (first?.at ?: at) - at)
            OurApp.seenAfter(began + 150)
            fingers.last().asked = OurApp.answer(orders, x, y)
            fingers.last().told = OurApp.ordersSince(orders).any { it == Order.Missed }
        }
        // Opening the app has no place. A press in a drawing has nothing but its place.
        val steps = OurApp.done().flat.map { it.step }.filter { it.mark != null || it.kind == StepKind.PRESS_PLACE }
        report(kit, way, screen, fingers, steps)
    }

    /** Our bubble lies there. A person would drag it away. */
    private fun underBubble(t: Gym.Thing): Boolean = Ours.windows().any { it.kind == "BubbleView" && Rect.intersects(it.box, t.box) }

    /** Is this the step for that finger? */
    private fun fits(s: Step, f: Finger): Boolean {
        val p = s.mark?.place ?: return hypot((s.values.x ?: 0f) - f.x, ((s.values.y ?: 0f) - f.y) * height / width) < SAME_PLACE
        return f.x in p.left..p.right && f.y in p.top..p.bottom && (p.right - p.left) * (p.bottom - p.top) < f.share * 3 + 0.02f
    }

    private fun report(kit: String, way: Way, screen: String, fingers: List<Finger>, steps: List<Step>) {
        // Steps and fingers come in the same order. A finger without a step was missed, a step without a finger is wrong.
        val arrived = fingers.filter { it.arrived }
        var next = 0
        var right = 0
        val wrong = ArrayList<String>()
        val caught = HashSet<Finger>()
        for (s in steps) {
            val hit = (next until arrived.size).firstOrNull { fits(s, arrived[it]) }
            if (hit == null) {
                wrong += "${s.kind} ${s.mark?.name ?: "${s.values.x} ${s.values.y}"}"
            } else {
                next = hit + 1
                right++
                caught += arrived[hit]
            }
        }
        // After "Press it again" the user goes back first. That isn't part of the task.
        val told = ArrayList<Finger>()
        val back = ArrayList<Finger>()
        val lost = ArrayList<Finger>()
        arrived.forEachIndexed { i, f ->
            if (f in caught) return@forEachIndexed
            val before = arrived.getOrNull(i - 1)
            if (f.told) {
                told += f
            } else if (before != null && (before in told || before in back)) {
                back += f
            } else {
                lost += f
            }
        }
        val line = JSONObject()
            .put("kit", kit).put("way", way.name).put("screen", screen).put("fingers", fingers.size).put("arrived", arrived.size)
            .put("right", right).put("wrong", wrong.size).put("glass", OurApp.ordered { it is Order.Glass && it.on })
            .put("asked", arrived.count { it.asked }).put("told", told.joinToString(" ") { it.id }).put("back", back.joinToString(" ") { it.id })
            .put("lost", lost.joinToString(" ") { it.id })
            .put("notArrived", fingers.filterNot { it.arrived }.joinToString(" ") { it.id })
            .put("wrongSteps", wrong.joinToString("; ")).put("millis", arrived.map { it.millis }.sorted().let { it.getOrNull(it.size / 2) ?: -1 })
        println(line)
        File(Phone.results, "ways.jsonl").appendText("$line\n")
    }

    private companion object {
        /** In widths of the screen: about 7 dp. */
        const val SAME_PLACE = 0.02f
    }
}
