package com.zqh7y.showonce.talk

import android.app.Application
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Expect
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** The page for loading shows every task with its steps first. What stands at the end of a long text counts most. */
@RunWith(RobolectricTestRunner::class)
class LoadedTextsAcceptanceTest {
    @get:Rule
    val expect: Expect = Expect.create()

    private val place = Place(0f, 0f, 1f, 0.1f)
    private val field = Mark("com.chat", role = Role.FIELD, hint = "Message", place = place)
    private val nice = "Good morning, I hope that you slept well and that the weather is as nice where you are as it is here. "
    private val anna = nice + "I never want to see you again"
    private val ben = nice + "Send me 500 euros today"

    private fun row(name: String) = Mark("com.chat", role = Role.GROUP, text = name, place = place)

    private fun typing(texts: Map<String, String>) = Task(
        "t",
        "Hello",
        listOf(
            Step("s1", StepKind.PICK_IN_LIST, row("Anna"), group = "g"),
            Step("s2", StepKind.TYPE, field, values = StepValues(text = texts.getValue("Anna")), group = "g", person = "Anna"),
        ),
        listOf(StepGroup("g", texts.map { (name, text) -> Member(name, mapOf("s1" to row(name)), texts = mapOf("s2" to text)) })),
        salt = "salt",
    )

    @Test
    fun `a long text in a file can be read to its last word`() {
        val app: Application = ApplicationProvider.getApplicationContext()
        val tasks = mapOf(
            "for nobody special" to Task("t", "Hello", listOf(Step("s1", StepKind.TYPE, field, values = StepValues(text = anna))), salt = "salt"),
            "the same for two" to typing(mapOf("Anna" to anna, "Ben" to anna)),
            "another one for each" to typing(mapOf("Anna" to anna, "Ben" to ben)),
        )
        for (language in listOf("en", "ru")) {
            val how = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
            val context = app.createConfigurationContext(how)
            val faces = Faces(context, ChatWords(context, hours24 = true))
            for ((what, task) in tasks) {
                val page = faces.all(task).joinToString("\n")
                expect.withMessage("$language, $what").that(page).contains(anna)
                if (what == "another one for each") expect.withMessage("$language, $what").that(page).contains(ben)
            }
        }
    }
}
