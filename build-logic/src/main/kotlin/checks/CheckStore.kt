package checks

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * The words for the store page: short enough for Google Play, calm, without other brands, and they say what
 * the accessibility permission is for. A heading like "## Title (30)" says how many letters fit.
 */
@CacheableTask
abstract class CheckStore : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val pages: ConfigurableFileCollection

    /** Where the app has its name. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val appName: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "The store page fits, is calm and names no other brand."
    }

    @TaskAction
    fun check() {
        val problems = Problems("checkStore")
        val app = Regex("name=\"app_name\">([^<]+)<").find(appName.get().asFile.readText())?.groupValues?.get(1) ?: error("the app has no name")
        val lines = ArrayList<String>()
        val headings = pages.files.sortedBy { it.name }.map { page ->
            val parts = page.readText().split(Regex("(?m)^## ")).drop(1)
            if (parts.isEmpty()) problems.add("${page.name} is empty")
            parts.map { p ->
                val heading = p.lineSequence().first()
                val text = p.substringAfter('\n').trim().replace("{app}", app)
                val most = Regex("\\((\\d+)\\)").find(heading)?.groupValues?.get(1)?.toInt() ?: error("${page.name}: \"$heading\" says no number")
                lines += "${page.name}, $heading: ${text.length}"
                if (text.length > most) problems.add("${page.name}: \"$heading\" has ${text.length} letters")
                if (text.isEmpty()) problems.add("${page.name}: \"$heading\" says nothing")
                if ('!' in text) problems.add("${page.name}: \"$heading\" shouts")
                for (w in LOUD) if (Regex("(?iu)(?<!\\p{L})$w").containsMatchIn(text)) problems.add("${page.name}: \"$heading\" boasts with \"$w\"")
                for (w in BRANDS) if (text.contains(w, ignoreCase = true)) problems.add("${page.name}: \"$heading\" names \"$w\"")
                if (most > 1_000 && "AccessibilityService API" !in text) problems.add("${page.name}: \"$heading\" doesn't say what the permission is for")
                heading
            }
        }
        if (headings.distinct().size > 1) problems.add("the pages don't have the same parts: $headings")
        problems.stopIfAny("Change the words in docs/play. Google Play cuts off what is too long and refuses boasting.")
        report.get().asFile.writeText(lines.joinToString("\n", postfix = "\n"))
    }

    private companion object {
        val LOUD = listOf("best", "number one", "#1", "top ", "perfect", "amazing", "лучш", "самое ", "самый ", "идеальн", "№ ?1")

        /** The most likely ones. Google allows other names only with permission. */
        val BRANDS = listOf(
            "WhatsApp", "Telegram", "Instagram", "Snapchat", "TikTok", "Facebook", "YouTube", "Spotify", "Uber", "Wolt", "Viber", "Tasker", "MacroDroid",
        )
    }
}
