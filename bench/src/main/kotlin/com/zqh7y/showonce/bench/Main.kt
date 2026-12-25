package com.zqh7y.showonce.bench

import com.zqh7y.showonce.bench.evil.evilSet
import com.zqh7y.showonce.bench.pages.Draw
import com.zqh7y.showonce.bench.pages.Fresh
import com.zqh7y.showonce.bench.pages.Lang
import com.zqh7y.showonce.bench.pages.Template
import com.zqh7y.showonce.bench.pages.Templates
import com.zqh7y.showonce.bench.pages.Third
import com.zqh7y.showonce.bench.pages.Toolkit
import com.zqh7y.showonce.brain.BrainConfig
import java.io.File
import java.time.LocalDate
import kotlin.random.Random
import kotlin.system.exitProcess

private const val TARGET = 95.0

private fun git(vararg args: String): String =
    runCatching { ProcessBuilder("git", *args).start().inputStream.bufferedReader().readText().trim() }.getOrDefault("?")

private fun head(name: String, r: Report, note: String = ""): String =
    "BRAIN BENCHMARK   ${LocalDate.now()}   commit ${git(
        "rev-parse",
        "--short",
        "HEAD",
    )}   set=$name   config v${BrainConfig().version}$note   ${r.millis} ms\n"

private fun show(name: String, r: Report): String = head(name, r) + r.table()

fun main(args: Array<String>) {
    val mode = args.firstOrNull() ?: "short"
    val filter = args.getOrNull(1)
    when (mode) {
        // Part of `verify`: a few hundred cases of both halves. One wrong press is a red build.
        "short" -> {
            val r = Report.run("short", CaseMaker.cases(CaseMaker.tuningPages, 6, 6) + CaseMaker.cases(CaseMaker.holdoutPages, 6, 6), RealBrain())
            println(head("short", r) + r.line("TOTAL"))
            stopIfWrong(listOf(r))
            if (r.right < TARGET - 3) fail("Only ${"%.1f".format(r.right)}% right")
        }

        "full" -> full()

        // Pages kept for later. Only the first look at it is fair, so it writes down what came out and never overwrites it.
        "fresh" -> fresh()

        // For work on the brain: looks only at the tuning half.
        "why" -> {
            val set = args.getOrNull(3) ?: "tuning"
            val r = Report.run(set, CaseMaker.cases(checkNotNull(sets[set]) { "Unknown: $set" }, 12, 12), RealBrain())
            println(show(set, r))
            println(r.questions())
            val asked = r.judged.filter { it.outcome == Outcome.ASKED && (filter == null || filter in it.case.change || filter in it.case.name) }
            println(r.wrong.joinToString("\n") { "WRONG " + Report.describe(it) })
            if (args.getOrNull(4) ==
                "dump"
            ) {
                (r.wrong + asked).take(4).forEach {
                    println(Report.dump(it.case.shown, "SHOWN ${it.case.name}") + Report.dump(it.case.now, "NOW ${it.case.change}"))
                }
            }
            println(
                asked.filter { it.case.truth is Truth.Press }.groupingBy { j ->
                    val a = j.case.shown.nodes[j.case.pressed]
                    val b = j.case.now.nodes[(j.case.truth as Truth.Press).nodes.min()]
                    "${j.case.name.substringBefore(" /")} ${a.role}>${b.role} ${a.text ?: a.description} > ${b.text ?: b.description}"
                }.eachCount().entries.sortedByDescending { it.value }.take(60).joinToString("\n") { "PAIR %3d %s".format(it.value, it.key) },
            )
            println(asked.shuffled(kotlin.random.Random(1)).take(args.getOrNull(2)?.toInt() ?: 14).joinToString("\n") { "ASKED " + Report.describe(it) })
        }

        // Cases made to fool the brain.
        "evil" -> {
            val r = Report.run("evil", evilSet, RealBrain())
            println(show("evil", r))
            println(
                r.wrong.filter {
                    filter == null || filter in it.case.change || filter in it.case.name
                }.joinToString("\n") { "WRONG " + Report.describe(it) },
            )
            println(r.judged.filter { it.outcome == Outcome.ASKED }.joinToString("\n") { "ASKED " + Report.describe(it) })
        }

        // Pages of real apps, see [Real].
        "real" -> {
            val cases = Real.cases().filter { filter == null || filter in it.change || filter in it.name }
            val r = Report.run("real", cases, RealBrain())
            println(show("real", r))
            println(r.questions())
            println("Simple brain: " + Report.run("real, simple brain", cases, SimpleBrain).line("TOTAL"))
            println("Pages: " + Real.pages.map { (app, pages) -> "$app ${pages.size}" }.joinToString())
            println(r.wrong.take(args.getOrNull(2)?.toInt() ?: 20).joinToString("\n") { "WRONG " + Report.describe(it) })
            println(
                r.judged.filter { it.outcome == Outcome.ASKED }.shuffled(Random(1)).take(args.getOrNull(2)?.toInt() ?: 20).joinToString("\n") {
                    "ASKED " +
                        Report.describe(it)
                },
            )
        }

        // Prints made-up pages as text, to check that they look like real ones. The brain isn't asked anything.
        "pages" -> for (t in Templates.all + Fresh.all + Third.all) if (filter == null || filter in t.name) println(drawAsText(t))

        // A show that was written down on a virtual phone, sign by sign.
        "replay" -> replay(checkNotNull(filter) { "which file?" })

        // A task and a show of one more friend: would the friend join the others?
        "join" -> joins(checkNotNull(filter) { "which task?" }, args[2])

        // The task and the last pages of a run that stopped there with a question.
        "ask" -> askAgain(checkNotNull(filter) { "which task?" }, args[2], args.getOrNull(3)?.toInt())

        "tune" -> Tune.run()

        else -> fail("Unknown: $mode")
    }
}

