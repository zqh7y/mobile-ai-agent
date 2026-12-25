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
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/** English and Russian have the same texts, the same places for names, the right plural forms, and short choices. */
@CacheableTask
abstract class CheckTexts : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resources: ConfigurableFileCollection

    @get:Internal
    abstract val root: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "Same texts in English and Russian, plural forms, lengths, voice."
    }

    private class Entry(val file: String, val forms: Map<String, String>, val isPlural: Boolean, val translatable: Boolean)

    @TaskAction
    fun check() {
        val problems = Problems("checkTexts")
        val base = root.get().asFile
        val byModule = resources.files.groupBy { it.relativeTo(base).invariantSeparatorsPath.substringBefore("/src/") }
        var texts = 0
        val owners = HashMap<String, String>()
        for ((module, files) in byModule) {
            val english = read(files.filter { it.parentFile.name == "values" }, problems)
            val russian = read(files.filter { it.parentFile.name == "values-ru" }, problems)
            texts += english.size
            // Nobody warns about it, and then the finished app says the one where it means the other.
            for (k in english.keys) owners.put(k, module)?.let { problems.add("\"$k\" is a text of $it and of $module, the app keeps only one of them") }
            for (k in english.filterValues {
                it.translatable
            }.keys - russian.keys) {
                problems.add("$module: \"$k\" has no Russian text")
            }
            for (k in russian.keys - english.keys) problems.add("$module: \"$k\" exists only in Russian")
            for ((k, e) in english) {
                val r = russian[k] ?: continue
                if (places(e) !=
                    places(r)
                ) {
                    problems.add("$module: \"$k\" has other places for names: ${places(e)} and ${places(r)}")
                }
                if (e.isPlural != r.isPlural) problems.add("$module: \"$k\" is a plural in only one language")
            }
            for ((language, all) in listOf("en" to english, "ru" to russian)) {
                val needed = if (language == "ru") setOf("one", "few", "many", "other") else setOf("one", "other")
                for ((k, e) in all) {
                    if (e.isPlural &&
                        !e.forms.keys.containsAll(needed)
                    ) {
                        problems.add("$module: \"$k\" ($language) misses plural forms ${needed - e.forms.keys}")
                    }
                    for (t in e.forms.values) {
                        if (t.isBlank()) problems.add("$module: \"$k\" ($language) is empty")
                        if ('!' in t) problems.add("$module: \"$k\" ($language) has an exclamation mark")
                        if ('\'' in t || '"' in t) problems.add("$module: \"$k\" ($language) has a straight quote mark, books have ’ “ ” « »")
                        if (language == "ru" && e.translatable && t.none { it in '\u0400'..'\u04FF' } &&
                            t.count { it.isLetter() } > 12
                        ) {
                            problems.add("$module: \"$k\" (ru) isn't Russian: $t")
                        }
                        val limit = if (k.startsWith("choice_")) MAX_CHOICE else MAX_TEXT
                        if (!k.startsWith("legal_") && !k.startsWith("disclosure_") &&
                            t.length > limit
                        ) {
                            problems.add("$module: \"$k\" ($language) is ${t.length} letters long, at most $limit")
                        }
                    }
                }
            }
        }
        problems.stopIfAny("Texts are in values/ and values-ru/.")
        report.get().asFile.writeText("$texts texts in two languages\n")
    }

    /** %1$s, %2$d and so on, the same ones in both languages. */
    private fun places(e: Entry): List<String> {
        val all = e.forms.values.flatMap { t -> Regex("""%(\d+\$)?[sd]""").findAll(t).map { it.value } }
        return all.distinct().sorted()
    }

    private fun read(files: List<java.io.File>, problems: Problems): Map<String, Entry> {
        val out = LinkedHashMap<String, Entry>()
        for (f in files.filter { it.extension == "xml" }) {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f)
            val children = doc.documentElement.childNodes
            for (i in 0 until children.length) {
                val e = children.item(i) as? Element ?: continue
                val name = e.getAttribute("name")
                val entry = when (e.tagName) {
                    "string" -> Entry(
                        f.name,
                        mapOf("other" to e.textContent),
                        false,
                        e.getAttribute("translatable") != "false",
                    )

                    "plurals" -> {
                        val forms = LinkedHashMap<String, String>()
                        val items = e.getElementsByTagName("item")
                        for (k in 0 until items.length) {
                            (items.item(k) as Element).let {
                                forms[it.getAttribute("quantity")] =
                                    it.textContent
                            }
                        }
                        Entry(f.name, forms, true, true)
                    }

                    else -> continue
                }
                if (out.put(name, entry) != null) problems.add("\"$name\" is written twice (${f.name})")
            }
        }
        return out
    }

    private companion object {
        const val MAX_CHOICE = 32
        const val MAX_TEXT = 230
    }
}
