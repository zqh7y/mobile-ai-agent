package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.time.LocalDate

/** The switch of the service: finding it, losing it, turning everything off. */
class SwitchTest {
    /** Agreed, and on the page of the phone with the switch. */
    private fun searching(blocked: Blocked? = null) = Phone().also { it.blocked = blocked }.opens().tell(Event.Decided(agreed = true)).quiet()

    @Test
    fun `not now goes back to the chat, and practice still works`() {
        val p = Phone().opens().tell(Event.Did(Act.GoReal))
        assertThat(p.page).isEqualTo(Page.DISCLOSURE)
        p.quiet().tell(Event.Decided(agreed = false))
        assertThat(p.heard).containsExactly("DECLINED [TURN_ON] [PRACTISE]")
        assertThat(p.page).isEqualTo(Page.CHAT)
        assertThat(p.settings.agreedAt).isEqualTo(0)

        // Pressing it shows the same page again, and nothing else happens before a yes.
        p.presses(Text.TURN_ON)
        assertThat(p.page).isEqualTo(Page.DISCLOSURE)
        assertThat(p.did).doesNotContain(Effect.OpenAccessibility)
    }

    @Test
    fun `leaving the page is not a yes`() {
        val p = Phone().opens().tell(Event.Did(Act.GoReal)).later(minutes = 1).quiet().opens()
        assertThat(p.heard).isEmpty()
        p.types("new")
        assertThat(p.heard).containsExactly("> new", "NEEDS_SWITCH [TURN_ON]").inOrder()
        p.presses(Text.TURN_ON)
        assertThat(p.page).isEqualTo(Page.DISCLOSURE)
        assertThat(p.did).doesNotContain(Effect.OpenAccessibility)
    }

    @Test
    fun `the switch alone isn't a yes either`() {
        val p = Phone().opens().also { it.on = true }.quiet().tell(Event.SwitchedOn)
        assertThat(p.page).isEqualTo(Page.DISCLOSURE)
        assertThat(p.did).contains(Effect.ComeBack)
        p.quiet().tell(Event.Did(Act.Show))
        assertThat(p.todo).isEmpty()
        p.quiet().tell(Event.Decided(agreed = true))
        assertThat(p.heard).containsExactly("ON_FIRST [IDEA_ALARM] [IDEA_MESSAGE] [IDEA_HOTSPOT] [SHOW_NEW]")
        // There is nothing to look for any more.
        assertThat(p.did).doesNotContain(Effect.OpenAccessibility)
    }

    @Test
    fun `coming back without having found the switch, again and again`() {
        val p = searching()
        repeat(3) { p.later(minutes = 1).opens() }
        assertThat(p.heard).containsExactly("STILL_OFF [TURN_ON] [IT_WONT_TURN_ON]")
        p.quiet().presses(Text.IT_WONT_TURN_ON)
        assertThat(p.heard).containsExactly("WONT_TURN_ON_HELP [OPEN_APP_INFO] [TURN_ON]")
        // Only the newest one can be pressed.
        assertThat(p.chat.messages.count { m -> m.isOpen && m.choices.any { it.act == Act.TurnOn } }).isEqualTo(1)
    }

    @Test
    fun `the phone refuses the switch`() {
        assertThat(searching(Blocked.RESTRICTED).later(minutes = 1).opens().heard).containsExactly("RESTRICTED [OPEN_APP_INFO] [TURN_ON]")

        val restricted = searching(Blocked.RESTRICTED).later(minutes = 1).opens().quiet().presses(Text.OPEN_APP_INFO)
        assertThat(restricted.did).containsExactly(Effect.OpenAppInfo)
        // The same page may be needed more than once.
        assertThat(restricted.find(Text.OPEN_APP_INFO)).isNotNull()
        restricted.blocked = null
        restricted.presses(Text.TURN_ON)
        assertThat(restricted.did).contains(Effect.OpenAccessibility)

        for ((why, said) in listOf(Blocked.PROTECTED to "PROTECTED", Blocked.WORK to "WORK_PHONE")) {
            val p = searching(why)
            assertThat(p.did).isEmpty()
            assertThat(p.chat.messages.last().line).isEqualTo("$said [PRACTISE]")
            p.presses(Text.PRACTISE)
            assertThat(p.page).isEqualTo(Page.PRACTICE)
        }
    }

