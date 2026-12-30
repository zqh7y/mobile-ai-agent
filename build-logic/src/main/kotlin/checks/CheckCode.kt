package checks

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Rules a compiler doesn't know. [allowed] are the only files where the pattern may appear. */
class CodeRule(val name: String, val where: Regex, val pattern: Regex, val why: String, val allowed: Regex? = null)

object CodeRules {
    private val finished = Regex("^(app|service|data|billing|core/[a-z]+)/src/(main|release)/")

    val all = listOf(
        CodeRule(
            "one press",
            finished,
            Regex("""\b(performAction|dispatchGesture|performGlobalAction)\s*\("""),
            "Everything goes through the one press() function.",
            Regex("""service/src/main/kotlin/.*/press/Press\.kt$"""),
        ),
        CodeRule(
            "plain core",
            Regex("^core/[a-z]+/src/"),
            Regex("""^\s*import\s+(android|androidx|com\.google\.android)\."""),
            "core/ is plain Kotlin without Android.",
        ),
        CodeRule(
            "patterns a phone can read",
            finished,
            Regex("""\[\^?:"""),
            "On a phone \"[:\" begins the name of a group, and the app crashes. Write the \":\" further back, as in [.:].",
        ),
        CodeRule(
            "no Material",
            Regex("^(app|service|data|billing|core/[a-z]+)/src/"),
            Regex("""androidx\.compose\.material|com\.google\.android\.material"""),
            "The app has its own look.",
        ),
        CodeRule(
            "no network",
            finished,
            // In quotes it is only a word: that is what other apps call their web pages.
            Regex("""java\.net\.(URL|HttpURLConnection|Socket)\b|javax\.net|okhttp|ktor|android\.webkit|(?<!")\bWebView\b"""),
            "The app never uses the internet.",
        ),
        CodeRule(
            "no pictures of the screen",
            finished,
            Regex("""takeScreenshot|canTakeScreenshot|MediaProjection|PixelCopy"""),
            "Never a picture of the screen.",
        ),
        CodeRule(
            "not an accessibility tool",
            finished,
            Regex("""isAccessibilityTool"""),
            "Google checks this.",
        ),
        CodeRule(
            "no logs",
            finished,
            Regex("""android\.util\.Log\b|\bLog\.[dviwe]\(|\bprintln\(|printStackTrace\("""),
            "Logs could contain texts of the user.",
        ),
        CodeRule(
            "no code from outside",
            finished,
            Regex(
                """Class\.forName|DexClassLoader|PathClassLoader|getDeclaredMethod|getDeclaredField|Runtime\.getRuntime\(\)\.exec""",
            ),
            "No reflection tricks, no code loaded later.",
        ),
        CodeRule(
            "no orders from other apps",
            Regex("^(app|service|data|billing|core/[a-z]+)/src/(main|release)/kotlin/"),
            Regex("""\b(intent|i)\??\.(get\w+Extra|extras|action|data|dataString|clipData)\b|getIntent\(|onNewIntent"""),
            "Other apps can start ours, and what they send along is never looked at.",
        ),
        CodeRule(
            "nobody changes our intents",
            finished,
            Regex("""FLAG_MUTABLE|FLAG_ALLOW_UNSAFE_IMPLICIT_INTENT"""),
            "All PendingIntents are immutable.",
        ),
        CodeRule(
            "it can't hide",
            finished,
            Regex("""setComponentEnabledSetting|COMPONENT_ENABLED_STATE|setApplicationEnabledSetting"""),
            "Nobody can hide the app to watch somebody else.",
        ),
        CodeRule(
            "no texts in errors",
            finished,
            Regex("""(\b(error|check|checkNotNull|require|requireNotNull)\s*\(|(Exception|Error)\().*"[^"]*\$"""),
            "An error could carry a text of the user out of the app.",
            // It names a sentence and its gaps, never what goes into them.
            Regex("""core/chat/src/main/kotlin/.*/chat/Types\.kt$"""),
        ),
        CodeRule(
            "one clock",
            finished,
            Regex(
                """System\.currentTimeMillis|System\.nanoTime|SystemClock\.|(LocalDate|LocalDateTime|LocalTime|ZonedDateTime|Instant)\.now\(\)""",
            ),
            "Time comes from the Clock, so tests can control it.",
            Regex("""/(Clock|SystemClock|PhoneClock)\.kt$"""),
        ),
        CodeRule(
            "one source of chance",
            finished,
            Regex("""\bRandom\.(next|Default)|Math\.random|UUID\.randomUUID"""),
            "Random values come from a seeded source.",
            Regex("""/(Chance|Secrets)\.kt$"""),
        ),
        CodeRule(
            "colours in one place",
            Regex("^(app|service)/src/main/kotlin/"),
            Regex(
                """Color\(\s*0x|"#[0-9A-Fa-f]{6,8}"|\b0xFF[0-9A-Fa-f]{6}\b|\bColor\.(Red|Blue|Green|Yellow|Gray|LightGray|DarkGray|Magenta|Cyan|RED|BLUE|GREEN|YELLOW|GRAY|LTGRAY|DKGRAY|MAGENTA|CYAN)\b""",
            ),
            "Colours are only written in Ink.kt.",
            Regex("""/Ink\.kt$"""),
        ),
        CodeRule(
            "no fixed texts",
            Regex("^(app|service)/src/main/kotlin/"),
            Regex(
                """(Says|Text|text|label|title|contentDescription|setContentTitle|setContentText)\s*[(=]\s*"[^"$]*\p{L}{2,}[^"]*"|"[^"]*[\u0400-\u04FF\u0590-\u05FF][^"]*"""",
            ),
            "Every text is a resource in English and Russian.",
        ),
    )
}

@CacheableTask
abstract class CheckCode : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Internal
    abstract val root: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "Rules that the compiler doesn't know."
    }

    @TaskAction
    fun check() {
        val base = root.get().asFile
        val problems = Problems("checkCode")
        var files = 0
        for (f in sources.files) {
            val path = f.relativeTo(base).invariantSeparatorsPath
            val rules = CodeRules.all.filter {
                it.where.containsMatchIn(path) &&
                    it.allowed?.containsMatchIn(path) != true
            }
            if (rules.isEmpty()) continue
            files++
            var inComment = false
            f.readLines().forEachIndexed { i, raw ->
                val line = raw.trim()
                if (line.startsWith("/*")) inComment = true
                val skip = inComment || line.startsWith("//") || line.startsWith("*")
                if ("*/" in line) inComment = false
                if (skip) return@forEachIndexed
                for (r in rules) if (r.pattern.containsMatchIn(raw)) problems.add("$path:${i + 1} ${r.name}. ${r.why}")
            }
        }
        problems.stopIfAny("Every line says which rule it breaks.")
        report.get().asFile.writeText("$files files, ${CodeRules.all.size} rules\n")
    }
}
