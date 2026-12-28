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

private const val EVIL_TARGET = 85.0

private fun git(vararg args: String): String =
    runCatching { ProcessBuilder("git", *args).start().inputStream.bufferedReader().readText().trim() }.getOrDefault("?")

/** With a plus when something in the brain or in the cases isn't committed yet. */
private fun commit(): String =
    git("rev-parse", "--short", "HEAD") + if (git("status", "--porcelain", "--", "core", "bench").isEmpty()) "" else "+changes"

private fun head(name: String, r: Report, note: String = ""): String =
    "BRAIN BENCHMARK   ${LocalDate.now()}   commit ${commit()}   set=$name   config v${BrainConfig().version}$note   ${r.millis} ms\n"

private fun show(name: String, r: Report): String = head(name, r) + r.table()

fun main(args: Array<String>) {
    val mode = args.firstOrNull() ?: "short"
    val filter = args.getOrNull(1)
    when (mode) {
        // Part of `verify`: a few hundred cases of both halves. One wrong press is a red build.
        "short" -> {
            val r = Report.run("short", CaseMaker.cases(CaseMaker.tuningPages, 6, 6) + CaseMaker.cases(CaseMaker.holdoutPages, 6, 6), RealBrain())
            val evil = Report.run("evil", evilSet, RealBrain())
            val films = Films.run(CaseMaker.tuningPages + CaseMaker.holdoutPages, 1)
            println(head("short", r) + r.line("TOTAL") + "\n" + evil.line("evil set") + "\n\n" + Films.table(films))
            stop(problems(r to TARGET - 3, evil to EVIL_TARGET) + Films.problems(films, Films.lowestShort))
        }

        "full" -> full()

        // Pages kept for later. Only the first look at it is fair, so it writes down what came out and never overwrites it.
        "fresh" -> exam("fresh", CaseMaker.freshPages, "brain-fresh-first-look")

        // The last closed set. It is opened once, at the end of phase 3, so it wants to hear that you mean it.
        "third" -> {
            if (filter != "open") fail("The third set is opened once, at the end of phase 3: ./gradlew :bench:run --args='third open'")
            exam("third", CaseMaker.thirdPages, "brain-third-first-look")
        }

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

        // The same pages, but they change while the brain looks at them.
        "films" -> {
            val r = Films.run(CaseMaker.tuningPages + CaseMaker.holdoutPages + CaseMaker.freshPages, 3)
            println(head("over time", r) + Films.table(r))
            println(r.wrong.joinToString("\n") { "WRONG " + Report.describe(it) })
            println(r.judged.filter { it.outcome == Outcome.ASKED }.take(filter?.toInt() ?: 20).joinToString("\n") { "ASKED " + Report.describe(it) })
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

        // A file with the names of many recordings of the same shows: how often is there a new sentence at a button?
        "days" -> days(File(checkNotNull(filter) { "which list?" }).readLines().filter { it.isNotBlank() })

        // A file with the names of many recordings: how often would the user hear that the end may be missing?
        "ends" -> ends(File(checkNotNull(filter) { "which list?" }).readLines().filter { it.isNotBlank() }, args.getOrNull(2)?.toLong())

        // A task and a show of one more friend: would the friend join the others?
        "join" -> joins(checkNotNull(filter) { "which task?" }, args[2])

        // The task and the last pages of a run that stopped there with a question.
        "ask" -> askAgain(checkNotNull(filter) { "which task?" }, args[2], args.getOrNull(3)?.toInt())

        "tune" -> {
            val text = "BRAIN TUNING   ${LocalDate.now()}   commit ${commit()}   set=tuning\n" + Tune.run()
            File("docs/bench").mkdirs()
            File("docs/bench/${LocalDate.now()}-tune.md").writeText("```text\n$text```\n")
        }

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

/** A set that was closed until now. The first look is written down and never changed again. */
private fun exam(name: String, pages: List<Template>, file: String) {
    val cases = CaseMaker.cases(pages, 12, 12)
    val real = Report.run(name, cases, RealBrain())
    val simple = Report.run("$name, simple brain", cases, SimpleBrain)
    val text = buildString {
        append(show(name, real))
        appendLine()
        appendLine("Simple brain: " + simple.line("TOTAL"))
        appendLine("Page types: " + pages.joinToString { it.name })
        appendLine("Different screens: ${cases.map { it.shown }.distinct().size}, cases: ${cases.size}")
    }
    println(text)
    if (!writeOnce(File("docs/bench/$file.md"), text)) println("$file.md stays as it is: it holds the first look.")
    println(real.wrong.take(25).joinToString("\n") { "WRONG " + Report.describe(it) })
}

/** False when there is a result already. */
internal fun writeOnce(file: File, text: String): Boolean {
    if (file.exists()) return false
    file.absoluteFile.parentFile.mkdirs()
    file.writeText("```text\n$text```\n")
    return true
}

private fun full() {
    val tuning = CaseMaker.cases(CaseMaker.tuningPages, 12, 12)
    val holdout = CaseMaker.cases(CaseMaker.holdoutPages, 12, 12)
    val fresh = Report.run("fresh", CaseMaker.cases(CaseMaker.freshPages, 12, 12), RealBrain())
    val real = Report.run("holdout", holdout, RealBrain())
    val simple = Report.run("holdout, simple brain", holdout, SimpleBrain)
    val known = Report.run("tuning", tuning, RealBrain())
    val evil = Report.run("evil", evilSet, RealBrain())
    val films = Films.run(CaseMaker.tuningPages + CaseMaker.holdoutPages + CaseMaker.freshPages, 3)
    // Pages of real apps are only there when somebody collected them on a virtual phone.
    val apps = Report.run("real apps", Real.cases(Real::isHoldout), RealBrain())
    val appsKnown = Report.run("real apps, tuning", Real.cases { !Real.isHoldout(it) }, RealBrain())
    val text = buildString {
        append(show("holdout", real))
        appendLine(evil.line("evil set"))
        appendLine()
        appendLine("Fresh pages:  " + fresh.line("TOTAL"))
        appendLine("Tuning half:  " + known.line("TOTAL"))
        appendLine("Simple brain: " + simple.line("TOTAL"))
        appendLine("Simple brain: " + Report.run("evil, simple brain", evilSet, SimpleBrain).line("evil set"))
        if (Real.pages.isEmpty()) {
            appendLine("Real apps:    no pages collected yet")
        } else {
            appendLine("Real apps:    " + apps.line("holdout"))
            appendLine("Real apps:    " + appsKnown.line("tuning"))
        }
        appendLine("Page types in the holdout: " + CaseMaker.holdoutPages.joinToString { it.name })
        appendLine("Different screens: ${(tuning + holdout).map { it.shown }.distinct().size}, cases: ${tuning.size + holdout.size}")
        appendLine()
        append(head("over time", films) + Films.table(films))
        appendLine()
        append(show("evil", evil))
    }
    println(text)
    File("docs/bench").mkdirs()
    File("docs/bench/${LocalDate.now()}-brain.md").writeText("```text\n$text```\n")
    stop(problems(real to TARGET, evil to EVIL_TARGET, fresh to null, known to null, apps to null, appsKnown to null) + Films.problems(films, Films.lowestFull))
}

/** What makes the build red: one wrong press anywhere, or fewer right ones than the set asks for. */
internal fun problems(vararg reports: Pair<Report, Double?>): List<String> = reports.flatMap { (r, target) ->
    val wrong = r.wrong
    listOfNotNull(
        "${r.name}: ${wrong.size} wrong presses\n${wrong.take(10).joinToString("\n") { Report.describe(it) }}".takeIf { wrong.isNotEmpty() },
        target?.let { "${r.name}: only ${"%.1f".format(r.right)}% right, it has to be $it%" }?.takeIf { r.right < checkNotNull(target) },
    )
}

private fun stop(problems: List<String>) {
    if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
}

private fun fail(why: String): Nothing {
    println("RED: $why")
    exitProcess(1)
}
