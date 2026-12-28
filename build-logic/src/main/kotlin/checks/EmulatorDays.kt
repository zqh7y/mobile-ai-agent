package checks

import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.UntrackedTask
import java.io.File
import java.util.Locale

/** A table of the days on which a task was repeated in the practice app. */
@UntrackedTask(because = "a virtual phone is never the same twice")
abstract class EmulatorDays : OnVirtualPhone() {
    /** "short" or "full". */
    @get:Input
    abstract val days: Property<String>

    /** Other test classes that have to be green as well. */
    @get:Input
    abstract val others: ListProperty<String>

    override fun test(problems: Problems) {
        for (c in others.get()) play(problems, c)
        val lines = liveThrough(problems)
        fetchNotes(File(home, "build/phone").apply { mkdirs() })
        val report = report("days-${days.get()}")
        report.writeText("```text\n${table(lines)}${doubts(notes(FILE))}```\n")
        logger.lifecycle(report.readText())

        val wrong = lines.filter { it["outcome"] == "wrong" }
        for (l in wrong) problems.add("pressed something wrong: ${brief(l)}")
        for (l in lines) if (l["outcome"] !in OUTCOMES) problems.add("couldn't be tried: ${brief(l)}")
        val right = lines.count { it["outcome"] == "right" }
        if (lines.isEmpty()) problems.add("not one day was tried")
        if (right * 100 < lines.size * LEAST) problems.add("only $right of ${lines.size} days are right, at least $LEAST% have to be")
        problems.stopIfAny("Find the reason, don't try again until it is green. See $report")
    }

    /** All days in pieces, so that a hanging phone doesn't cost all of them. */
    private fun liveThrough(problems: Problems): List<Map<*, *>> {
        val all = ArrayList<Map<*, *>>()
        forgetNotes(FILE)
        var from = 0
        while (true) {
            val said = instrument("ScenarioTest", "set" to days.get(), "from" to "$from", "to" to "${from + PIECE}")
            val now = notes(FILE).filter { "outcome" in it }
            if (now.size == all.size) {
                // After the last day there is nothing left to do, and the test says so. Everything else is a reason to look.
                if ("OK (" !in said) problems.add("after ${all.size} days the phone said: ${said.trim().takeLast(SAID)}")
                return all
            }
            all.clear()
            all += now
            logger.lifecycle("${all.size} days: ${all.groupingBy { it["outcome"] }.eachCount()}")
            from += PIECE
        }
    }

    private fun table(all: List<Map<*, *>>): String = buildString {
        appendLine(title("TEST DAYS   set=${days.get()}"))
        appendLine(ROW.format("change", "days", "right", "asked", "wrong"))
        fun line(name: String, of: List<Map<*, *>>) {
            fun part(what: String) = "%.1f%%".format(Locale.ROOT, of.count { it["outcome"] == what } * 100.0 / of.size)
            appendLine(ROW.format(name, "${of.size}", part("right"), part("asked"), "${of.count { it["outcome"] == "wrong" }}"))
        }
        val changes = all.groupBy { "${it["change"]}".replace('_', ' ').ifEmpty { "nothing changed" } }.toSortedMap()
        for ((change, of) in changes) line(change, of)
        if (all.isNotEmpty()) line("TOTAL", all)
        appendLine()
        val leftAlone = all.count { it["outcome"] == "right" && "${it["result"]}".startsWith("Stopped") }
        appendLine("On $leftAlone of the right days asking or leaving it alone was the right thing.")
        val looked = all.count { it["looked"] == true }
        if (looked > 0) appendLine("On $looked days it opened the right chat, went back to look for a second person with this name, and opened it again.")
        val rest = all.filter { it["outcome"] != "right" }
        if (rest.isNotEmpty()) appendLine("Not right:")
        for (l in rest) appendLine("  ${brief(l)}")
    }

    private fun brief(l: Map<*, *>): String {
        val day = listOf("n", "screen", "kit", "change", "seed", "lang").joinToString(" ") { "${l[it]}" }
        return "$day: ${l["outcome"]}, asked \"${l["asked"] ?: ""}\", pressed ${l["pressed"] ?: ""}, ended ${l["result"] ?: ""} ${l["trouble"] ?: ""}".trimEnd()
    }

    private companion object {
        const val FILE = "days.jsonl"
        const val ROW = "%-30s%6s%9s%9s%8s"

        /** At least so many days of a hundred have to be right. */
        const val LEAST = 95
        const val PIECE = 20
        const val SAID = 1500
        val OUTCOMES = setOf("right", "asked", "wrong")
    }
}
