package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Doer
import org.junit.Test

/** Whole conversations, from the first word to the last. */
class ConversationTest {
    @Test
    fun `whoever doesn't want to practise is two presses away from the settings, and the page about the permission still comes`() {
        val p = Phone().opens().quiet().presses(Text.IN_MY_APPS)
        assertThat(p.page).isEqualTo(Page.DISCLOSURE)
        assertThat(p.did).doesNotContain(Effect.OpenAccessibility)
        p.quiet().tell(Event.Decided(agreed = true))
        assertThat(p.did).contains(Effect.OpenAccessibility)
    }

    @Test
    fun `the first minute, up to the first own task`() {
        val p = Phone()

        p.opens()
        assertThat(p.heard).containsExactly("HELLO [TRY_IT] [IN_MY_APPS]", "ACCEPT(TERMS, PRIVACY_POLICY)").inOrder()

        p.quiet().presses(Text.TRY_IT)
        assertThat(p.page).isEqualTo(Page.PRACTICE)

        p.tell(Event.Practised)
        assertThat(p.heard).containsExactly("PRACTICE_DONE [IN_MY_APPS] [AGAIN]")
        p.tell(Event.Did(Act.GoReal))
        assertThat(p.page).isEqualTo(Page.DISCLOSURE)

        p.quiet().tell(Event.Decided(agreed = true))
        assertThat(p.heard).containsExactly("WAIT_FOR_SWITCH(app) [IT_WONT_TURN_ON]")
        assertThat(p.did).containsExactly(Effect.Change(p.settings), Effect.Open(Page.CHAT), Effect.OpenAccessibility).inOrder()

        p.on = true
        p.quiet().later(seconds = 30).tell(Event.SwitchedOn)
        assertThat(p.heard).containsExactly("ON_FIRST [IDEA_ALARM] [IDEA_MESSAGE] [IDEA_HOTSPOT] [SHOW_NEW]")
        assertThat(p.did).contains(Effect.ComeBack)

        p.quiet().opens()
        assertThat(p.heard).isEmpty()

        p.presses(Text.IDEA_ALARM).shows {
            open("Clock")
            tap("Early alarm")
        }
        assertThat(p.heard).containsExactly("GOT_IT(2)", "steps: open Clock, turn_on Early alarm", "Q_SWITCH_ON(Early alarm) [SWITCH_ON] [FLIP]").inOrder()

        p.quiet().presses(Text.SWITCH_ON)
        assertThat(p.heard).containsExactly("NAME_IT(Clock: early alarm) [OK] [RENAME]")

        p.quiet().presses(Text.OK)
        assertThat(p.heard).containsExactly("= Clock: early alarm", "TRY_FREE [*RUN] [LATER]").inOrder()

        p.lab.alarm = false
        p.quiet().presses(Text.RUN).runs()
        assertThat(p.lab.alarm).isTrue()
        assertThat(p.heard).containsExactly("FINISHED(1)", "OK_Q [YES] [NO]").inOrder()
        assertThat(p.tokens.used).isEqualTo(0)

        p.quiet().presses(Text.YES)
        assertThat(p.heard).containsExactly("SAVED [WHEN_WORD] [SHOW_NEW]")
    }

    private fun game() = Phone().ready().also { p ->
        p.types("new").shows {
            open("Game")
            tap("Continue")
        }
    }

    private val question = "Q_COSTS(Continue) [COSTS] [COSTS_NOTHING]"

    /** Whether the app pressed "Continue" by itself in this run. */
    private fun Phone.pressed(says: String = lab.gameSays): Boolean {
        lab.gameSays = says
        lab.closeAll()
        lab.help = Lab.Help.AWAY
        val before = lab.goesOn
        quiet().types("continue the game").runs()
        return lab.goesOn > before
    }