private fun drawAsText(t: Template): String = Lang.entries.zip(
    listOf(Toolkit.CLASSIC, Toolkit.COMPOSE, Toolkit.FLUTTER),
).joinToString("\n") { (language, kit) ->
    val page = t.make(Random(t.name.hashCode())).apply {
        lang = language
        toolkit = kit
    }
    val drawn = Draw(page).draw()
    val secrets = page.root.all().mapNotNull { it.secret }.toList()
    val lost = secrets.filter { drawn.nodes(it).isEmpty() }
    Report.dump(drawn.screen, "PAGE ${t.name} $language $kit   buttons: ${secrets.size}, below the edge of the screen: $lost")
}

private val sets = mapOf("tuning" to CaseMaker.tuningPages, "holdout" to CaseMaker.holdoutPages, "fresh" to CaseMaker.freshPages)

private fun fresh() {
    val cases = CaseMaker.cases(CaseMaker.freshPages, 12, 12)
    val real = Report.run("fresh", cases, RealBrain())
    val simple = Report.run("fresh, simple brain", cases, SimpleBrain)
    val text = buildString {
        append(show("fresh", real))
        appendLine()
        appendLine("Simple brain: " + simple.line("TOTAL"))
        appendLine("Page types: " + CaseMaker.freshPages.joinToString { it.name })
        appendLine("Different screens: ${cases.map { it.shown }.distinct().size}, cases: ${cases.size}")
    }
    println(text)
    val first = File("docs/bench/brain-fresh-first-look.md")
    if (!first.exists()) first.writeText("```text\n$text```\n")
    println(real.wrong.take(25).joinToString("\n") { "WRONG " + Report.describe(it) })
}

private fun full() {
    val tuning = CaseMaker.cases(CaseMaker.tuningPages, 12, 12)
    val holdout = CaseMaker.cases(CaseMaker.holdoutPages, 12, 12)
    val fresh = Report.run("fresh", CaseMaker.cases(CaseMaker.freshPages, 12, 12), RealBrain())
    val real = Report.run("holdout", holdout, RealBrain())
    val simple = Report.run("holdout, simple brain", holdout, SimpleBrain)
    val known = Report.run("tuning", tuning, RealBrain())
    val text = buildString {
        append(show("holdout", real))
        appendLine()
        appendLine("Fresh pages:  " + fresh.line("TOTAL"))
        appendLine("Tuning half:  " + known.line("TOTAL"))
        appendLine("Simple brain: " + simple.line("TOTAL"))
        appendLine("Page types in the holdout: " + CaseMaker.holdoutPages.joinToString { it.name })
        appendLine("Different screens: ${(tuning + holdout).map { it.shown }.distinct().size}, cases: ${tuning.size + holdout.size}")
    }
    println(text)
    File("docs/bench").mkdirs()
    File("docs/bench/${LocalDate.now()}-brain.md").writeText("```text\n$text```\n")
    stopIfWrong(listOf(real, fresh, known))
}

private fun stopIfWrong(reports: List<Report>) {
    val wrong = reports.flatMap { it.wrong }
    if (wrong.isEmpty()) return
    println(wrong.take(10).joinToString("\n") { Report.describe(it) })
    fail("${wrong.size} wrong presses")
}

private fun fail(why: String): Nothing {
    println("RED: $why")
    exitProcess(1)
}
