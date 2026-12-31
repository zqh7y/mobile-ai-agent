package com.zqh7y.showonce.bench

import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.NewLines
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.WatchMind
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/** Plays a show again that was written down on a virtual phone, and prints what the watcher thinks at every moment. */
internal fun replay(file: String, way: Way = Way.BOTH) {
    val mind = WatchMind(ShowContext("com.zqh7y.showonce", setOf("com.android.fakesystemapp"), LocalDate.of(2026, 12, 25)), WordHash("e2e"), way = way)
    var old = emptySet<String>()
    for (line in File(file).readLines().filter { it.isNotBlank() }) {
        val s = Json.decodeFromString<Sign>(line)
        val orders = mind.on(s).joinToString(" ") { o ->
            when (o) {
                is Order.Count -> "count ${o.steps}"
                is Order.Which -> "which ${o.names}"
                else -> o.toString()
            }
        }
        println("${s.at} ${told(s, old)}${if (orders.isEmpty()) "" else "   -> $orders"}")
        if (s is Sign.Seen) old = words(s)
    }
    for (step in mind.finish()) println("${step.kind} ${step.mark?.name ?: step.values.appName ?: ""} ${Sentences.of(step)}")
}

/**
 * For many shows at once: would the user hear at the end that his last press may be missing, and how often did he hear "I missed that"?
 * @param quick he presses "Done" so many milliseconds after his last finger. Null is whenever he did it then.
 */
internal fun ends(files: List<String>, quick: Long? = null) {
    var lost = 0
    for (file in files) {
        val mind = WatchMind(ShowContext("com.zqh7y.showonce", setOf("com.android.fakesystemapp"), LocalDate.of(2026, 12, 25)), WordHash("e2e"))
        var missed = 0
        var asked = 0
        val signs = File(file).readLines().filter { it.isNotBlank() }.map { Json.decodeFromString<Sign>(it) }
        val last = signs.lastOrNull { it is Sign.Down || it is Sign.OnGlass || it is Sign.Typed || it is Sign.SystemKey }?.at ?: 0
        for (s in signs) {
            if (quick == null || s.at <= last + quick) {
                mind.on(s).forEach {
                    if (it == Order.Missed) {
                        missed++
                    } else if (it is Order.Which) {
                        asked++
                    }
                }
            }
        }
        val steps = mind.finish()
        if (mind.isEndLost) lost++
        println(
            "${if (mind.isEndLost) "LOST" else "fine"} missed $missed, asked $asked, ${steps.size} steps, ends with ${steps.lastOrNull()?.let(
                Sentences::of,
            )}: $file",
        )
    }
    println("$lost of ${files.size} shows end with a press that nobody understood")
}

/** Would the steps of this show join a group of this task? Tells which step is different. */
internal fun joins(task: String, show: String) {
    val t = Json.decodeFromString<Task>(File(task).readText())
    val mind = WatchMind(ShowContext("com.zqh7y.showonce", setOf("com.android.fakesystemapp"), LocalDate.of(2026, 12, 25)), WordHash("e2e"))
    File(show).readLines().filter { it.isNotBlank() }.forEach { mind.on(Json.decodeFromString<Sign>(it)) }
    val steps = mind.finish()
    println("joins: ${Groups.join(t, steps)?.groups?.map { g -> g.members.map { it.name } }}")
    val own = steps.filter { it.kind != StepKind.OPEN_APP }
    for ((s, o) in t.steps.filter { it.group != null }.zip(own)) println("${Groups.alike(s, o)}\n   $s\n   $o")
}

