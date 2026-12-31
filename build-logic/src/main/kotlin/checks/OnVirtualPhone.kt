package checks

import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.time.LocalDate
import java.util.Properties
import java.util.concurrent.TimeUnit

/**
 * Tests on a virtual phone. Installs the app, the practice app and the tests, lets them run there, and
 * writes a page about it. It never touches a real phone. When several virtual phones are running, `ANDROID_SERIAL` names one.
 */
abstract class OnVirtualPhone : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val app: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val gym: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val tests: RegularFileProperty

    /** Where Android's tools are. */
    @get:Input
    @get:Optional
    abstract val sdk: Property<String>

    /** Which virtual phone, by the name that `adb devices` tells. */
    @get:Input
    @get:Optional
    abstract val serial: Property<String>

    @get:Internal
    abstract val root: DirectoryProperty

    init {
        group = "verification"
    }

    private lateinit var adb: List<String>

    @get:Internal
    protected val home: File get() = root.get().asFile

    @TaskAction
    fun run() {
        val tools = (sdk.orNull ?: sdkOfThisComputer())?.let { File(it, "platform-tools") }
        val tool = tools?.listFiles()?.firstOrNull { it.nameWithoutExtension == "adb" }?.path ?: "adb"
        // A real phone has another name. It is never touched, even when it is the only one.
        val running = shell(listOf(tool, "devices"), 60).lines().filter { it.startsWith("emulator-") && it.trim().endsWith("\tdevice") }
            .map { it.substringBefore('\t') }
        val phone = running.firstOrNull { it == serial.getOrElse(it) }
            ?: throw GradleException("No virtual phone is running${serial.map { " that is called $it" }.getOrElse("")}. Start one first (docs/building.md).")
        adb = listOf(tool, "-s", phone)

        val lock = File(home, if (phone == FIRST) "build/emulator.lock" else "build/$phone.lock").apply { parentFile.mkdirs() }
        if (lock.exists() && System.currentTimeMillis() - lock.lastModified() < TimeUnit.HOURS.toMillis(3)) {
            throw GradleException("Somebody uses the virtual phone: \"${lock.readText().trim()}\". If nobody does, delete $lock")
        }
        lock.writeText("gradle $name\n")
        try {
            openUp()
            comeToRest()
            listOf(app, gym, tests).forEach { install(it.get().asFile) }
            // The keyboard of the phone also comes when the computer has one.
            adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "1")
            test(Problems(name))
        } finally {
            lock.delete()
        }
    }

    protected abstract fun test(problems: Problems)

    /** Some virtual phones hide the notes of the tests from the computer as long as it isn't root. Real phones never allow that. */
    private fun openUp() {
        if (ROOT in adb("shell", "id")) return
        adb("root")
        val end = System.nanoTime() + TimeUnit.MINUTES.toNanos(2)
        while (ROOT !in adb("shell", "id")) {
            if (System.nanoTime() > end) throw GradleException("This virtual phone can't be opened up for the tests. Take one without Google Play.")
            Thread.sleep(1_000)
        }
    }

    /**
     * In its first minutes a virtual phone starts so many programs that everything stands still for seconds, also drawing the
     * smallest window. Nobody uses a phone like that. So the tests wait until there is less to do than it has processors.
     */
    private fun comeToRest() {
        val processors = adb("shell", "nproc").trim().toDoubleOrNull() ?: return
        val began = System.nanoTime()
        fun busy() = adb("shell", "cat", "/proc/loadavg").substringBefore(' ').toDoubleOrNull() ?: 0.0
        val first = busy()
        var last = first
        while (last > processors && System.nanoTime() - began < TimeUnit.MINUTES.toNanos(REST)) {
            Thread.sleep(5_000)
            last = busy()
        }
        val seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - began)
        logger.lifecycle("The phone has $processors processors and was busy with $first, now with $last, after $seconds seconds.")
    }

    private fun sdkOfThisComputer(): String? {
        val file = File(home, "local.properties").takeIf(File::exists) ?: return null
        return Properties().apply { file.inputStream().use(::load) }.getProperty("sdk.dir")
    }

    /** What the tests wrote down on the phone, one line for each thing they tried. */
    protected fun notes(file: String): List<Map<*, *>> = adb("exec-out", "cat", "$NOTES/$file", seconds = 60).lines()
        .filter { it.startsWith("{") }.map { JsonSlurper().parseText(it) as Map<*, *> }

    /** How often the chat had to ask after a show whether a button costs something, and about which ones. */
    protected fun doubts(all: List<Map<*, *>>): String {
        val shows = all.filter { "show" in it && "doubt" in it }
        val asked = shows.filter { (it["doubt"] as List<*>).isNotEmpty() }
        val names = asked.joinToString("") { "  ${it["show"]}: ${(it["doubt"] as List<*>).joinToString()}\n" }
        return "After ${asked.size} of ${shows.size} shows the app asked once if a button costs something. The answer was no.\n$names"
    }

    protected fun forgetNotes(file: String) = adb("shell", "rm", "-f", "$NOTES/$file")

    protected fun fetchNotes(into: File) = adb("pull", NOTES, into.path, seconds = 600)

    /** Says what was tested and where. */
    protected fun title(what: String): String {
        val commit = shell(listOf("git", "-C", home.path, "rev-parse", "--short", "HEAD"), 30).trim()
        return "$what   ${LocalDate.now()}   commit $commit   Android ${prop("ro.build.version.release")} (API ${prop("ro.build.version.sdk")})"
    }

    protected fun report(name: String): File =
        File(File(home, "docs/bench").apply { mkdirs() }, "${LocalDate.now()}-$name-api${prop("ro.build.version.sdk")}.md")

    /** The phone can die in the middle of a test, and then there is no version, only a sentence about it. */
    private fun prop(name: String): String = adb("shell", "getprop", name).trim().let { v ->
        if (v.isNotEmpty() &&
            v.all { it.isLetterOrDigit() || it == '.' }
        ) {
            v
        } else {
            "gone"
        }
    }

    protected fun install(apk: File) {
        // A new Android says that it has started before it can install anything.
        val end = System.nanoTime() + TimeUnit.MINUTES.toNanos(5)
        while ("package:" !in adb("shell", "pm", "path", "android") && System.nanoTime() < end) Thread.sleep(2_000)
        var said = adb("install", "-r", "-t", "-g", apk.path, seconds = 900)
        // The part of Android that installs apps can start anew just then. That says nothing about the app.
        while (listOf("Broken pipe", "Can't find service", "Exception occurred while executing").any { it in said } && System.nanoTime() < end) {
            Thread.sleep(10_000)
            said = adb("install", "-r", "-t", "-g", apk.path, seconds = 900)
        }
        if ("Success" !in said) throw GradleException("Couldn't install ${apk.name}: ${said.trim().take(500)}")
        // A phone does this by itself after an app came from the store. Without it a slow virtual phone needs seconds for the first page.
        if (apk == app.get().asFile) adb("shell", "cmd", "package", "compile", "-m", "speed", "-f", APP, seconds = 600)
    }

    /**
     * Android ends the app when a test class begins. So its service is switched off before that. Otherwise Android thinks that
     * it crashed, and doesn't start it again until the app is installed anew.
     */
    private fun switchOff() {
        if (APP in adb("shell", "settings", "get", "secure", SERVICES)) {
            adb("shell", "settings", "delete", "secure", SERVICES)
            Thread.sleep(2_000)
        }
        val state = adb("shell", "dumpsys", "accessibility")
        if ("Binding services:{}" !in state || "Crashed services:{}" !in state) install(app.get().asFile)
    }

    protected fun adb(vararg what: String, seconds: Long = 120): String = shell(adb + what, seconds)

    /** One test class. The connection sometimes stays open after the last test, so the words count, not the end. */
    protected fun instrument(testClass: String, vararg args: Pair<String, String>, minutes: Long = 60): String {
        switchOff()
        val out = File(temporaryDir, "$testClass.txt")
        // The shell of the phone reads it once more, and "|" would mean something there.
        val words = args.flatMap { (k, v) -> listOf("-e", k, "'$v'") }
        val command = adb + listOf("shell", "am", "instrument", "-w") + words + listOf("-e", "class", "$TESTS.$testClass", "$TESTS/$TESTS.Runner")
        val process = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(out).start()
        val end = System.nanoTime() + TimeUnit.MINUTES.toNanos(minutes)
        while (process.isAlive && System.nanoTime() < end) {
            if (process.waitFor(2, TimeUnit.SECONDS)) break
            if (ENDS.any { it in out.readText() }) {
                process.waitFor(10, TimeUnit.SECONDS)
                break
            }
        }
        process.destroy()
        return out.readText()
    }

    /** A test class that has to be green. */
    protected fun play(problems: Problems, testClass: String, vararg args: Pair<String, String>, minutes: Long = 60) {
        val said = instrument(testClass, *args, minutes = minutes)
        if ("OK (" in said) return
        File(home, "build/phone").apply { mkdirs() }.resolve("$testClass-said.txt").writeText(said)
        problems.add("$testClass: ${said.trim().takeLast(500)}")
    }

    private fun shell(command: List<String>, seconds: Long): String {
        val out = File.createTempFile("said", ".txt", temporaryDir)
        try {
            val process = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(out).start()
            if (!process.waitFor(seconds, TimeUnit.SECONDS)) {
                process.destroy()
                throw GradleException("The virtual phone doesn't answer: ${command.drop(1).joinToString(" ").take(120)}")
            }
            return out.readText()
        } finally {
            out.delete()
        }
    }

    private companion object {
        const val APP = "com.zqh7y.showonce"
        const val TESTS = "$APP.e2e"
        const val FIRST = "emulator-5554"
        const val SERVICES = "enabled_accessibility_services"
        const val ROOT = "uid=0(root)"

        /** Minutes. */
        const val REST = 6L
        const val NOTES = "/sdcard/Android/data/$APP/files/e2e"
        val ENDS = listOf("\nOK (", "FAILURES!!!", "Process crashed", "INSTRUMENTATION_FAILED", "INSTRUMENTATION_ABORTED")
    }
}
