package checks

import org.gradle.api.GradleException
import java.io.File
import java.util.Properties

/** The texts of `docs/legal` with their gaps filled: from `config/owner.properties` and from the one place where the app's name is. */
class LegalText(owner: File, appName: File) {
    private val known = Properties().apply { owner.reader(Charsets.UTF_8).use(::load) }

    val app: String = NAME.find(appName.readText())?.groupValues?.get(1) ?: throw GradleException("legal texts: the app has no name")

    /** What only the owner can fill in and hasn't yet. */
    val missing: List<String> = listOf("LEGAL_NAME", "CONTACT_EMAIL").filter { of(it) == null }

    fun of(key: String): String? = known.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() && it != "?" }

    /** A test build shows clearly what is still open. The build for Google Play doesn't get this far (checkOwner). */
    fun fill(text: String, language: String): String {
        val open = open(language)
        val gaps = mapOf(
            "{app}" to app,
            "{legal_name}" to (of("LEGAL_NAME") ?: open),
            "{contact_email}" to (of("CONTACT_EMAIL") ?: open),
            "{date}" to (of("LEGAL_DATE") ?: open),
        )
        val full = gaps.entries.fold(text) { t, (gap, with) -> t.replace(gap, with) }
        GAP.find(full)?.let { throw GradleException("legal texts: a gap nobody fills: ${it.value}") }
        return full
    }

    /** Whose app this is. The year is the one of the texts. */
    fun rights(language: String): String = "© ${of("LEGAL_DATE")?.substringBefore('-') ?: open(language)} ${of("LEGAL_NAME") ?: open(language)}"

    private fun open(language: String) = if (language == "ru") "[впишет владелец]" else "[the owner fills this in]"

    private companion object {
        val NAME = Regex("""name="app_name"[^>]*>([^<]+)<""")
        val GAP = Regex("""\{[a-z_]+}""")
    }
}
