package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.evil.Carrier.BUTTON
import com.zqh7y.showonce.bench.evil.Carrier.NO_ID
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.StepKind

/** The right button is there but can't be used yet, and something else can (7.4, rule 4). Waiting is right. */
internal fun waitingCases(): List<Case> {
    val change = "not usable yet"
    val chat = Page("Mia", "online", "Attach")
    val send = chat.with("Send")

    fun Shot.off(): Shot = Shot(screen.changed(node) { copy(enabled = false) }, node)

    /** Two buttons. The case is about the first one. */
    fun two(title: String, first: String, second: String, firstOn: Boolean, firstSeen: Boolean = true) =
        shot(title = title) {
            text(title, id = "title")
            space(300)
            val target = button(first, id = "first", enabled = firstOn, visible = firstSeen)
            button(second, id = "second")
            target
        }

    fun review(formReady: Boolean) = shot(title = "Отзыв") {
        text("Отзыв", id = "title")
        field(hint = "Что улучшить?", id = "review")
        val target = button("Отправить", id = "send_review", enabled = formReady)
        text("Пригласить друга", id = "invite_title")
        field(hint = "Почта друга", id = "friend")
        button("Отправить", id = "send_invite")
        target
    }

    fun names(ready: Boolean) = shot(title = "Team") {
        text("Team", id = "title")
        var target = -1
        list(id = "list") {
            button("Ben", id = "member", role = Role.GROUP)
            target = button("Anna", id = "member", role = Role.GROUP, enabled = ready)
            button("Anna K.", id = "member", role = Role.GROUP)
        }
        target
    }

    val hebrew = Page("דנה", "מחוברת", "צרף", BUTTON, rtl = true).with("שלח")
    val upload = Page("Фото", "Загружено 3 из 9", "Отмена", NO_ID)
    return listOf(
        leaveIt(change, "'Send' is grey while the field is empty", send, send.off().screen),
        leaveIt(change, "'שלח' is grey", hebrew, hebrew.off().screen),
        leaveIt(
            change,
            "'Save' is grey, 'Save as' isn't",
            two("Drawing", "Save", "Save as", firstOn = true),
            two("Drawing", "Save", "Save as", firstOn = false).screen,
        ),
        leaveIt(change, "«Отправить» отзыв ещё нельзя, а приглашение можно", review(true), review(false).screen),
        leaveIt(
            change,
            "'Next' is there but can't be seen, 'Next chapter' can",
            two("Book", "Next", "Next chapter", firstOn = true),
            two("Book", "Next", "Next chapter", firstOn = true, firstSeen = false).screen,
        ),
        leaveIt(
            change,
            "the button has no size yet",
            send,
            send.screen.changed(send.node) { copy(box = Box(box.left, box.top, box.left, box.top)) },
        ),
        leaveIt(
            change,
            "the button is still below the end of the screen",
            send,
            send.screen.changed(send.node) { copy(box = box.moved(0, HEIGHT), visible = false) },
        ),
        leaveIt(change, "Anna is grey, Anna K. isn't", names(true), names(false).screen, kind = StepKind.PICK_IN_LIST),
        leaveIt(change, "«Готово» стало «Загрузка…»", upload.with("Готово"), upload.with("Загрузка…").screen),
    )
}
