package checks

import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.UntrackedTask
import org.gradle.api.tasks.options.Option
import java.io.File
import java.util.Locale

/**
 * The lab with real apps: fetches the free apps of `config/lab-apps.txt` from F-Droid, puts them on the virtual
 * phone, and repeats everyday tasks in them. No accounts, no logins, only made-up people.
 */
@UntrackedTask(because = "a virtual phone is never the same twice")
abstract class RealAppLab : OnVirtualPhone() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apps: RegularFileProperty

    @get:Input
    @get:Optional
    @get:Option(option = "tests", description = "Only a part, without the streaks: \"part=2/3 only=Notes days=135\". Only the streaks: \"streaks=1\"")
    abstract val which: Property<String>

    override fun test(problems: Problems) {
        val shelf = Shelf(File(home, "build/lab"), logger)
        for (l in apps.get().asFile.readLines()) {
            if (l.isBlank() || l.startsWith("#")) continue
            val (name, version, checksum) = l.split(" ")
            install(shelf.fetch(name, version, checksum))
        }
        adb("shell", "ime", "enable", KEYBOARD)
        adb("shell", "ime", "set", KEYBOARD)
        // The app for messages has to be chosen, like in the settings.
        adb("shell", "cmd", "role", "add-role-holder", "android.app.role.SMS", MESSAGES, "0")
        // The tests put people and messages on the phone, and only the system itself may do that.
        adb("root")
        adb("wait-for-device")

        val settings = which.getOrElse("").split(' ').filter(String::isNotEmpty).map { it.substringBefore('=') to it.substringAfter('=') }
        forgetNotes(STREAKS)
        val onlyStreaks = settings.any { it.first == "streaks" }
        if (settings.isEmpty() || onlyStreaks) play(problems, "StreaksTest", minutes = 240)
        val streaks = notes(STREAKS)
        forgetNotes(LAB)
        if (!onlyStreaks) play(problems, "LabTest", *settings.toTypedArray(), minutes = 600)
        val lab = notes(LAB)
        fetchNotes(File(home, "build/phone").apply { mkdirs() })

        val report = report("lab")
        report.writeText("```text\n${page(streaks, lab)}```\n")
        logger.lifecycle(report.readText())
        val runs = lab.filter { "day" in it }
        val right = runs.count { it["outcome"] == "right" }
        if (runs.isEmpty() && !onlyStreaks) problems.add("not one task was repeated")
        if (right * 100 < runs.size * LEAST) problems.add("only $right of ${runs.size} runs are right, at least $LEAST% have to be")
        problems.stopIfAny("One line for every failure belongs into docs/bench/lab.md: what, why, repaired or not. See $report")
    }

    private fun page(streaks: List<Map<*, *>>, lab: List<Map<*, *>>): String = buildString {
        appendLine(title("REAL APPS"))
        appendLine()
        appendLine("Streaks: five friends, ten different days, then a sixth friend")
        for ((place, of) in streaks.groupBy { "${it["in"]}" }) appendLine("  ${place.padEnd(26)}${count(of)}")
        for (l in streaks.filter { it["outcome"] != "right" }) appendLine("  ${l["in"]}, ${l["day"]}: ${brief(l)}")
        appendLine()
        appendLine("Everyday tasks, each one shown once and repeated on five days")
        val runs = lab.filter { "day" in it }
        for ((app, of) in runs.groupBy { "${it["app"]}" }.toSortedMap()) appendLine("  ${app.padEnd(34)}${count(of)}")
        appendLine("  ${"TOTAL".padEnd(34)}${count(runs)}")
        append(doubts(lab))
        for (l in lab.filter { "trouble" in it && "show" in it }) appendLine("  couldn't be shown: ${l["app"]}, ${l["show"]}: ${l["trouble"]}")
        for (l in runs.filter { it["outcome"] != "right" }) appendLine("  ${l["app"]}, ${l["task"]}, day ${l["day"]}: ${brief(l)}")
    }

    private fun count(of: List<Map<*, *>>): String {
        fun n(what: String) = of.count { it["outcome"] == what }
        val share = if (of.isEmpty()) 0.0 else n("right") * 100.0 / of.size
        return "%3d times  %5.1f%% right  %d wrong".format(Locale.ROOT, of.size, share, n("wrong"))
    }

    private fun brief(l: Map<*, *>): String {
        val more = listOf("asked", "trouble", "wrong", "twice", "nobody wrote to").mapNotNull { k -> l[k]?.takeIf { "$it".isNotEmpty() }?.let { "$k: $it" } }
        return "${l["outcome"]}. ${more.joinToString(", ")}".take(300)
    }

    private companion object {
        const val LAB = "lab.jsonl"
        const val STREAKS = "streaks.jsonl"
        const val MESSAGES = "org.fossify.messages"
        const val KEYBOARD = "rkr.simplekeyboard.inputmethod/.latin.LatinIME"

        /** At least so many runs of a hundred have to be right. */
        const val LEAST = 90
    }
}
