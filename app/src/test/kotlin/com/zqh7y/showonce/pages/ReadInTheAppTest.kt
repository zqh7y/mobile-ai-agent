package com.zqh7y.showonce.pages

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.R
import com.zqh7y.showonce.WholeAppTest
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.model.Language
import org.junit.Test
import java.io.File

/** Every page to read opens from the settings, in both languages, with the words that are really in the app. */
class ReadInTheAppTest : WholeAppTest() {
    private fun settings(language: Language) {
        lives()
        inFile { graph.store.change { settings { it.copy(language = language) } } }
        opens()
        graph.places.open(Page.SETTINGS)
        finger.waitsFor(say(R.string.settings_title))
    }

    /** What `docs/legal` says. A paragraph with something that only the owner can fill in can't be compared. */
    private fun written(page: String, language: String): List<String> = Paragraphs.of(File("../docs/legal/$page.$language.md").readText())
        .flatMap { p ->
            when (p) {
                is Paragraph.Title -> listOf(p.text)
                is Paragraph.Head -> listOf(p.text)
                is Paragraph.Plain -> listOf(p.parts.joinToString("") { it.text })
                is Paragraph.Point -> listOf(p.parts.joinToString("") { it.text })
            }
        }
        .map { it.replace("{app}", app.getString(R.string.app_name)) }.filterNot { '{' in it }

    private fun legal(language: Language, end: String) {
        settings(language)
        val pages = mapOf(
            R.string.settings_privacy to "privacy",
            R.string.settings_terms to "terms",
            R.string.settings_accessibility to "accessibility",
            R.string.settings_contact to "contact",
        )
        for ((word, page) in pages) {
            finger.press(say(word))
            val wanted = written(page, end)
            finger.waitsFor(wanted.first())
            val read = finger.readAll()
            assertWithMessage(page).that(read).containsAtLeastElementsIn(wanted)
            assertWithMessage("$page has a gap").that(read.filter { '{' in it }).isEmpty()
            finger.press(say(R.string.page_back))
            finger.waitsFor(say(R.string.settings_title))
        }
    }

    @Test
    fun `privacy, terms, accessibility and contact in English`() = legal(Language.ENGLISH, "en")

    @Test
    fun `privacy, terms, accessibility and contact in Russian`() = legal(Language.RUSSIAN, "ru")

    private fun whatISee(language: Language) {
        settings(language)
        finger.press(say(R.string.settings_what_i_see))
        finger.waitsFor(say(R.string.disclosure_title))
        val read = finger.readAll()
        val name = say(R.string.app_name)
        for (id in listOf(R.string.disclosure_why, R.string.disclosure_show, R.string.disclosure_repeat, R.string.disclosure_rest, R.string.disclosure_stays)) {
            assertThat(read).contains(say(id, name))
        }
        // It was agreed to long ago. Here it is only read.
        assertThat(read).doesNotContain(say(R.string.agree))
    }

    @Test
    fun `what I can see, in English`() = whatISee(Language.ENGLISH)

    @Test
    fun `what I can see, in Russian`() = whatISee(Language.RUSSIAN)

    /** Licences are only valid in the words of those who wrote them. */
    private fun licences(language: Language) {
        settings(language)
        finger.press(say(R.string.settings_licences))
        finger.waitsFor("Licenses")
        val read = finger.readAll()
        assertThat(read).contains("Apache License 2.0")
        assertThat(read.filter { "SIL OPEN FONT LICENSE" in it }).isNotEmpty()
        assertThat(read.filter { "Licensed under the Apache License, Version 2.0" in it }).isNotEmpty()
        assertThat(read.filter { it.startsWith("androidx.compose") }).isNotEmpty()
    }

    @Test
    fun `the licences, in English`() = licences(Language.ENGLISH)

    @Test
    fun `the licences, in Russian`() = licences(Language.RUSSIAN)
}
