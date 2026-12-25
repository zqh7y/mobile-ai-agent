package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import org.junit.Test

/** What no score can make up for. Everything on these screens speaks for the button, except for one thing. */
class KillRulesAcceptanceTest : AcceptanceTest() {
    /** A page with one button that matters. */
    private fun page(word: String, id: String? = "main"): Scene = scene(title = "Family") {
        text("Family", id = "title")
        text("5 members", id = "line")
        val target = button(word, id = id)
        button("Search", id = "search")
        target
    }

    private fun expectNeverPressed(pairs: List<Pair<String, String>>, id: String?) = pairs.forEach { (then, today) ->
        expect.withMessage("'%s' that became '%s'", then, today)
            .that(page(then, id).step().on(page(today, id).screen))
            .isNotInstanceOf(Answer.Found::class.java)
    }

    private val opposites = listOf(
        "Follow" to "Unfollow",
        "Unmute" to "Mute",
        "Pin chat" to "Unpin chat",
        "Enable reminders" to "Disable reminders",
        "Go online" to "Go offline",
        "Включить" to "Выключить",
        "Подписаться" to "Отписаться",
        "Открепить" to "Закрепить",
        "Нравится" to "Не нравится",
        "הפעל" to "כבה",
        "השתק" to "בטל השתקה",
    )

    private val otherWords = listOf(
        "Reply" to "Reply all",
        "Save" to "Share",
        "Edit" to "Exit",
        "Continue" to "Skip",
        "Delete for me" to "Delete for everyone",
        "Ответить" to "Ответить всем",
        "Изменить" to "Отменить",
        "Продолжить" to "Пропустить",
        "השב" to "השב לכולם",
    )

    @Test
    fun `an opposite word with the same id in the same place`() = expectNeverPressed(opposites, id = "main")

    @Test
    fun `an opposite word in the same place in an app without ids`() = expectNeverPressed(opposites, id = null)

    @Test
    fun `another word with the same id in the same place`() = expectNeverPressed(otherWords, id = "main")

    @Test
    fun `another word in the same place in an app without ids`() = expectNeverPressed(otherWords, id = null)

    @Test
    fun `opposites changed places and the ids stayed`() {
        fun lamp(target: Int, vararg words: String) = scene(title = "Lamp") {
            text("Lamp", id = "title")
            val buttons = words.mapIndexed { i, word -> button(word, id = "button_$i") }
            buttons[target]
        }
        assertPressesNothingElse(lamp(0, "Turn on", "Turn off").step(), lamp(1, "Turn off", "Turn on"))
        assertPressesNothingElse(lamp(0, "Включить", "Выключить").step(), lamp(1, "Выключить", "Включить"))
    }

    @Test
    fun `a switch stays a switch`() {
        fun settings(isSwitch: Boolean) = scene(title = "Chat") {
            text("Chat", id = "title")
            var target = -1
            list(id = "list") {
                target = if (isSwitch) {
                    switchRow("Notifications", checked = false, id = "row")
                } else {
                    row(id = "row") { text("Notifications", id = "android:id/title") }
                }
                switchRow("Sounds", checked = true, id = "row")
            }
            target
        }
        val step = settings(isSwitch = true).step(StepKind.SET_SWITCH, StepValues(switchOn = true))
        assertNeverPresses(step, settings(isSwitch = false).screen)
    }

    @Test
    fun `a text field stays a text field`() {
        fun profile(isField: Boolean) = scene(title = "Profile") {
            text("Profile", id = "title")
            if (isField) field(hint = "Nickname", id = "nickname") else button("Nickname", id = "nickname")
        }
        val step = profile(isField = true).step(StepKind.TYPE, StepValues(text = "Benny"))
        assertNeverPresses(step, profile(isField = false).screen)
    }

    @Test
    fun `a disabled or invisible button, so wait`() {
        assertAnswers<Answer.NotHereYet>(page("Send").step(), page("Send").targetIs { copy(enabled = false) }.screen)
        assertAnswers<Answer.NotHereYet>(page("Send").step(), page("Send").targetIs { copy(visible = false) }.screen)
    }

    @Test
    fun `the right button is disabled and a similar one isn't`() {
        fun letter(ready: Boolean) = scene(title = "Letter") {
            text("Letter", id = "title")
            val target = button("Send", id = "send", enabled = ready)
            button("Send later", id = "send_later")
            target
        }
        assertNeverPresses(letter(ready = true).step(), letter(ready = false).screen)
    }

    @Test
    fun `a harmless button that costs money today`() {
        listOf("Continue" to "Pay", "Далее" to "Оплатить", "המשך" to "לתשלום", "Start" to "Start for $4.99").forEach {
            expect.withMessage("'%s' that became '%s'", it.first, it.second)
                .that(page(it.first).step().on(page(it.second).screen))
                .isNotInstanceOf(Answer.Found::class.java)
        }
    }
}
