package checks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * The same legal texts as simple web pages: no cookies, no scripts, nothing from other servers. They look like the
 * pages in the app: `app/.../look/Look.kt` and `ReadPage.kt` say how big and how far apart everything is.
 */
@CacheableTask
abstract class SitePages : DefaultTask() {
    /** `terms.en.md`, `terms.ru.md` and so on. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val texts: ConfigurableFileCollection

    /** `store.en.md` and `store.ru.md`: the short text says on the first page what the app is. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val store: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val owner: RegularFileProperty

    /** `values/name.xml` */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appName: RegularFileProperty

    /** The letters of the app, and their licence, which has to be next to them. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val letters: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val lettersLicence: RegularFileProperty

    /** True for the pages that really go online. */
    @get:Input
    abstract val strict: Property<Boolean>

    @get:OutputDirectory
    abstract val into: DirectoryProperty

    init {
        group = "build"
        description = "Writes the web pages from docs/legal."
    }

    private class Page(val name: String, val title: String, val text: String)

    @TaskAction
    fun write() {
        val out = into.get().asFile
        out.deleteRecursively()
        val legal = LegalText(owner.get().asFile, appName.get().asFile)
        if (strict.get() && legal.missing.isNotEmpty()) throw GradleException("site: ${legal.missing} isn't filled in in config/owner.properties")
        val all = texts.files.groupBy { it.name.split('.')[1] }.mapValues { (language, files) ->
            files.map { f -> legal.fill(f.readText(), language).let { Page(f.name.substringBefore('.'), it.lineSequence().first().removePrefix("# "), it) } }
        }
        if (all.keys != LANGUAGES.keys) throw GradleException("site: texts in ${all.keys}, expected ${LANGUAGES.keys}")
        for ((language, pages) in all) {
            val dir = out.resolve(language).apply { mkdirs() }
            val other = LANGUAGES.keys.first { it != language }
            for (p in pages) {
                val links = buildList {
                    add(link("../index.html", legal.app))
                    pages.filter { it.name != p.name }.forEach { add(link("${it.name}.html", it.title)) }
                    add(link("../$other/${p.name}.html", LANGUAGES.getValue(other), other))
                }
                dir.resolve("${p.name}.html").writeText(html(language, p.title, "../", body(p.text), links, legal.rights(language)))
            }
        }
        out.resolve("index.html").writeText(
            html(
                "en",
                legal.app,
                "",
                "<h1>${safe(legal.app)}</h1>\n" + all.entries.joinToString("\n") { (l, p) -> about(l, p, legal) },
                emptyList(),
                legal.rights("en"),
            ),
        )
        out.resolve("style.css").writeText(STYLE)
        out.resolve("geologica.ttf").writeBytes(letters.get().asFile.readBytes())
        out.resolve("geologica-licence.txt").writeText(lettersLicence.get().asFile.readText())
        // GitHub Pages would otherwise run the files through its own page builder.
        out.resolve(".nojekyll").writeText("")
    }

    private fun about(language: String, pages: List<Page>, legal: LegalText): String {
        val words = store.files.first { it.name == "store.$language.md" }.readText()
        val short = legal.fill(words.substringAfter("\n## Short text").substringAfter('\n').substringBefore("\n## ").trim(), language)
        val links = pages.joinToString("\n") { "<li>${link("$language/${it.name}.html", it.title)}</li>" }
        return "<section lang=\"$language\">\n<h2>${LANGUAGES.getValue(language)}</h2>\n<p>${safe(short)}</p>\n<ul>\n$links\n</ul>\n</section>"
    }

