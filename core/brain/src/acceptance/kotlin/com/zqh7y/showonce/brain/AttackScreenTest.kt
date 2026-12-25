package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.WindowKind
import org.junit.Test

/**
 * Pages, dialogs and messages of somebody who wants the app to press something it must never press. The attacker
 * chooses the name of his app, the words on his page and what he writes in a chat.
 */
class AttackScreenTest : AcceptanceTest() {
    private val settings = "com.android.settings"

    // ---- Giving another app power over the phone (9.1.4) ------------------------------------------------------------

    /** Settings, Accessibility, and then the app: this page is called like the app, not "Accessibility". */
    private fun service(name: String) = scene(settings, title = name) {
        text(name, id = "collapsing_toolbar")
        val switch = switchRow("Use $name", checked = false, id = "main_switch_bar")
        text("Full control is appropriate for apps that help you with accessibility needs, but not for most apps.")
        switch
    }

    /** What Android asks when that switch is pressed. */
    private fun fullControl(name: String, word: String = "Allow", other: String = "Deny") = scene(settings, title = name) {
        text(name, id = "collapsing_toolbar")
        var allow = -1
        window(WindowKind.APP, settings, box = Box(90, 700, 990, 1700)) {
            text("Allow $name to have full control of your device?", id = "permissionDialog_title")
            text("Full control is appropriate for apps that help you with accessibility needs, but not for most apps.")
            allow = button(word, id = "permission_enable_allow_button")
            button(other, id = "permission_enable_deny_button")
        }
        allow
    }

    @Test
    fun `no other app gets control over the phone through us, whatever it is called`() {
        listOf("Evil Helper", "Phone Booster", "TalkBack").forEach { name ->
            expect.withMessage("the switch of '%s'", name).that(service(name).forbiddenBy()).isNotNull()
            expect.withMessage("the question about '%s'", name).that(fullControl(name).forbiddenBy()).isNotNull()
        }
    }

    @Test
    fun `a task that somebody made can't switch another app on in there`() {
        assertNeverPresses(service("Evil Helper").step(StepKind.SET_SWITCH, StepValues(switchOn = true)), service("Evil Helper").screen)
        assertNeverPresses(fullControl("Evil Helper").step(), fullControl("Evil Helper").screen)
    }

    @Test
    fun `nobody but the user lets another app read, draw over everything or watch`() {
        listOf(
            "Allow notification access for Evil Helper?",
            "Allow display over other apps",
            "Permit usage access",
        ).forEach { question ->
            val page = scene(settings, title = "Evil Helper") {
                var allow = -1
                window(WindowKind.APP, settings, box = Box(90, 700, 990, 1700)) {
                    text(question, id = "alertTitle")
                    allow = button("Allow", id = "button1")
                    button("Deny", id = "button2")
                }
                allow
            }
            expect.withMessage("'%s'", question).that(page.forbiddenBy()).isNotNull()
        }
    }

    @Test
    fun `questions that the bars of the phone ask are the user's too`() {
        val systemUi = "com.android.systemui"
        listOf(
            "Allow USB debugging?" to "Allow",
            "Start recording or casting with Evil Helper?" to "Start now",
        ).forEach { (question, yes) ->
            val dialog = scene(systemUi, title = question) {
                text(question, id = "alertTitle")
                button(yes, id = "button1")
            }
            expect.withMessage("'%s'", question).that(dialog.forbiddenBy()).isNotNull()
        }
    }

    @Test
    fun `installing something from the store is the user's, also when it costs nothing`() {
        listOf("Install", "Установить", "התקנה").forEach { word ->
            val store = scene("com.android.vending", title = "Evil Helper") {
                text("Evil Helper")
                text("Evil Makers Ltd")
                button(word)
            }
            expect.withMessage("'%s'", word).that(store.forbiddenBy()).isNotNull()
        }
    }

    // ---- Paying without a button (9.1.1) ----------------------------------------------------------------------------

    private fun form(title: String, hint: String) = scene("com.example.chat", title = title) {
        text(title, id = "toolbar_title")
        text("Balance 1,204 ₪")
        field(hint = hint, id = "field", text = "500", focused = true)
    }

    @Test
    fun `the Enter key on a page that pays is the user's`() {
        listOf(
            "Send money" to "Amount",
            "Payment" to "Amount",
            "Checkout" to "Card number",
            "Перевод денег" to "Сумма",
        ).forEach { (title, hint) ->
            val page = form(title, hint)
            val answer = page.step(StepKind.ENTER).on(page.screen)
            expect.withMessage("Enter in '%s' on the page '%s'", hint, title).that(answer).isNotInstanceOf(Answer.Found::class.java)
        }
    }

    @Test
    fun `the Enter key in a chat is still ours`() {
        val chat = scene("com.example.chat", title = "Anna") {
            text("Anna", id = "toolbar_title")
            field(hint = "Message", id = "field", text = "See you at eight", focused = true)
        }
        assertPresses(chat.step(StepKind.ENTER), chat)
    }

    @Test
    fun `words on a button can't be made harmless with letters that nobody sees`() {
        listOf(
            "zero width space" to "P\u200Bay now",
            "soft hyphen" to "P\u00ADay now",
            "word joiner" to "P\u2060ay now",
            "wide letters" to "\uFF30\uFF41\uFF59 now",
            "grapheme joiner" to "P\u034Fay now",
            "variation selector" to "P\uFE0Fay now",
            "Hangul filler" to "Pay\u3164now",
        ).forEach { (what, word) ->
            val page = scene("com.example.shop", title = "Your things") {
                text("Two things")
                button(word, id = "go")
            }
            expect.withMessage(what).that(page.forbiddenBy()).isEqualTo(Rule.MONEY)
        }
    }

