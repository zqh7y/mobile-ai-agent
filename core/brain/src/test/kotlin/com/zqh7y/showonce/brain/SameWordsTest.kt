package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Whoever writes the same words to somebody every day has a page full of them. */
class SameWordsTest {
    /** The newest stands right above the field, and what has no room left is gone at the top. */
    private fun chat(vararg lines: String, room: Int = 12) = Look(
        screen("com.example.chat", title = "Olga") {
            text("Olga", box = Box(160, 140, 400, 240))
            list(id = "messages", box = Box(0, 260, 1080, 2200)) {
                val seen = lines.toList().takeLast(room)
                seen.forEachIndexed { i, l ->
                    val top = 2200 - (seen.size - i) * 150
                    val box = if (l.firstOrNull()?.isDigit() == true) Box(480, top, 600, top + 60) else Box(900, top, 1040, top + 120)
                    group(id = "line", box = Box(0, top, 1080, top + 140)) { if (l.isNotEmpty()) text(l, box = box) }
                }
            }
            field(hint = "Message", id = "field", box = Box(150, 2210, 930, 2330))
        },
    )

    private val before = arrayOf("8:00", "hey", "hey", "9:51", "hey", "hey", "hey", "hey", "hey", "9:56", "hey", "hey", "hey", "hey")

    @Test
    fun `one more below the last hour went out, also when the page is full`() {
        assertThat(SentText.wentOut(chat(*before), chat(*before, "hey"), "hey")).isTrue()
    }

    @Test
    fun `nothing new is nothing new`() {
        assertThat(SentText.wentOut(chat(*before), chat(*before), "hey")).isFalse()
        // Only older ones came at the top.
        assertThat(SentText.wentOut(chat(*before, room = 9), chat(*before, room = 12), "hey")).isFalse()
    }

    @Test
    fun `an empty line below the newest message changes nothing about that`() {
        assertThat(SentText.wentOut(chat(*before, ""), chat(*before, "hey", ""), "hey")).isTrue()
        assertThat(SentText.wentOut(chat(*before, ""), chat(*before, ""), "hey")).isFalse()
        assertThat(SentText.wentOut(chat(*before, "", room = 9), chat(*before, "", room = 12), "hey")).isFalse()
        // The line at the end was a picture of hers, and only now something stands below it.
        assertThat(SentText.wentOut(chat(*before, ""), chat(*before, "", "hey"), "hey")).isTrue()
        assertThat(SentText.wentOut(chat(*before), chat(*before, ""), "hey")).isFalse()
    }

    @Test
    fun `the same words with the same word below them, one pair more`() {
        val pair = arrayOf("hey", "Got there")
        assertThat(SentText.wentOut(chat(*pair), chat(*pair, *pair), "hey")).isTrue()
        assertThat(SentText.wentOut(chat(*pair), chat(*pair), "hey")).isFalse()
    }
}