/** Asks the brain again about the pages on which a run stopped on a virtual phone. */
internal fun askAgain(task: String, pages: String, only: Int?) {
    val t = Json.decodeFromString<Task>(File(task).readText())
    val hash = WordHash(t.salt)
    val finder = Finder()
    val looks = File(pages).readLines().filter { it.isNotBlank() }.map { Look(Json.decodeFromString<Screen>(it)) }
    for ((k, look) in looks.withIndex()) {
        println(
            "== page $k ${look.screen.packageName} ${look.screen.nodes.size} nodes, ${look.screen.nodes.mapNotNull {
                it.text ?: it.description
            }.filter { it.isNotBlank() }.take(8)}",
        )
        for ((i, f) in t.flat.withIndex()) {
            val step = f.step
            val mark = step.mark ?: continue
            if (only != null && only != i) continue
            println(
                "-- step $i ${step.kind} ${mark.role} id=${mark.viewId} text=${mark.text} desc=${mark.description} title=${mark.title} row=${mark.row?.name} exact=${mark.exact} doubles=${mark.doubles} line=${mark.line}",
            )
            val answer = finder.find(look, step, hash)
            println("   " + answer.toString().take(300))
            if (answer is Answer.Found) {
                val new = NewLines.of(look, answer.node, step, hash).map { it.line }
                println("   new here: $new, perhaps: ${Guard.perhaps(look, answer.node)}, fine: ${step.doubt?.fine}")
            }
            finder.explain(look, step, mark, hash).forEach { println("   $it") }
        }
    }
}

/**
 * The same thing was shown on many days and phones. Every show is taken as the task, and the pages of the next recording with that name as a
 * later day: how often would a new sentence at a button hold the press?
 */
internal fun days(files: List<String>) {
    val hash = WordHash("e2e")
    val finder = Finder()
    var pairs = 0
    var presses = 0
    val held = ArrayList<String>()
    fun signs(f: String) = File(f).readLines().filter { it.isNotBlank() }.map { Json.decodeFromString<Sign>(it) }
    for ((_, all) in files.groupBy { File(it).name.replace(Regex("^\\d+-|-\\d+(?=-show)"), "") }) {
        for ((a, b) in all.zipWithNext().take(FEW_DAYS)) {
            val mind = WatchMind(ShowContext("com.zqh7y.showonce", setOf("com.android.fakesystemapp"), LocalDate.of(2026, 12, 25)), hash)
            signs(a).forEach { mind.on(it) }
            val looks = signs(b).filterIsInstance<Sign.Seen>().map { Look(it.screen) }
            pairs++
            var from = 0
            for (s in mind.finish().filter { it.mark != null && it.kind != StepKind.TYPE }) {
                val at = (from until looks.size).firstOrNull { finder.find(looks[it], s, hash) is Answer.Found } ?: continue
                from = at
                val n = (finder.find(looks[at], s, hash) as Answer.Found).node
                presses++
                NewLines.of(looks[at], n, s, hash).firstOrNull()?.let { held += "${s.mark?.name}: ${it.line}   ($b)" }
            }
        }
    }
    println("$pairs days, $presses presses, ${held.size} held")
    held.groupingBy { it.substringBefore("   (") }.eachCount().entries.sortedByDescending { it.value }.forEach { println("  ${it.value} $it") }
}

private const val FEW_DAYS = 12

private fun words(s: Sign.Seen) = s.screen.nodes.mapNotNull { it.text ?: it.description }.toSet()

private fun told(s: Sign, old: Set<String>): String = when (s) {
    is Sign.Seen ->
        "seen +${s.until - s.at} ${s.screen.packageName} ${s.screen.nodes.size} nodes, " +
            "windows ${s.screen.windows.joinToString("") {
                it.kind.name.take(2).lowercase()
            }}${if (s.hides) ", hides" else ""}, lag ${s.lag}, new ${(words(s) - old).take(6)}"

    is Sign.OnGlass -> "glass ${s.touch.kind} ${s.touch.x},${s.touch.y} ${s.touch.millis} ms"

    is Sign.Clicked -> "clicked ${s.node} ${if (s.hold) "hold" else ""}"

    is Sign.Typed -> "typed ${s.node} ${s.text}"

    else -> s.toString()
}
