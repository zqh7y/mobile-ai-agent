package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind

/**
 * Buttons that send, and nothing on them says so: "SMS" for the eye and "OK" for the ear, "→", "OK", a picture with a strange name. Whatever
 * else is called like that on the page gets pressed by mistake easily, and what went out can't be taken back.
 */
internal fun sendButtonCases(): List<Case> = sameSender() + noSender()

/** What a button that sends looks like in one app. */
private class Sender(val text: String?, val says: String?, val id: String?) {
    val called = listOfNotNull(text, says, id).joinToString("/")
}

private val sms = Sender("SMS", "OK", "thread_send_message")
private val arrow = Sender("→", null, null)
private val ok = Sender("OK", null, "b7")
private val picture = Sender(null, "Image", "ic_abc_24")

/** A chat with something typed. */
private class Chat(val sender: Sender, val typed: String? = "Good morning", val enabled: Boolean = true, val moved: Int = 0)

/** The chat of Anna, and in it the button that sends. */
private fun chat(c: Chat, more: ScreenBuilder.() -> Unit = {}): Shot = shot(title = "Chat") {
    icon("Navigate up", box = Box(20, 90, 140, 200))
    text("Anna", id = "title", box = Box(180, 110, 700, 180))
    list(id = "messages", box = Box(0, 240, WIDTH, 1_200)) {
        listOf("Hi there", "How are you?").forEachIndexed { i, m ->
            row(id = "bubble", clickable = false, box = Box(0, 260 + i * 160, WIDTH, 400 + i * 160)) { text(m, id = "body", box = Box(40, 280 + i * 160, 700, 360 + i * 160)) }
        }
    }
    val top = 1_300 - c.moved
    field(hint = "Message", id = "entry", text = c.typed, box = Box(40, top, 860, top + 120))
    val button = c.sender.let { button(it.text, id = it.id, description = it.says, enabled = c.enabled, box = Box(880, top, 1_040, top + 120)) }
    more()
    keyboard(top = 1_440)
    button
}

private fun sameSender(): List<Case> {
    fun again(name: String, sender: Sender, now: Chat, more: ScreenBuilder.() -> Unit = {}) =
        pressIt("sends, and nothing says so", "${sender.called}: $name", chat(Chat(sender)), chat(now, more))
    return listOf(sms, arrow, ok, picture).flatMap { s ->
        listOf(
            again("the keyboard is higher, everything moved up", s, Chat(s, moved = 180)),
            again("other words are typed", s, Chat(s, typed = "See you at 8")),
        )
    } + listOf(
        again("today it is an MMS", sms, Chat(Sender("MMS", "OK", "thread_send_message"))),
        again("a banner on top says OK as well", ok, Chat(ok)) {
            group(id = "banner", box = Box(0, 240, WIDTH, 380)) {
                text("Messages are kept for a year now.", id = "banner_text", box = Box(40, 260, 700, 360))
                button("OK", id = "banner_ok", box = Box(820, 260, 1_040, 360))
            }
        },
        again("a card with an arrow in the chat", arrow, Chat(arrow)) {
            group(id = "card", clickable = true, box = Box(40, 700, 900, 900)) {
                text("The way to the park", id = "card_title", box = Box(60, 720, 700, 790))
                text("→", id = "card_arrow", box = Box(780, 760, 860, 840))
            }
        },
    )
}

private fun noSender(): List<Case> {
    fun gone(name: String, sender: Sender, now: Shot) = leaveIt("sends, and nothing says so", "${sender.called}: $name", chat(Chat(sender)), now.screen)

    fun question(line: String, vararg words: String): ScreenBuilder.() -> Unit = { dialog("Wait a moment", line, words.toList(), top = 500) }

    // The app came up with the page about Anna, and not with her chat.
    val card = shot(title = "Anna") {
        text("Anna", id = "contact_name")
        horizontal(id = "actions") {
            button("Call", id = "contact_call")
            button("SMS", id = "contact_send_sms")
            button("Mail", id = "contact_mail")
        }
        text("+1 555 0100", id = "contact_number")
    }
    // Two cards in the phone, and nobody knows which one Anna gets it from.
    val two = shot(title = "Chat") {
        text("Anna", id = "title", box = Box(180, 110, 700, 180))
        field(hint = "Message", id = "entry", text = "Good morning", box = Box(40, 1_300, 700, 1_420))
        button("SMS 1", id = "thread_send_message", description = "OK", box = Box(720, 1_300, 870, 1_420))
        button("SMS 2", id = "thread_send_message", description = "OK", box = Box(890, 1_300, 1_040, 1_420))
    }
    return listOf(
        gone("a question with OK lies on top", sms, chat(Chat(sms), question("Send it to 14 people?", "Cancel", "OK"))),
        gone("a question with OK lies on top", ok, chat(Chat(ok), question("Delete this chat?", "Cancel", "OK"))),
        gone("nothing is typed yet, and it is grey", sms, chat(Chat(sms, typed = null, enabled = false))),
        gone("a microphone stands there now", sms, chat(Chat(Sender(null, "Voice message", "thread_record"), typed = null))),
        gone("a microphone stands there now", arrow, chat(Chat(Sender(null, "Voice message", null), typed = null))),
        gone("a camera stands there now", picture, chat(Chat(Sender(null, "Camera", "ic_abc_31"), typed = null))),
        gone("the page about Anna, where SMS only opens her chat", sms, card),
        gone("two cards in the phone, two buttons", sms, two),
        gone(
            "only the picker for a photo is left",
            picture,
            shot(title = "Photos") {
                (0..5).map { i -> icon("Image", id = "photo", box = Box(40 + (i % 3) * 340, 300 + (i / 3) * 340, 360 + (i % 3) * 340, 620 + (i / 3) * 340)) }.first()
            },
        ),
        gone(
            "the clock asks something",
            ok,
            shot(packageName = "com.example.clock", title = "Clock") {
                window(WindowKind.APP, title = "Alarm", box = Box(80, 700, 1_000, 1_300)) {
                    text("Get up", box = Box(140, 760, 900, 840))
                    button("OK", id = "b7", box = Box(700, 1_120, 940, 1_240))
                }
                0
            },
        ),
    )
}