    @Test
    fun `the phone switched it off to save its battery`() {
        val steps = mapOf(
            Brand.OTHER to "KEEP_ON [OPEN_APP_INFO]",
            Brand.XIAOMI to "KEEP_ON_XIAOMI [OPEN_APP_INFO]",
            Brand.SAMSUNG to "KEEP_ON_SAMSUNG",
            Brand.HUAWEI to "KEEP_ON_HUAWEI",
            Brand.OPPO to "KEEP_ON_OPPO [OPEN_APP_INFO]",
        )
        assertThat(steps.keys).containsExactlyElementsIn(Brand.entries)
        for ((brand, how) in steps) {
            val p = Phone().ready().also { it.brand = brand }
            p.on = false
            p.tell(Event.SwitchedOff)
            assertThat(p.heard).containsExactly("SWITCHED_OFF [TURN_ON]", how).inOrder()
            // "Yes" is the answer to the question, not to the small line under it.
            p.quiet().types("yes")
            assertThat(p.did).contains(Effect.OpenAccessibility)
            p.on = true
            p.quiet().tell(Event.SwitchedOn)
            assertThat(p.heard).containsExactly("ON_FIRST [IDEA_ALARM] [IDEA_MESSAGE] [IDEA_HOTSPOT] [SHOW_NEW]")
            assertThat(p.did).contains(Effect.ComeBack)
        }
    }

    /** The chat of the task is open, and nobody would look for this in another one. */
    @Test
    fun `whoever comes back to the chat of a task sees there that it is off`() {
        val p = Phone().ready().withTask("Morning")
        val chat = p.tasks.single().id
        p.tell(Event.OpenedChat(chat))
        p.on = false
        p.quiet().tell(Event.SwitchedOff).later(seconds = 30).opens()
        fun asked() = p.chat.messages.filter { m -> m.chat == p.chat.memory.open && m.isOpen && m.choices.any { it.act == Act.TurnOn } }
        assertThat(asked()).hasSize(1)
        // Not once more each time.
        p.later(seconds = 30).opens()
        assertThat(asked()).hasSize(1)
        p.quiet().types("yes")
        assertThat(p.did).contains(Effect.OpenAccessibility)
        p.on = true
        p.tell(Event.SwitchedOn)
        assertThat(p.chat.messages.none { m -> m.isOpen && m.choices.any { it.act == Act.TurnOn } }).isTrue()
    }

    @Test
    fun `whoever switches it on by hand reads that in the chat of the task, too`() {
        val p = Phone().ready().withTask("Morning")
        val chat = p.tasks.single().id
        p.tell(Event.OpenedChat(chat))
        fun last() = (p.chat.messages.last { it.chat == chat }.body as? Body.Said)?.words?.text
        repeat(2) {
            p.on = false
            p.tell(Event.SwitchedOff).later(seconds = 30).opens()
            assertThat(last()).isEqualTo(Text.SWITCHED_OFF)
            p.on = true
            p.tell(Event.SwitchedOn).opens()
            assertThat(p.chat.memory.open).isEqualTo(chat)
            assertThat(last()).isEqualTo(Text.ON_AGAIN)
        }
    }

    @Test
    fun `it is noticed late that the phone switched it off`() {
        val p = Phone().ready().withTask("Morning")
        p.on = false
        p.quiet().later(days = 1).opens()
        // What matters most stands next to the thumb.
        assertThat(p.heard).containsExactly("HOME", "= Morning [SHOW_NEW] [ALL_TASKS]", "SWITCHED_OFF [TURN_ON]", "KEEP_ON [OPEN_APP_INFO]").inOrder()
        p.quiet().later(days = 1).opens()
        assertThat(p.heard).containsExactly("HOME", "= Morning [SHOW_NEW] [ALL_TASKS]", "SWITCHED_OFF [TURN_ON]").inOrder()
        assertThat(p.chat.messages.count { m -> m.isOpen && m.choices.any { it.act == Act.TurnOn } }).isEqualTo(1)
    }

    @Test
    fun `turning everything off takes one press, and it isn't the phone's fault then`() {
        val p = Phone().ready().withTask("Morning").types("turn off")
        assertThat(p.heard).containsExactly("> turn off", "PAUSE_ALL_Q [TURN_OFF] [CANCEL]").inOrder()
        assertThat(p.on).isTrue()
        p.quiet().presses(Text.TURN_OFF)
        assertThat(p.on).isFalse()
        assertThat(p.heard).containsExactly("PAUSED_ALL [TURN_ON]")
        p.quiet().tell(Event.SwitchedOff)
        assertThat(p.heard).isEmpty()

        p.quiet().pressesTask("Morning")
        assertThat(p.heard).containsExactly("NEEDS_SWITCH [TURN_ON]")
        assertThat(p.todo).isEmpty()

        p.presses(Text.TURN_ON).also { it.on = true }
        p.quiet().tell(Event.SwitchedOn)
        assertThat(p.heard).containsExactly("ON_AGAIN", "HOME", "= Morning [SHOW_NEW] [ALL_TASKS]").inOrder()
    }

