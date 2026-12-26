package checks

import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Every library in the finished app is written down with its licence. Nothing slips in, nothing with a bad licence. */
@CacheableTask
abstract class CheckLibraries : DefaultTask() {
    /** "group:name:version" of everything that ends up in the finished app. */
    @get:Input
    abstract val libraries: SetProperty<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val known: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "Every library in the app is known and has a good licence."
    }

    @TaskAction
    fun check() {
        val problems = Problems("checkLibraries")
        val licences = known.get().asFile.readLines().map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }
            .associate { it.substringBefore('=').trim() to it.substringAfter('=', "").trim() }
        val used = libraries.get().map { it.substringBeforeLast(':') }.toSortedSet()
        for (l in used) {
            if (forbidden.any {
                    it in l
                }
            ) {
                problems.add("$l is forbidden: no Material, no network library, no analytics, no ads")
            }
            val licence = licences[l]
            when {
                licence == null -> problems.add(
                    "$l is new. Is it needed? Every library makes the app heavier. If yes, add it with its licence to config/libraries.txt",
                )

                licence !in allowed -> problems.add("$l has the licence \"$licence\", allowed are $allowed")
            }
        }
        for (l in licences.keys - used) problems.add("$l is in config/libraries.txt but not in the app any more")
        problems.stopIfAny("What may be in the app stands in config/libraries.txt and in CheckLibraries.kt.")
        report.get().asFile.writeText(used.joinToString("\n", postfix = "\n") { "$it = ${licences[it]}" })
    }

    companion object {
        private val allowed = setOf("Apache-2.0", "MIT", "BSD-2-Clause", "BSD-3-Clause", "ISC", "Android-SDK")
        private val forbidden = listOf(
            "androidx.compose.material", "com.google.android.material", "okhttp", "retrofit", "io.ktor", "com.android.volley", "firebase", "crashlytics",
            "analytics", "play-services-ads", "play-services-measurement", "sentry", "mixpanel", "amplitude", "appsflyer", "admob",
        )

        /** All outside libraries below a resolved configuration. */
        fun below(root: ResolvedComponentResult): Set<String> {
            val seen = LinkedHashSet<ResolvedComponentResult>()
            val todo = ArrayDeque(listOf(root))
            while (todo.isNotEmpty()) {
                val c = todo.removeFirst()
                if (!seen.add(c)) continue
                c.dependencies.filterIsInstance<ResolvedDependencyResult>().filterNot { it.isConstraint }.forEach {
                    todo +=
                        it.selected
                }
            }
            return seen.mapNotNull {
                it.id as? ModuleComponentIdentifier
            }.map { "${it.group}:${it.module}:${it.version}" }.toSortedSet()
        }
    }
}

/** Writes the list with versions, for `tools/licences.py`. */
abstract class ListLibraries : DefaultTask() {
    @get:Input
    abstract val libraries: SetProperty<String>

    @get:OutputFile
    abstract val list: RegularFileProperty

    @TaskAction
    fun write() = list.get().asFile.writeText(libraries.get().joinToString("\n", postfix = "\n"))
}

/** Which module may use which. */
@CacheableTask
abstract class CheckModules : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val buildFiles: ConfigurableFileCollection

    @get:Internal
    abstract val root: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "Which module may use which."
    }

    @TaskAction
    fun check() {
        val problems = Problems("checkModules")
        for (f in buildFiles.files) {
            val module = ":" + f.parentFile.relativeTo(root.get().asFile).invariantSeparatorsPath.replace('/', ':')
            val may = rules[module]
            if (may == null) {
                problems.add("$module has no line in the rules")
                continue
            }
            val text = f.readText()
            for (d in Regex(
                """\b(api|implementation|compileOnly|runtimeOnly)\(\s*project\("([^"]+)"\)""",
            ).findAll(text).map {
                it.groupValues[2]
            }) {
                if (d !in may) problems.add("$module must not use $d")
            }
            if (module.startsWith(":core:") &&
                Regex("""android""").containsMatchIn(
                    text.lines().filterNot {
                        it.trim().startsWith("//")
                    }.joinToString("\n"),
                )
            ) {
                problems.add("$module is plain Kotlin, but its build file mentions Android")
            }
        }
        problems.stopIfAny("The rules are in build-logic, CheckLibraries.kt.")
        report.get().asFile.writeText("ok\n")
    }

    private companion object {
        val rules = mapOf(
            ":core:model" to emptySet(),
            ":core:brain" to setOf(":core:model"),
            ":core:chat" to setOf(":core:model", ":core:brain", ":core:tokens"),
            ":core:tokens" to setOf(":core:model"),
            ":data" to setOf(":core:model", ":core:tokens", ":core:brain", ":core:chat"),
            ":billing" to setOf(":core:tokens"),
            ":core:pen" to setOf(":core:model"),
            ":service" to setOf(":core:model", ":core:brain", ":core:pen"),
            ":app" to setOf(
                ":core:model",
                ":core:brain",
                ":core:chat",
                ":core:tokens",
                ":core:pen",
                ":service",
                ":data",
                ":billing",
            ),
            ":gym" to emptySet(),
            ":bench" to setOf(":core:model", ":core:brain"),
            ":e2e" to setOf(":core:model", ":core:chat", ":core:brain", ":core:pen", ":core:tokens", ":data", ":service", ":app", ":gym"),
        )
    }
}
