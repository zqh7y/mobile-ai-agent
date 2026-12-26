package checks

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Puts the texts of `docs/legal` into the app, so that the app, the site and the store always show the same words
. The gaps are filled from `config/owner.properties` and from the one place where the app's name is.
 */
@CacheableTask
abstract class LegalPages : DefaultTask() {
    /** `terms.en.md`, `terms.ru.md` and so on. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val texts: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val owner: RegularFileProperty

    /** `values/name.xml` */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appName: RegularFileProperty

    /** Every library with its licence. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val libraries: RegularFileProperty

    /** The licence of the letters, word by word. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val letters: RegularFileProperty

    /** The Apache licence, word by word. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apache: RegularFileProperty

    @get:OutputDirectory
    abstract val into: DirectoryProperty

    @TaskAction
    fun write() {
        val out = into.get().asFile
        out.deleteRecursively()
        val legal = LegalText(owner.get().asFile, appName.get().asFile)
        for (f in texts.files) {
            val (page, language) = f.name.split('.').let { it[0] to it[1] }
            out.resolve(if (language == "en") "raw" else "raw-$language").apply { mkdirs() }.resolve("$page.txt").writeText(legal.fill(f.readText(), language))
        }
        out.resolve("raw").resolve("licences.txt").writeText(licences(legal.app))
        // Empty while nobody knows it. Then the app doesn't offer to write to anybody.
        val mail = legal.of("CONTACT_EMAIL").orEmpty()
        val address = "    <string name=\"contact_email\" translatable=\"false\">$mail</string>\n"
        for ((values, language) in listOf("values" to "en", "values-ru" to "ru")) {
            val rights = "    <string name=\"legal_rights\">${safe(legal.rights(language))}</string>\n"
            out.resolve(values).apply { mkdirs() }.resolve("owner.xml").writeText("<resources>\n${if (language == "en") address else ""}$rights</resources>\n")
        }
    }

    private fun licences(app: String): String {
        val used = libraries.get().asFile.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split(" = ") }
        val list = used.groupBy({ it[1] }, { it[0] }).toSortedMap()
        return buildString {
            append("# Licenses\n\n$app is built with these free parts. Thank you to everybody who made them.\n\n")
            append("**The letters: Geologica, SIL Open Font License 1.1**\n\n${plain(letters)}\n\n")
            for ((licence, all) in list) {
                append("**$licence**\n\n")
                all.sorted().forEach { append("- $it\n") }
                append("\n")
            }
            append("**Apache License 2.0**\n\n${plain(apache)}\n")
        }
    }

    private fun safe(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'").replace("\"", "\\\"")

    /** Nothing in a licence is a mark of ours. */
    private fun plain(f: RegularFileProperty): String = f.get().asFile.readText().trim().lines().joinToString("\n") { it.trim().removePrefix("- ") }
}
