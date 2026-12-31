package checks

import org.gradle.api.GradleException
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
import java.util.zip.ZipFile

/**
 * Apps of all kinds that nobody prepared anything for (`config/wide-apps.txt`). Each one is put on the virtual phone, tried by `WideTest` and
 * taken away again.
 */
@UntrackedTask(because = "a virtual phone is never the same twice")
abstract class WideLab : OnVirtualPhone() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apps: RegularFileProperty

    @get:Input
    @get:Optional
    @get:Option(option = "tests", description = "\"set=1 part=2/10 only=Game tasks=3 seed=1\"")
    abstract val which: Property<String>

    private class App(val name: String, val version: String, val checksum: String, val kind: String)

    override fun test(problems: Problems) {
        val settings = which.getOrElse("").split(' ').filter(String::isNotEmpty).associate { it.substringBefore('=') to it.substringAfter('=') }
        val (part, parts) = (settings["part"] ?: "1/1").split('/').map(String::toInt)
        val set = settings["set"] ?: "1"
        val only = settings["only"]?.toRegex()
        val mine = apps.get().asFile.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split(" ", limit = 5) }
            .filter { it[0] == set && (only == null || only.containsMatchIn("${it[1]} ${it[4]}")) }
            .map { App(it[1], it[2], it[3], it[4]) }.filterIndexed { i, _ -> i % parts == part - 1 }
        val shelf = Shelf(File(home, "build/lab"), logger)
        val keyboard = File(home, "config/lab-apps.txt").readLines().first { it.startsWith(KEYBOARD.substringBefore('/')) }.split(" ")
        install(shelf.fetch(keyboard[0], keyboard[1], keyboard[2]))
        adb("shell", "ime", "enable", KEYBOARD)
        adb("shell", "ime", "set", KEYBOARD)
        adb("root")
        adb("wait-for-device")
        val into = File(home, "build/phone").apply { mkdirs() }
        val all = ArrayList<Map<*, *>>()
        val built = HashMap<String, String>()
        val report = report("wide-set$set-part$part")
        for (a in mine) {
            forgetNotes(NOTES)
            val lines = try {
                val file = shelf.fetch(a.name, a.version, a.checksum)
                built[a.name] = builtWith(file)
                install(file)
                val args = listOf("tasks", "seed").mapNotNull { k -> settings[k]?.let { k to it } } + ("app" to a.name) + ("kind" to a.kind.replace(' ', '_'))
                val said = instrument("WideTest", *args.toTypedArray(), minutes = MINUTES)
                if ("OK (" !in said) File(into, "${a.name}-said.txt").writeText(said)
                val found = notes(NOTES)
                if ("OK (" in said) found else found + mapOf("app" to a.name, "kind" to a.kind, "trouble" to "the test broke: ${said.trim().takeLast(200)}")
            } catch (e: GradleException) {
                listOf(mapOf("app" to a.name, "kind" to a.kind, "trouble" to "${e.message}".take(300)))
            }
            all += lines
            fetchNotes(into)
            adb("shell", "rm", "-rf", "$PLACE/*")
            adb("uninstall", a.name)
            report.writeText("```text\n${page(all, built)}```\n")
        }
        logger.lifecycle(report.readText())
        if (all.none { "day" in it }) problems.add("not one task was repeated")
        problems.stopIfAny("See $report")
    }

    /** Looked up in the file, not guessed. */
    private fun builtWith(file: File): String = ZipFile(file).use { z ->
        val names = z.entries().asSequence().map { it.name }.toList()
        fun has(part: String) = names.any { part in it }
        when {
            has("libflutter.so") -> "Flutter"
            has("index.android.bundle") || has("libreactnative") -> "React Native"
            has("libunity.so") -> "Unity"
            has("libgodot") -> "Godot"
            has("libgdx.so") -> "libGDX"
            has("libSDL2") || has("libmain.so") -> "SDL"
            has("assets/www/") || has("assets/public/") -> "web page"
            has("androidx.compose.ui") -> "Compose"
            else -> "views"
        }
    }

    private fun page(all: List<Map<*, *>>, built: Map<String, String>): String = buildString {
        appendLine(title("APPS OF ALL KINDS"))
        val runs = all.filter { "outcome" in it }
        fun row(name: String, of: List<Map<*, *>>) {
            val n = of.groupingBy { "${it["outcome"]}" }.eachCount()
            append(name.take(28).padEnd(29))
            // A task that wasn't learned would have been repeated three times.
            val unlearned = (n["not learned"] ?: 0) * RUNS
            val whole = of.size - (n["not learned"] ?: 0) + unlearned
            append("%5d%7.1f%%".format(Locale.ROOT, whole, if (whole == 0) 0.0 else (n["right"] ?: 0) * 100.0 / whole))
            for (o in OUTCOMES) append("%12d".format(if (o == "not learned") unlearned else n[o] ?: 0))
            appendLine()
        }
        appendLine("${"".padEnd(29)} runs   right" + OUTCOMES.joinToString("") { it.padStart(12) })
        row("all", runs)
        row("games", runs.filter { "Game" in "${it["kind"]}" || it["kind"] == "Dice" })
        row("everything else", runs.filter { !("Game" in "${it["kind"]}" || it["kind"] == "Dice") })
        for ((k, of) in runs.groupBy { built["${it["app"]}"] ?: "?" }.toSortedMap()) row("built with $k", of)
        appendLine()
        for ((app, of) in runs.groupBy { "${it["app"]}" }) row(app, of)
        appendLine()
        for (l in all.filter { it["outcome"] != "right" }) {
            val more = listOf("task", "day", "outcome", "learned", "steps", "asked", "strange", "trouble", "why", "result", "way").mapNotNull { k ->
                l[k]?.takeIf { "$it".isNotEmpty() && it != "[]" }?.let { "$k: ${"$it".take(if (k == "why") 700 else 170)}" }
            }
            appendLine("${l["app"]} ${more.joinToString(", ")}")
        }
    }

    private companion object {
        const val NOTES = "wide.jsonl"
        const val PLACE = "/sdcard/Android/data/com.zqh7y.showonce/files/e2e"
        const val KEYBOARD = "rkr.simplekeyboard.inputmethod/.latin.LatinIME"
        const val MINUTES = 20L
        const val RUNS = 3
        val OUTCOMES = listOf("right", "asked", "gave up", "not done", "left out", "wrong", "not learned", "trouble")
    }
}