    /** The few marks our own texts use. `Paragraphs.kt` in the app reads the same ones. */
    private fun body(text: String): String {
        val out = ArrayList<String>()
        val points = ArrayList<String>()
        val open = ArrayList<String>()
        fun close() {
            if (points.isNotEmpty()) out += "<ul>\n${points.joinToString("\n") { "<li>$it</li>" }}\n</ul>"
            if (open.isNotEmpty()) out += "<p>${marks(open.joinToString(" "))}</p>"
            points.clear()
            open.clear()
        }
        for (line in text.lines().map { it.trim() }) {
            when {
                line.isEmpty() -> close()

                line.startsWith("# ") -> {
                    close()
                    out += "<h1>${safe(line.drop(2).trim())}</h1>"
                }

                line.startsWith("- ") -> {
                    if (open.isNotEmpty()) close()
                    points += marks(line.drop(2).trim())
                }

                line.length > 4 && line.startsWith("**") && line.endsWith("**") && "**" !in line.drop(2).dropLast(2) -> {
                    close()
                    out += "<h2>${safe(line.drop(2).dropLast(2).trim())}</h2>"
                }

                else -> open += line
            }
        }
        close()
        return out.joinToString("\n")
    }

    private fun marks(line: String): String = safe(line)
        .replace(Regex("""\*\*(.+?)\*\*|(?<!\*)\*([^*\s][^*]*?)\*(?!\*)""")) { "<strong>${it.groupValues[1].ifEmpty { it.groupValues[2] }}</strong>" }
        .replace(Regex("""[\w.+-]+@[\w-]+(\.[\w-]+)+""")) { "<a href=\"mailto:${it.value}\">${it.value}</a>" }

    private fun link(to: String, words: String, language: String? = null) =
        "<a href=\"$to\"${language?.let { " lang=\"$it\" hreflang=\"$it\"" }.orEmpty()}>${safe(words)}</a>"

    private fun safe(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun html(language: String, title: String, up: String, body: String, links: List<String>, rights: String): String = buildString {
        append("<!DOCTYPE html>\n<html lang=\"$language\">\n<head>\n<meta charset=\"utf-8\">\n")
        append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
        append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'self'; font-src 'self'\">\n")
        append("<meta name=\"referrer\" content=\"no-referrer\">\n")
        append("<title>${safe(title)}</title>\n<link rel=\"stylesheet\" href=\"${up}style.css\">\n</head>\n<body>\n<main>\n$body\n</main>\n")
        if (links.isNotEmpty()) append("<nav>\n${links.joinToString("\n")}\n</nav>\n")
        append("<footer>${safe(rights)}</footer>\n</body>\n</html>\n")
    }

    private companion object {
        /** Every language with its own name for itself. */
        val LANGUAGES = linkedMapOf("en" to "English", "ru" to "Русский")

        /** 1 rem is 16 px. Whoever has bigger letters in the browser gets bigger letters here. */
        val STYLE = """
            |@font-face { font-family: Geologica; src: url(geologica.ttf); font-weight: 400 600; }
            |:root { color-scheme: light dark; --page: #ffffff; --ink: #111111; }
            |@media (prefers-color-scheme: dark) { :root { --page: #121212; --ink: #f4f4f0; } }
            |body { margin: 0; padding: 26px 20px; background: var(--page); color: var(--ink); font: 400 1.0625rem/1.47 Geologica, sans-serif; }
            |main, nav, footer { max-width: 40rem; }
            |h1 { margin: 0 0 14px; font-size: 1.5rem; line-height: 1.25; font-weight: 500; }
            |h2 { margin: 24px 0 6px; font-size: 1.25rem; line-height: 1.3; font-weight: 500; }
            |p { margin: 0 0 10px; }
            |ul { margin: 0 0 10px; padding: 0; list-style: none; }
            |li { margin: 0 0 6px; padding-left: 20px; }
            |li::before { content: "–"; float: left; margin-left: -20px; }
            |section li { padding: 0; }
            |section li::before { content: none; }
            |strong { font-weight: 500; }
            |a { color: inherit; }
            |nav { margin-top: 26px; display: flex; flex-wrap: wrap; column-gap: 20px; }
            |footer { margin-top: 26px; font-size: 0.9375rem; }
            |nav a, section a { padding: 12px 0; display: inline-block; }
            |
        """.trimMargin()
    }
}