    @Test
    fun `a button that may cost something is asked about once, and a no holds until the page says something new`() {
        val p = game()
        assertThat(p.heard.last()).isEqualTo(question)
        // As long as he hasn't answered it is his.
        assertThat(p.tasks.single().steps.last().doer).isEqualTo(Doer.USER)

        p.quiet().presses(Text.COSTS_NOTHING)
        assertThat(p.tasks.single().steps.last().doer).isEqualTo(Doer.APP)
        p.presses(Text.RENAME).types("Continue the game").presses(Text.LATER)
        assertThat(p.pressed()).isTrue()
        // The number is another one every day.
        assertThat(p.pressed("You have 7 coins")).isTrue()
        assertThat(p.heard).doesNotContain(question)

        assertThat(p.pressed("You have 7 coins. Your progress will be lost for good")).isFalse()
        assertThat(p.lab.asked).hasSize(1)
        assertThat(p.heard).contains(question)
        // Nobody answers. Then it stays his, and he isn't asked every day.
        assertThat(p.pressed()).isFalse()
        assertThat(p.heard).doesNotContain(question)
        assertThat(p.tasks.single().steps.last().doer).isEqualTo(Doer.USER)
    }

    @Test
    fun `after a run the same question can still be answered`() {
        val p = game().presses(Text.COSTS_NOTHING).presses(Text.RENAME).types("Continue the game").presses(Text.LATER)
        val lost = "You have 7 coins. Your progress will be lost for good"
        assertThat(p.pressed(lost)).isFalse()
        p.quiet().types("no")
        assertThat(p.heard).containsExactly("> no", "CHANGED").inOrder()
        assertThat(p.pressed(lost)).isTrue()
        assertThat(p.heard).doesNotContain(question)
    }

    @Test
    fun `a button that costs something is his, whatever way he says it`() {
        for (answer in listOf("yes", "later", "cancel", "don't")) {
            val p = game()
            p.quiet().types(answer)
            assertThat(p.heard.last()).startsWith("NAME_IT(")
            p.presses(Text.RENAME).types("Continue the game").presses(Text.LATER)
            assertThat(p.tasks.single().steps.last().doer).isEqualTo(Doer.USER)
            assertThat(p.pressed()).isFalse()
            assertThat(p.heard).doesNotContain(question)
        }
    }

    @Test
    fun `a task from a file or from before is asked about after its next run`() {
        val p = game().presses(Text.COSTS_NOTHING).presses(Text.RENAME).types("Continue the game").presses(Text.LATER)
        // Nothing about it comes along, see DistrustTest.
        p.tasks = p.tasks.map { t -> t.copy(steps = t.steps.map { it.copy(doubt = null) }) }
        assertThat(p.pressed()).isFalse()
        assertThat(p.heard).contains(question)
        p.presses(Text.COSTS_NOTHING)
        assertThat(p.pressed()).isTrue()
    }

    @Test
    fun `streaks for five friends, and a sixth one later`() {
        val p = Phone(Lab(friends + listOf("Flo", "Gus"))).ready()

        p.types("new").shows {
            open("Chat")
            friends.forEach {
                tap(it)
                send("hi")
                back()
            }
        }
        assertThat(p.heard).containsExactly(
            "> new",
            "GOT_IT(21)",
            "steps: open Chat, for Anna+Ben+Cleo+Dan+Eva: type hi, press Send",
            "Q_TEXT(hi) [SAME_TEXT] [ASK_ME]",
        ).inOrder()

        p.quiet().presses(Text.SAME_TEXT)
        assertThat(p.heard).containsExactly("NAME_IT(Chat: Anna, Ben, Cleo, Dan, Eva) [OK] [RENAME]")

        p.quiet().presses(Text.RENAME).types("Streaks")
        assertThat(p.heard).containsExactly(
            "NEW_NAME [CANCEL]",
            "> Streaks",
            "= Streaks",
            "OTHER_RULES",
            "TRY_SENDS [*RUN] [LATER]",
        ).inOrder()

        // The user has just sent them himself, so he waits until tomorrow.
        p.presses(Text.LATER)
        p.lab.got.clear()
        p.later(days = 1).quiet().opens()
        assertThat(p.heard).containsExactly("HOME", "= Streaks [SHOW_NEW] [ALL_TASKS]").inOrder()

        p.quiet().pressesTask("Streaks").runs()
        assertThat(p.lab.got).containsExactlyElementsIn(friends.map { it to "hi" }).inOrder()
        assertThat(p.heard).containsExactly("FINISHED(18)", "OK_Q [YES] [NO]").inOrder()
        p.presses(Text.YES)

        // One more friend. The others don't hear from him again.
        p.lab.got.clear()
        p.quiet().types("add to streaks")
        assertThat(p.heard).containsExactly("> add to streaks", "ONLY_OPEN", "IT_COUNTS [*OK] [CANCEL]").inOrder()
        p.quiet().presses(Text.OK).runs()
        assertThat(p.lab.got).isEmpty()
        p.shows {
            tap("Flo")
            send("hi")
            back()
        }
        assertThat(p.lab.got).containsExactly("Flo" to "hi")
        assertThat(p.heard).containsExactly("ADDED_PERSON(Flo)", "steps: open Chat, for Anna+Ben+Cleo+Dan+Eva+Flo: type hi, press Send").inOrder()

        p.lab.got.clear()
        p.later(days = 1).quiet().types("streaks").runs()
        assertThat(p.lab.got).containsExactlyElementsIn((friends + "Flo").map { it to "hi" }).inOrder()
    }

