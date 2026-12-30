package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.Theme
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TokenState
import com.zqh7y.showonce.tokens.Tokens
import org.junit.Test

/** Everything that is only said: questions about the app, tokens, plans, files, and what went wrong with the phone. */
class SmallTalkTest {
    private val sold = Offers("$2.99", "$49")

    // ---- About the app ----------------------------------------------------------------------------------------------

    @Test
    fun `help, and it uses a name the user knows`() {
        val p = Phone().ready().types("what can you do")
        assertThat(p.heard.drop(1)).containsExactly("HELP [SHOW_NEW]")
        p.withTask("Morning").types("помощь")
        assertThat(p.heard.drop(1)).containsExactly("HELP", "HELP_EXAMPLES(Morning) [SHOW_NEW] [ALL_TASKS]").inOrder()
    }

    @Test
    fun `it says what it is and what it sees`() {
        val p = Phone().ready()
        for (q in listOf("are you an ai?", "ты ии", "are you a robot", "are you a bot")) assertWithMessage(q).that(p.quiet().types(q).heard.last()).isEqualTo("NOT_AI")
        for (q in listOf("what do you see", "is it safe", "это безопасно?", "что ты видишь")) {
            assertWithMessage(q).that(p.quiet().types(q).heard.last()).isEqualTo("PRIVACY [READ_ALL]")
        }
        p.presses(Text.READ_ALL)
        assertThat(p.page).isEqualTo(Page.WHAT_I_SEE)
    }

    @Test
    fun `hello isn't something to talk about, but there are the tasks`() {
        val p = Phone().ready().withTask("Morning").types("hi")
        assertThat(p.heard.drop(1)).containsExactly("HOME", "= Morning [SHOW_NEW] [ALL_TASKS]").inOrder()
    }

    @Test
    fun `settings can be typed`() {
        val p = Phone().ready().types("dark")
        assertThat(p.heard.last()).isEqualTo("LOOK_SET")
        assertThat(p.settings.theme).isEqualTo(Theme.DARK)
        assertThat(p.quiet().types("язык английский").heard.last()).isEqualTo("LANGUAGE_SET")
        assertThat(p.settings.language).isEqualTo(Language.ENGLISH)
        // Nothing else has changed.
        assertThat(p.settings.agreedAt).isEqualTo(1)
        assertThat(p.quiet().types("settings").heard.last()).isEqualTo("HERE")
        assertThat(p.page).isEqualTo(Page.SETTINGS)
    }

    @Test
    fun `a problem is reported on a page of its own`() {
        val p = Phone().ready().types("something is wrong")
        assertThat(p.heard.last()).isEqualTo("REPORT_INTRO")
        assertThat(p.page).isEqualTo(Page.REPORT)
    }

    @Test
    fun `a task that doesn't exist isn't made up`() {
        val p = Phone().ready().withTask("Morning").types("delete garden")
        assertThat(p.heard.last()).isEqualTo("NO_SUCH_TASK(garden) [ALL_TASKS] [SHOW_NEW]")
        assertThat(p.tasks).hasSize(1)
        // Without any task there is nothing to list either.
        assertThat(Phone().ready().types("run garden").heard.last()).isEqualTo("HOME_EMPTY [SHOW_NEW]")
    }

    @Test
    fun `an emptied chat begins again, and the tasks stay`() {
        val p = Phone().ready().withTask("Morning").tell(Event.OpenedChat(GENERAL)).types("clear the chat")
        assertThat(p.heard.last()).isEqualTo("CLEAR_Q [CLEAR] [CANCEL]")
        p.presses(Text.CLEAR)
        assertThat(p.lines(GENERAL)).containsExactly("CLEARED", "HOME", "= Morning [SHOW_NEW] [ALL_TASKS]").inOrder()
        assertThat(p.tasks).hasSize(1)
    }

    // ---- Tokens and plans -------------------------------------------------------------------------------------------

