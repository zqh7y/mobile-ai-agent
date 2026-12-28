package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.service.read.ScreenReader
import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * Walks through real apps like a child with a phone and keeps every new page, the way our service reads it (task 2.4). With them
 * the brain is tried out on the PC. It tests nothing itself, so it needs `-e collect yes`.
 *
 * `-e apps org.fossify.clock,org.tasks -e steps 60 -e seed 1`
 */
class CollectTest {
    private val out = File(Phone.results, "pages").apply { mkdirs() }

    @Test
    fun walk() {
        if (Phone.args.getString("collect") != "yes") return
        val steps = Phone.args.getString("steps", "60").toInt()
        val chance = Random(Phone.args.getString("seed", "1").toInt())
        val service = OurApp.service
        val reader = ScreenReader(service, SystemClock::elapsedRealtime) { service.serviceInfo = service.serviceInfo }
        for (app in Phone.args.getString("apps", "").split(",")) {
            val known = HashSet<String>()
            val pressed = HashMap<String, Int>()
            val file = File(out, "$app.jsonl")
            var first: String? = null
            var pages = 0
            try {
                Finger(app).opens()
                repeat(steps) {
                    SystemClock.sleep(900)
                    val s = reader.read().screen
                    // Still coming, or a page that Android hides.
                    if (s.hidden || s.nodes.count { it.visible } < FEW) return@repeat
                    if (s.packageName != app) {
                        // It led out of the app. A dialog of the phone is closed with "back" as well.
                        Phone.back()
                        SystemClock.sleep(1_500)
                        if (!Phone.isInFront(app)) Finger(app).opens()
                        return@repeat
                    }
                    val shape = shape(s)
                    if (first == null) first = shape
                    if (known.add(shape)) {
                        file.appendText(json.encodeToString(s) + "\n")
                        pages++
                    }
                    step(s, pressed, chance, isFirst = shape == first)
                }
            } catch (e: IllegalStateException) {
                println("COLLECT $app: ${e.message?.take(200)}")
            }
            println("COLLECT $app: $pages pages")
            Phone.home()
        }
    }

    /** Whatever was pressed least, by chance. Sometimes back, sometimes further down. */
    private fun step(s: Screen, pressed: HashMap<String, Int>, chance: Random, isFirst: Boolean) {
        val all = s.nodes.indices.filter { i ->
            val n = s.nodes[i]
            n.clickable && n.enabled && n.visible && n.box.width > 0 && n.box.height > 0 && n.box.centerX in 0 until s.width &&
                n.box.centerY in 0 until s.height
        }
        val dice = chance.nextInt(10)
        if (all.isEmpty() || dice < 2 && !isFirst) {
            Phone.back()
        } else if (dice == 2 && s.nodes.any { it.scrollable }) {
            Phone.swipe(s.width / 3, s.height * 3 / 4, s.width / 3, s.height / 3, 400)
        } else {
            val names = all.associateWith { i -> "${s.title}/${s.nodes[i].viewId}/${words(s, i)}" }
            val least = names.values.minOf { pressed[it] ?: 0 }
            val i = names.filterValues { (pressed[it] ?: 0) == least }.keys.random(chance)
            pressed.merge(names.getValue(i), 1, Int::plus)
            Phone.tap(s.nodes[i].box.centerX, s.nodes[i].box.centerY)
            if (s.nodes[i].editable) Phone.shell("input text milk")
        }
    }

    private fun words(s: Screen, i: Int): String = (sequenceOf(i) + s.below(i)).firstNotNullOfOrNull { s.nodes[it].text ?: s.nodes[it].description }.orEmpty()

    /** Two pages that differ only in numbers and in how far they are scrolled are the same page. */
    private fun shape(s: Screen): String = s.nodes.filter { it.visible }.map { n ->
        "${n.role}${n.viewId}${n.checked}${n.selected}${(n.text ?: n.description).orEmpty().filterNot(Char::isDigit)}"
    }.distinct().sorted().joinToString("|") + s.windows.size

    private companion object {
        val json = Json { encodeDefaults = false }
        const val FEW = 6
    }
}
