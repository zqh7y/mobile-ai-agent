package com.zqh7y.showonce.service.words

import android.content.res.Configuration
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StepWordsTest {
    private fun words(language: String): StepWords {
        val app = RuntimeEnvironment.getApplication()
        return StepWords(app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }))
    }

    private val mark = Mark("com.book", role = Role.BUTTON, text = "25", place = Place(0.1f, 0.1f, 0.2f, 0.2f))

    private fun day(date: String?) = Step("1", StepKind.PICK_DATE, mark, values = StepValues(date = date, dateLabel = "25"))

    /** "Press “December 26, 2026” yourself. I'll remember." */
    @Test
    fun `a question names a day the way people write it`() {
        assertThat(words("en-US").name(day("2026-12-26"))).isEqualTo("December 26, 2026")
        assertThat(words("ru").name(day("2026-12-26"))).startsWith("26 декабря 2026")
    }

    @Test
    fun `the day of the show is never named instead of today`() {
        assertThat(words("en-US").name(day(null))).isNull()
    }
}