    @Test
    fun `a run that was stopped goes on, and nobody gets it twice`() {
        val p = streaks()

        p.types("run streaks").runs(stopBefore = { it.once && it.person == "Cleo" })
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Ben" to "hi").inOrder()
        assertThat(p.heard).containsExactly("> run streaks", "STOPPED(12)", "SENT_ALREADY(Anna+Ben) [*GO_ON] [STEP_WAS_WRONG]").inOrder()

        p.quiet().presses(Text.GO_ON).runs()
        assertThat(p.lab.got).containsExactlyElementsIn(friends.map { it to "hi" }).inOrder()
        assertThat(p.heard).containsExactly("FINISHED(9)")
    }

    @Test
    fun `whoever starts it again after a stop is asked where to go on`() {
        val p = streaks()
        p.types("run streaks").runs(stopBefore = { it.once && it.person == "Cleo" })

        p.quiet().later(minutes = 50).types("streaks")
        assertThat(p.heard).containsExactly("> streaks", "GOT_TODAY(Anna+Ben)", "UNFINISHED(Streaks) [*GO_ON] [*FROM_START]").inOrder()
        p.types("yes").runs()

        assertThat(p.lab.got).containsExactlyElementsIn(friends.map { it to "hi" }).inOrder()
        // The next day it's a new one for everybody.
        p.later(days = 1).types("streaks").runs(stopBefore = { it.once && it.person == "Ben" })
        p.later(days = 1).types("streaks").runs()
        assertThat(p.lab.got.drop(5).map { it.first }).containsExactlyElementsIn(listOf("Anna") + friends).inOrder()
    }

    @Test
    fun `every day at eight`() {
        val p = streaks()

        p.types("streaks every day at 8")
        assertThat(p.heard).containsExactly("> streaks every day at 8", "TIME_SET_DAILY(Streaks, 8:00)").inOrder()
        assertThat(p.did).contains(Effect.AskNotifications)

        p.at("2026-12-27T08:00:05").quiet().page = null
        p.looksAtTheClock()
        assertThat(p.did).containsExactly(Effect.CountDown(p.task("Streaks").id))
        p.answers(run = true).runs()
        assertThat(p.lab.got).hasSize(5)
        assertThat(p.heard).containsExactly("= Streaks", "FINISHED(12)").inOrder()
        // It worked, so nobody has to look at it.
        assertThat(p.page).isNull()

        p.looksAtTheClock()
        assertThat(p.todo).isEmpty()
        p.at("2026-12-28T08:00:00").looksAtTheClock()
        p.answers(run = false)
        assertThat(p.todo).isEmpty()
        assertThat(p.lab.got).hasSize(5)
    }

    private val friends = listOf("Anna", "Ben", "Cleo", "Dan", "Eva")

    /** On the day after they were shown, and it worked before. */
    private fun streaks(): Phone {
        val p = Phone(Lab(friends + listOf("Flo", "Gus"))).ready()
        p.types("new").shows {
            open("Chat")
            friends.forEach {
                tap(it)
                send("hi")
                back()
            }
        }
        p.presses(Text.SAME_TEXT).presses(Text.RENAME).types("Streaks").presses(Text.RUN).runs().presses(Text.YES)
        p.lab.got.clear()
        return p.later(days = 1).also { it.opens() }.quiet()
    }
}
