package checks

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Every promise to the user has a test that proves it. The table is `docs/legal/truth-table.md`. A test is
 * written as `ClassName: name of the test`, or as a Gradle task like `:app:checkManifest`. A promise that is not built
 * yet says `open`. The build for Google Play fails while one is open.
 */
@CacheableTask
abstract class CheckTruth : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val table: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val tests: ConfigurableFileCollection

    @get:Input
    abstract val strict: Property<Boolean>

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "Every promise to the user has a test."
    }

    @TaskAction
    fun check() {
        val problems = Problems("checkTruth")
        val sources = tests.files.associate { it.nameWithoutExtension to it.readText() }
        val rows = table.get().asFile.readLines().filter {
            it.startsWith("|")
        }.drop(2).map { l -> l.trim('|', ' ').split("|").map(String::trim) }
        if (rows.isEmpty()) problems.add("the truth table is empty")
        var open = 0
        for (r in rows) {
            val promise = r[1]
            val proof = r.last()
            if (proof.startsWith("open")) {
                open++
                if (strict.get()) problems.add("\"$promise\" is not proven yet")
                continue
            }
            val refs = Regex("`([^`]+)`").findAll(proof).map { it.groupValues[1] }.toList()
            if (refs.isEmpty()) problems.add("\"$promise\" has no test")
            for (ref in refs.filterNot { it.startsWith(":") }) {
                val text = sources[ref.substringBefore(':')]
                val name = ref.substringAfter(": ", "")
                when {
                    text == null -> problems.add(
                        "\"$promise\": the test class ${ref.substringBefore(':')} doesn't exist",
                    )

                    name.isNotEmpty() && "fun `$name`" !in text && "fun $name(" !in text -> problems.add(
                        "\"$promise\": the test \"$name\" doesn't exist",
                    )

                    "@Ignore" in text -> problems.add("\"$promise\": the test is switched off")
                }
            }
        }
        problems.stopIfAny("A promise without a test is deleted, or the test is written.")
        val line = "${rows.size} promises, ${rows.size - open} proven, $open open"
        report.get().asFile.writeText("$line\n")
        logger.lifecycle(line)
    }
}

/** The name and the mailbox of the owner. Without them the build for Google Play fails. */
@CacheableTask
abstract class CheckOwner : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val owner: RegularFileProperty

    @get:Input
    abstract val strict: Property<Boolean>

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "Legal name and mailbox are filled in."
    }

    @TaskAction
    fun check() {
        val problems = Problems("checkOwner")
        val all = java.util.Properties().apply { owner.get().asFile.reader(Charsets.UTF_8).use(::load) }
        val missing = listOf("LEGAL_NAME", "CONTACT_EMAIL").filter {
            all.getProperty(it).orEmpty().trim() in
                setOf("", "?")
        }
        if (strict.get()) for (m in missing) problems.add("$m is not filled in")
        problems.stopIfAny("Fill them in in config/owner.properties. Google Play and the law want both.")
        report.get().asFile.writeText("missing: $missing\n")
    }
}