    @Test
    fun `as long as nothing is sold, a question about the price is a question about tokens`() {
        val p = Phone().ready()
        for (q in listOf("price", "upgrade", "тарифы", "how much is left", "refund")) {
            p.quiet().types(q)
            assertWithMessage(q).that(p.heard.drop(1)).containsExactly("TOKENS_FULL(100)", "strokes 100/100").inOrder()
            assertWithMessage(q).that(p.did).isEmpty()
        }
        // Nor can a page of the app bring somebody to a shop that isn't there.
        p.quiet().tell(Event.Did(Act.Open(Page.PLANS))).tell(Event.Did(Act.Buy(Tier.PLUS))).tell(Event.Did(Act.Restore)).tell(Event.Did(Act.OpenSubscriptions))
        assertThat(p.did).containsExactly(Effect.Open(Page.CHAT))
    }

    @Test
    fun `when it is sold, the price is on its page`() {
        val p = Phone().also { it.offers = sold }.ready().types("price")
        assertThat(p.heard.last()).isEqualTo("HERE")
        assertThat(p.page).isEqualTo(Page.PLANS)
        p.tell(Event.Did(Act.Buy(Tier.PLUS)))
        assertThat(p.did).contains(Effect.Buy(Tier.PLUS))

        p.tokens = Tokens.spend(TokenState(), p.moment, 30)
        assertThat(p.quiet().types("tokens").heard.drop(1)).containsExactly("TOKENS(70, at)", "strokes 70/100 [SEE_PLANS]").inOrder()
        p.tier = Tier.FOREVER
        assertThat(p.quiet().types("tokens").heard.drop(1)).containsExactly("NO_LIMIT", "strokes null/null").inOrder()
    }

    @Test
    fun `what Google Play says`() {
        val p = Phone().also { it.offers = sold }.ready()
        assertThat(p.tell(Event.PaymentPending).heard).containsExactly("PENDING")
        assertThat(p.quiet().tell(Event.StoreOff).heard).containsExactly("STORE_OFF")
        assertThat(p.quiet().tell(Event.NothingBought).heard).containsExactly("NOTHING_BOUGHT")
        assertThat(p.quiet().tell(Event.Bought(Tier.PLUS)).heard).containsExactly("BOUGHT_PLUS(1000)")
        assertThat(p.quiet().tell(Event.PlanEnded).heard).containsExactly("PLAN_ENDED(100)")
    }

    @Test
    fun `whoever has bought both is told to cancel the one that goes on`() {
        val both = "PLUS_GOES_ON [CANCEL_PLUS]"
        // Only Google Play knows it. Whoever had Plus may have cancelled it before he bought Forever.
        assertThat(Phone().also { it.offers = sold }.ready().tell(Event.Bought(Tier.FOREVER, plusRenews = true)).heard).containsExactly("BOUGHT_FOREVER", both)
        fun plus() = Phone().also { it.offers = sold }.ready().also { it.tier = Tier.PLUS }.tell(Event.Bought(Tier.PLUS)).quiet()
        assertThat(plus().tell(Event.Bought(Tier.FOREVER)).heard).containsExactly("BOUGHT_FOREVER")
        val p = plus().tell(Event.Bought(Tier.FOREVER, plusRenews = true))
        assertThat(p.heard).containsExactly("BOUGHT_FOREVER", both).inOrder()
        p.presses(Text.CANCEL_PLUS)
        assertThat(p.did).contains(Effect.OpenSubscriptions)
        // Whoever never had Plus isn't worried with it.
        assertThat(Phone().also { it.offers = sold }.ready().tell(Event.Bought(Tier.FOREVER)).heard).containsExactly("BOUGHT_FOREVER")
        // Plus that ran out can't go on.
        val q = Phone().also { it.offers = sold }.ready().tell(Event.Bought(Tier.PLUS)).tell(Event.PlanEnded).quiet().tell(Event.Bought(Tier.FOREVER))
        assertThat(q.heard).containsExactly("BOUGHT_FOREVER")
    }

    // ---- When the phone doesn't keep it -----------------------------------------------------------------------------

