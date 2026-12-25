package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Locale

/** Texts are cleaned before anybody compares them. */
class CleaningAcceptanceTest : AcceptanceTest() {
    @Test
    fun `no text is an empty text`() {
        assertThat(Clean.text(null)).isEmpty()
        assertThat(Clean.text("")).isEmpty()
    }

    @Test
    fun `characters that look the same become the same`() {
        expect.withMessage("wide").that(Clean.text("ＯＫ")).isEqualTo("ok")
        expect.withMessage("joined").that(Clean.text("ﬁle")).isEqualTo("file")
        expect.withMessage("circled").that(Clean.text("Step ①")).isEqualTo("step 1")
        expect.withMessage("made of two characters").that(Clean.text("cafe\u0301")).isEqualTo("caf\u00E9")
        expect.withMessage("made of two characters").that(Clean.text("Мои\u0306")).isEqualTo("мо\u0439")
    }

    @Test
    fun `invisible direction marks are removed`() {
        val marks = listOf('\u200E', '\u200F', '\u061C') + ('\u202A'..'\u202E') + ('\u2066'..'\u2069')
        marks.forEach { mark ->
            val name = "U+%04X".format(mark.code)
            expect.withMessage(name).that(Clean.text("${mark}Anna$mark")).isEqualTo("anna")
        }
        expect.withMessage("inside a word").that(Clean.text("On\u200Eline")).isEqualTo("online")
        expect.withMessage("next to a space").that(Clean.text("שלח\u200F הודעה")).isEqualTo("שלח הודעה")
    }

    @Test
    fun `spaces, line breaks and unusual spaces are merged into one`() {
        expect.that(Clean.text("Go   online")).isEqualTo("go online")
        expect.that(Clean.text("Go\n\tonline")).isEqualTo("go online")
        expect.withMessage("non-breaking").that(Clean.text("Go\u00A0 online")).isEqualTo("go online")
        expect.withMessage("narrow, in Russian numbers").that(Clean.text("1\u202F299")).isEqualTo("1 299")
    }

    @Test
    fun `capital letters don't matter`() {
        expect.that(Clean.text("GO Online")).isEqualTo("go online")
        expect.that(Clean.text("ОТПРАВИТЬ")).isEqualTo("отправить")
        expect.that(Clean.text("ÜBERWEISEN")).isEqualTo("überweisen")
    }

    @Test
    fun `capital letters don't depend on the language of the phone`() {
        val before = Locale.getDefault()
        try {
            // On a Turkish phone the small letter of I is ı.
            Locale.setDefault(Locale.forLanguageTag("tr"))
            assertThat(Clean.text("SIGN IN")).isEqualTo("sign in")
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `ё becomes е, however it is written`() {
        expect.that(Clean.text("Ещё")).isEqualTo("еще")
        expect.that(Clean.text("ЁЛКА")).isEqualTo("елка")
        expect.withMessage("made of two characters").that(Clean.text("Е\u0308лка")).isEqualTo("елка")
    }

    @Test
    fun `a clean text splits into its words`() {
        assertThat(Clean.words("order by date")).containsExactly("order", "by", "date").inOrder()
        assertThat(Clean.words("отправить письмо")).containsExactly("отправить", "письмо").inOrder()
    }
}
