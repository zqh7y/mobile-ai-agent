package checks

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.UntrackedTask
import org.gradle.api.tasks.options.Option
import java.io.File

/**
 * Any test on a virtual phone, and what it wrote down.
 *
 * `./gradlew phoneTest --tests "StopTest n=50; TimeTest from=1 to=12"`
 */
@UntrackedTask(because = "a virtual phone is never the same twice")
abstract class PhoneTests : OnVirtualPhone() {
    @get:Input
    @get:Option(option = "tests", description = "Test classes with their settings: \"StopTest n=50; SleepTest\"")
    abstract val which: Property<String>

    @get:OutputDirectory
    abstract val into: DirectoryProperty

    override fun test(problems: Problems) {
        val folder = into.get().asFile.apply { deleteRecursively() }.apply { mkdirs() }
        for (one in which.get().split(';').map(String::trim).filter(String::isNotEmpty)) {
            val words = one.split(' ').filter(String::isNotEmpty)
            val name = words.joinToString("-") { it.replace(Regex("[^A-Za-z0-9=]"), "-") }
            val settings = words.drop(1).map { it.substringBefore('=') to it.substringAfter('=') }
            // Then Android remembers who asked for every piece of memory. It makes the app slow, and is only for finding a leak.
            val isTracked = "native=1" in words
            if (isTracked) adb("shell", "setprop wrap.$APP 'LIBC_DEBUG_MALLOC_OPTIONS=backtrace=12'")
            adb("shell", "rm -rf /data/anr/*")
            adb("logcat", "-c")
            val said = instrument(words.first(), *settings.toTypedArray(), minutes = LONGEST)
            // What the tests print for people to read.
            val printed = adb("logcat", "-d", "-v", "raw", "-s", "System.out:I").trim()
            // Everything else that the phone has to say, for looking for reasons.
            File(folder, "$name.log").writeText(adb("logcat", "-d", "-v", "threadtime"))
            File(folder, "$name.txt").writeText("$one\n\n$printed\n\n${said.trim()}\n")
            logger.lifecycle("$one\n${printed.takeLast(SHOWN)}\n${said.trim().takeLast(SHOWN)}")
            if (isTracked) adb("shell", "setprop wrap.$APP ''")
            // What every thread did when Android said that an app hangs.
            if (adb("shell", "ls /data/anr").isNotBlank()) adb("pull", "/data/anr", File(folder, "$name-hangs").path, seconds = 120)
            if ("OK (" !in said) problems.add("$one: ${said.trim().take(SHOWN)}")
        }
        fetchNotes(folder)
        problems.stopIfAny("See $folder")
    }

    private companion object {
        const val APP = "com.zqh7y.showonce"
        const val LONGEST = 200L
        const val SHOWN = 6000
    }
}