    @Test
    fun `an old question can't turn everything off`() {
        val p = Phone().ready().withTask("Morning").types("pause everything")
        val old = checkNotNull(p.find(Text.TURN_OFF))
        p.types("clear the chat").quiet().tell(Event.Chose(old.first.id, old.second))
        assertThat(p.on).isTrue()
        assertThat(p.heard).containsExactly("PAUSE_ALL_Q [TURN_OFF] [CANCEL]")
        p.types("yes")
        assertThat(p.on).isFalse()
        assertThat(p.tasks).hasSize(1)
    }

    @Test
    fun `new terms are said once, and going on accepts them`() {
        val p = Phone().ready().withTask("Morning")
        p.terms = 2
        p.quiet().later(days = 1).opens()
        assertThat(p.heard).containsExactly("HOME", "= Morning [SHOW_NEW] [ALL_TASKS]", "TERMS_CHANGED(TERMS)").inOrder()
        assertThat(p.chat.memory.terms).isEqualTo(1)
        // Reading them isn't going on.
        p.tell(Event.Did(Act.Open(Page.TERMS)))
        assertThat(p.chat.memory.terms).isEqualTo(1)
        p.quiet().later(days = 1).opens()
        assertThat(p.heard).doesNotContain("TERMS_CHANGED(TERMS)")
        p.types("tasks")
        assertThat(p.chat.memory.terms).isEqualTo(2)
    }

    @Test
    fun `a morning run in between doesn't keep the fresh start away`() {
        val p = Phone().ready().withTask("Morning").types("morning every day at 8")
        p.at("2026-12-26T08:00:05").also { it.page = null }.looksAtTheClock().answers(run = true).runs()
        p.quiet().at("2026-12-26T08:12:00").opens()
        assertThat(p.heard).containsExactly("HOME", "= Morning [SHOW_NEW] [ALL_TASKS]").inOrder()
        // Whoever is called by the app comes to see just that.
        p.at("2026-12-27T08:00:05").also { it.page = null }.looksAtTheClock().answers(run = true)
        p.lab.noShift = true
        p.lab.help = Lab.Help.AWAY
        p.quiet().runs(turn = { it })
        assertThat(p.did).contains(Effect.ComeBack)
        val said = p.heard
        p.opens()
        assertThat(p.heard).isEqualTo(said)
    }

    @Test
    fun `it is known when the terms were accepted, and reading them by typing isn't accepting`() {
        val p = Phone().opens()
        for (line in listOf("terms", "privacy policy", "условия")) {
            p.types(line)
            assertWithMessage(line).that(p.chat.memory.terms).isEqualTo(0)
            assertThat(p.chat.memory.termsAt).isEqualTo(0)
        }
        p.later(minutes = 1).types("hello")
        assertThat(p.chat.memory.terms).isEqualTo(1)
        val at = p.moment.clock
        assertThat(p.chat.memory.termsAt).isEqualTo(at)
        p.later(days = 1).opens().types("help")
        assertThat(p.chat.memory.termsAt).isEqualTo(at)
        // The new ones, and an answer in between.
        p.terms = 2
        p.later(days = 1).opens().types("terms")
        assertThat(p.chat.memory.terms).isEqualTo(1)
        p.types("help")
        assertThat(p.chat.memory.terms).isEqualTo(2)
        assertThat(p.chat.memory.termsAt).isEqualTo(p.moment.clock)
    }

    @Test
    fun `new terms count from their day, and nobody accepts them before`() {
        val p = Phone().ready().withTask("Morning").types("tasks")
        p.terms = 2
        p.termsFrom = LocalDate.parse("2027-01-25")
        p.later(days = 1).opens().quiet()
        p.later(minutes = 40).opens()
        assertThat(p.chat.messages.map { it.line }).contains("TERMS_CHANGE_ON(TERMS, 2027-01-25)")
        assertThat(p.chat.messages.count { "TERMS_CHANGE" in it.line }).isEqualTo(1)
        for (day in listOf("2026-12-28", "2027-01-24")) assertThat(p.at("${day}T10:00:00").opens().types("tasks").chat.memory.terms).isEqualTo(1)
        assertThat(p.at("2027-01-25T10:00:00").opens().chat.memory.terms).isEqualTo(1)
        assertThat(p.types("tasks").chat.memory.terms).isEqualTo(2)
        // Whoever comes later reads that they have changed.
        val q = Phone().ready().withTask("Morning").types("tasks")
        q.terms = 2
        q.termsFrom = LocalDate.parse("2027-01-25")
        assertThat(q.at("2027-02-01T10:00:00").opens().heard.last()).isEqualTo("TERMS_CHANGED(TERMS)")
        // Somebody new accepts what he sees.
        val r = Phone()
        r.terms = 2
        r.termsFrom = LocalDate.parse("2027-01-25")
        assertThat(r.opens().types("hello").chat.memory.terms).isEqualTo(2)
    }
}