    @Test
    fun `a full phone is said once an hour and not with every try`() {
        val p = Phone().ready().withTask("Morning").tell(Event.NotSaved)
        assertThat(p.heard).containsExactly("NOT_SAVED")
        val before = p.chat
        repeat(59) { p.later(minutes = 1).tell(Event.NotSaved) }
        // Not even the memory changes. Otherwise there would always be something new to save.
        assertThat(p.chat).isEqualTo(before)
        p.quiet().later(minutes = 1).tell(Event.NotSaved)
        assertThat(p.did).contains(Effect.Open(Page.CHAT))
        assertThat(p.chat.memory.notSavedAt).isGreaterThan(before.memory.notSavedAt)
        // It says so again when something was said in between.
        assertThat(p.types("tasks").later(minutes = 61).quiet().tell(Event.NotSaved).heard).containsExactly("NOT_SAVED")
        // A clock that was put back doesn't make it silent for ever.
        assertThat(p.types("tasks").at("2026-12-20T10:00:00").quiet().tell(Event.NotSaved).heard).containsExactly("NOT_SAVED")
    }

    @Test
    fun `everything is gone, and the file may help`() {
        val p = Phone().ready().withTask("Morning")
        // The app starts with nothing in its hands, also without the yes to the disclosure.
        val q = Phone(now = p.now).also { it.on = true }.tell(Event.Lost(all = true)).tell(Event.Opened)
        assertThat(q.heard).containsExactly("LOST_ALL [LOAD_WORD]", "HELLO [TRY_IT] [IN_MY_APPS]", "ACCEPT(TERMS, PRIVACY_POLICY)").inOrder()
        q.presses(Text.LOAD_WORD)
        assertThat(q.page).isEqualTo(Page.LOAD)
        // Nothing is watched or done before that yes, though the switch is still on.
        q.quiet().tell(Event.SwitchedOn)
        assertThat(q.did).containsExactly(Effect.Open(Page.DISCLOSURE), Effect.ComeBack).inOrder()
        q.tell(Event.Loaded(p.tasks))
        assertThat(q.quiet().pressesTask("Morning").heard).containsExactly("NEEDS_SWITCH [TURN_ON]")
    }

    @Test
    fun `a part is gone, and it says which one`() {
        val p = Phone().ready().withTask("Morning").tell(Event.Lost(all = false, tasks = 2, times = true))
        assertThat(p.heard).containsExactly("LOST_TASKS(2)", "LOST_TIMES").inOrder()
        // The user is here, so nothing jumps up in front of him.
        assertThat(p.did).isEmpty()

        // The yes to the disclosure was one of the settings.
        val q = Phone().ready().withTask("Morning").also { it.settings = it.settings.copy(agreedAt = 0) }.tell(Event.Lost(all = false, settings = true))
        assertThat(q.heard).containsExactly("LOST_SETTINGS [TURN_ON]")
        q.presses(Text.TURN_ON)
        assertThat(q.page).isEqualTo(Page.DISCLOSURE)
        // It's on already, so there is nothing to look for.
        q.quiet().tell(Event.Decided(agreed = true))
        assertThat(q.heard.first()).isEqualTo("HOME")
        assertThat(q.did).doesNotContain(Effect.OpenAccessibility)
    }

    @Test
    fun `whoever comes back later still finds it`() {
        val p = Phone().ready().withTask("Morning").opens().later(days = 1).tell(Event.Lost(all = false, tasks = 1)).later(minutes = 5).quiet().opens()
        assertThat(p.chat.messages.map { it.line }).containsAtLeast("LOST_TASKS(1)", "HOME").inOrder()
    }

    @Test
    fun `money back for Forever isn't the end of Plus`() {
        fun forever() = Phone().also { it.offers = sold }.ready().also { it.tier = Tier.FOREVER }.tell(Event.Bought(Tier.FOREVER)).quiet()
        assertThat(forever().also { it.tier = Tier.PLUS }.tell(Event.PlanEnded).heard).containsExactly("FOREVER_ENDED(1000)")
        val p = forever().also { it.tier = Tier.FREE }.tell(Event.PlanEnded)
        assertThat(p.heard).containsExactly("FOREVER_ENDED(100)")
        // The next time it is about Plus again.
        p.also { it.tier = Tier.PLUS }.tell(Event.Bought(Tier.PLUS)).quiet().also { it.tier = Tier.FREE }.tell(Event.PlanEnded)
        assertThat(p.heard).containsExactly("PLAN_ENDED(100)")
    }
}
