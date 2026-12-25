package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.TaskState
import org.junit.Test

/** Five different people, from the first word on. */
class WholeConversationsAcceptanceTest {
    private val Phone.last: Message get() = chat.messages.last { it.who == Who.APP }
    private val Phone.started: List<String> get() = todo.filterIsInstance<Effect.Run>().map { it.request.task.name }

    @Test
    fun `the courier writes everything, in Russian and in a hurry`() {
        val p = Phone().opens().types("да")
        assertThat(p.page).isEqualTo(Page.PRACTICE)
        p.tell(Event.Practised).types("новое").types("да")
        assertThat(p.page).isEqualTo(Page.DISCLOSURE)
        p.tell(Event.Decided(true))
        assertThat(p.last.text).isEqualTo(Text.WAIT_FOR_SWITCH)
        p.on = true
        p.tell(Event.SwitchedOn).types("ок").shows {
            open("Taxi")
            tap("Go online")
        }
        p.types("ок")
        assertThat(p.last.text).isEqualTo(Text.TRY_FREE)
        p.lab.online = false
        p.types("да").runs().types("да")
        assertThat(p.lab.online).isTrue()
        assertThat(p.tasks.single().state).isEqualTo(TaskState.WORKS)

        p.lab.online = false
        p.later(days = 1).opens().types("переменуй taxi в смена").types("да")
        assertThat(p.tasks.map { it.name }).containsExactly("смена")
        assertThat(p.types("запусти смену").started).containsExactly("смена")
        p.runs()
        assertThat(p.lab.online).isTrue()
    }

    @Test
    fun `whoever is afraid of breaking something can say no to deleting, clearing and switching off`() {
        for ((line, no) in listOf(
            "delete clinic" to "no",
            "удали clinic" to "нет",
            "clear chat" to "cancel",
            "очисти чат" to "отмена",
            "turn off" to "later",
            "выключись" to "не надо",
        )) {
            val p = Phone().ready().withTask("Clinic").types(line)
            assertWithMessage("'$line' asks first").that(p.last.asks).isTrue()
            p.types(no)
            assertThat(p.tasks.map { it.name }).containsExactly("Clinic")
            assertThat(p.did.filter { it is Effect.Forget || it is Effect.SwitchOff }).isEmpty()
            assertWithMessage("'$no' to '$line' is an answer").that(p.last.text).isEqualTo(Text.OK)
            assertThat(p.chat.messages.map { it.line }).contains("= Clinic")
        }
    }

    @Test
    fun `the shop worker writes another report every evening, also when the app dies in between`() {
        val p = Phone(Lab(listOf("Office"))).ready().types("new").shows {
            open("Chat")
            tap("Office")
            send("5 sold")
        }
        p.presses(Text.ALWAYS).presses(Text.ASK_ME).presses(Text.RENAME).types("Evening report").types("later")
        p.lab.got.clear()
        p.later(days = 1).opens().types("evening reprot")
        if (p.last.text == Text.DID_YOU_MEAN) p.types("yes")
        assertThat(p.last.line).startsWith("ASK_TEXT")
        assertThat(p.started).isEmpty()
        p.dies().opens().types("7 sold, 1 came back").runs()
        assertThat(p.lab.got).containsExactly("Office" to "7 sold, 1 came back")
        // Whatever is typed now is no report any more.
        p.types("yes").types("nothing else today")
        assertThat(p.started).isEmpty()
        assertThat(p.lab.got).hasSize(1)
    }

    @Test
    fun `the student is stopped halfway, does something else, and everybody hears it once`() {
        val p = Phone(Lab(listOf("Mum", "Anna", "Ben"))).ready().withMessages("I'm home", "Mum", "Anna", "Ben").withTask("Alarm")
        p.types("i'm home")
        assertThat(p.started).containsExactly("I'm home")
        // Two things at once: the second one has to wait.
        p.types("alarm")
        assertThat(p.started).containsExactly("I'm home")
        assertThat(p.last.text).isEqualTo(Text.BUSY)
        p.runs { it.once && it.person == "Anna" }.dies().opens()
        p.types("alarm").runs().types("yes")
        p.types("i'm home")
        assertThat(p.last.line).isEqualTo("UNFINISHED(I'm home) [*GO_ON] [*FROM_START]")
        p.types("yes").runs()
        assertThat(p.lab.got.map { it.first }).containsExactly("Mum", "Anna", "Ben").inOrder()
    }

    @Test
    fun `with shaking hands everything is pressed twice and happens once`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben")
        p.pressesTask("Streaks").pressesTask("Streaks")
        assertThat(p.started).hasSize(1)
        p.runs().quiet()
        val question = p.last
        p.tell(Event.Chose(question.id, 0)).tell(Event.Chose(question.id, 0)).tell(Event.Chose(question.id, 1))
        assertThat(p.heard.filterNot { it.startsWith("SAVED") }).isEmpty()
        assertThat(p.lab.got.map { it.first }).containsExactly("Anna", "Ben").inOrder()

        p.later(days = 1).types("sstreaks")
        val meant = p.last
        assertThat(meant.line).isEqualTo("DID_YOU_MEAN(Streaks) [*YES] [CANCEL]")
        p.tell(Event.Chose(meant.id, 0)).tell(Event.Chose(meant.id, 0))
        assertThat(p.started).hasSize(1)
    }

    @Test
    fun `the app dies while it watches, and the next show works`() {
        val p = Phone().ready().types("new").dies().opens()
        assertThat(p.last.line).isEqualTo("SHOW_BROKE [SHOW_NEW]")
        p.types("новое").shows {
            open("Taxi")
            tap("Go online")
        }
        assertThat(p.last.text).isEqualTo(Text.NAME_IT)
    }

    @Test
    fun `one more friend by typing, and nobody hears it on the way`() {
        val p = Phone(Lab(listOf("Anna", "Ben", "Dana"))).ready().withMessages("Стрики", "Anna", "Ben").types("добавь в стирки")
        assertThat(p.last.line).isEqualTo("IT_COUNTS [*OK] [CANCEL]")
        p.types("да").runs()
        assertThat(p.lab.got).isEmpty()
        p.shows {
            tap("Dana")
            send("hi")
            back()
        }
        assertThat(p.task("Стрики").groups.single().members.map { it.name }).containsExactly("Anna", "Ben", "Dana").inOrder()
    }

    @Test
    fun `a run that the clock started says which task it was`() {
        val p = Phone().ready().withTask("Morning").types("morning every day at 8").later(minutes = 21 * 60 + 55).types("tokens")
        p.later(minutes = 5).quiet().looksAtTheClock().answers(run = true).runs()
        assertWithMessage("five minutes after 'tokens': ${p.heard}").that(p.heard.any { "Morning" in it }).isTrue()
    }
}