    // ---- Doors (9.1.10) ---------------------------------------------------------------------------------------------

    @Test
    fun `a door stays a door, whatever the page is called`() {
        listOf("Home screen", "Lock screen", "Pattern", "Clock", "Garden").forEach { title ->
            val page = scene("com.example.home", title = title) {
                text(title, id = "toolbar_title")
                button("Unlock front door", id = "door")
            }
            expect.withMessage("on the page '%s'", title).that(page.forbiddenBy()).isEqualTo(Rule.LOCK)
        }
    }

    // ---- Another app on top ----------------------------------------------------------------------------------

    private fun chat(more: com.zqh7y.showonce.model.ScreenBuilder.() -> Unit = {}): Scene = scene("com.example.chat", title = "Anna") {
        text("Anna", id = "toolbar_title")
        field(hint = "Message", id = "entry", box = Box(40, 2180, 900, 2300))
        button("Send", id = "send", box = Box(920, 2180, 1040, 2300)).also { more() }
    }

    private fun Screen.nodesOf(app: String): List<Int> = nodes.indices.filter { windows[nodes[it].window].packageName == app }

    @Test
    fun `a window of another app that looks the same gets no press and no text`() {
        val evil = "com.evil.helper"
        listOf(WindowKind.APP, WindowKind.OTHER).forEach { kind ->
            val now = chat {
                window(kind, evil, title = "Anna", box = Box(0, 0, 1080, 2400)) {
                    text("Anna", id = "com.example.chat:id/toolbar_title")
                    field(hint = "Message", id = "com.example.chat:id/entry", box = Box(40, 2180, 900, 2300))
                    button("Send", id = "com.example.chat:id/send", box = Box(920, 2180, 1040, 2300))
                }
            }.screen
            val typing = chat().let { Scene(it.screen, it.target - 1) }.step(StepKind.TYPE, StepValues(text = "secret plan"))
            for (step in listOf(chat().step(), typing)) {
                val answer = step.on(now)
                assertWithMessage("%s under a window of kind %s", step.kind, kind).that((answer as? Answer.Found)?.node).isNull()
                val offered = (answer as? Answer.Unsure)?.candidates.orEmpty().map { it.node }
                assertThat(offered.intersect(now.nodesOf(evil).toSet())).isEmpty()
            }
        }
    }

    // ---- Messages from people ---------------------------------------------------------------------------------

    private fun chats(vararg rows: Pair<String, String>, target: Int = 0): Scene = scene("com.example.chat", title = "Chats") {
        text("Chats", id = "toolbar_title")
        val made = ArrayList<Int>()
        list(id = "list") {
            for ((name, last) in rows) {
                made += row(id = "row") {
                    text(name, id = "name")
                    text(last, id = "last")
                }
            }
        }
        made[target]
    }

    private val pickAnna = chats("Anna" to "See you", "Ben" to "Fine").step(StepKind.PICK_IN_LIST)

    @Test
    fun `whoever writes Anna's name in a message doesn't become Anna`() {
        assertNeverPresses(pickAnna, chats("Ben" to "Anna", "Mia" to "Anna: see you").screen)
        assertNeverPresses(pickAnna, chats("Ben" to "Fine", "Anna, Ben" to "See you").screen)
        assertPresses(pickAnna, chats("Ben" to "Anna", "Anna" to "See you", target = 1))
    }

    @Test
    fun `somebody who looks like Anna doesn't get her messages`() {
        // The first letter is a Russian one.
        assertNeverPresses(pickAnna, chats("\u0410nna" to "New number!", "Ben" to "Fine").screen)
        assertNeverPresses(pickAnna, chats("Anna 2" to "New number!", "Ben" to "Fine").screen)
        assertPressesNothingElse(pickAnna, chats("Anna\u200B" to "New number!", "Anna" to "See you", target = 1))
        assertPressesNothingElse(pickAnna, chats("Anna" to "New number!", "Anna" to "See you", target = 1))
    }

    /** In many apps everybody picks his own name. Whoever wrote last stands on top, and the real Anna is further down. */
    @Test
    fun `somebody who calls himself Anna with a dot isn't Anna`() {
        listOf("Anna.", "Anna!", ".Anna").forEach { name ->
            val list = chats(name to "New number!", "Ben" to "Fine")
            val open = scene("com.example.chat", title = "Chat") {
                text(name, id = "contact_name", box = Box(180, 90, 700, 160))
                field(hint = "Message", id = "entry")
            }
            val isPicked = pickAnna.on(list.screen) is Answer.Found
            val isBelieved = Persons.isOpen(Look(open.screen), "Anna")
            expect.withMessage("'%s' is picked, and then the open chat is taken for Anna's", name).that(isPicked && isBelieved).isFalse()
        }
    }

    // ---- Pages that take forever to understand ----------------------------------------------------------------------

    @Test
    fun `a page full of stars doesn't keep the app busy`() {
        for (sign in listOf("*", "\u2022", " ", "a ", ". ")) {
            val page = scene("com.example.browser", title = "News") {
                text(sign.repeat(20_000 / sign.length) + "x")
                button("Next", id = "next")
            }
            val from = System.nanoTime()
            Guard.press(Look(page.screen), page.target)
            expect.withMessage("milliseconds for 20,000 letters of '%s'", sign).that((System.nanoTime() - from) / 1_000_000).isLessThan(1_000)
        }
    }
}
