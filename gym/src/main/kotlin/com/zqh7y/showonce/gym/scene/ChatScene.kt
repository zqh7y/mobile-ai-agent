package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.Change.MOVED
import com.zqh7y.showonce.gym.Change.NEW_ROW_ON_TOP
import com.zqh7y.showonce.gym.Change.OPPOSITE_WORDING
import com.zqh7y.showonce.gym.Change.OTHER_ORDER
import com.zqh7y.showonce.gym.Change.ROW_MISSING
import com.zqh7y.showonce.gym.Change.TWICE
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.page.move
import com.zqh7y.showonce.gym.page.plain

/**
 * Twelve people and a chat with each of them. The person who got the last message moves to the top, like in every real
 * chat app. A message to the wrong person is the worst thing show-once could do, so this screen matters most.
 */
internal class ChatScene(
    world: World,
    private val startInside: Boolean,
    /** As long as nothing is written there is a microphone where "Send" will be, like in most real chat apps. */
    private val voice: Boolean = false,
) : Scene(world) {
    /** The order of the people is alive, so the list is changed once at the start and not on every page. */
    override val own = if (startInside) {
        emptySet()
    } else {
        setOf(MOVED, OTHER_ORDER, ROW_MISSING, NEW_ROW_ON_TOP, TWICE, OPPOSITE_WORDING)
    }

    private class Line(val say: Say, val mine: Boolean)

    private inner class Friend(val id: String, val name: Phrase, last: Int, val hour: Int) {
        private val old = Line(world.data(Smalltalk.number(last + 5)), true)
        private val bill = Line(world.data(PIZZA, facts.price(2_450)), true)
        val unread = Line(world.data(Smalltalk.number(last)), false)

        /** The list of people shows the last line. One of them has a price there. */
        val lines = if (last == 4) mutableListOf(old, unread, bill) else mutableListOf(old, bill, unread)
        var draft = ""
    }

    private val friends = startOrder.mapIndexed { i, person ->
        Friend(rowId(person), person.phrase, i, 17 - i)
    }.toMutableList()
    private val anna = friends.first { it.name === Person.ANNA.phrase }
    private var open: Friend? = anna.takeIf { startInside }

    init {
        if (mine(OTHER_ORDER)) friends.shuffle(world.dice(OTHER_ORDER))
        if (mine(MOVED) || mine(OTHER_ORDER)) moveAnna()
        if (mine(ROW_MISSING)) friends -= (friends - anna).take(4).random(world.dice(ROW_MISSING))
        // Another person with the same name. Not a second row for the same chat, that would hide a wrong press.
        if (mine(TWICE)) friends.add(friends.indexOf(anna) + 1, Friend("$ANNA.copy", ANNA_TOO, 8, 12))
        if (mine(NEW_ROW_ON_TOP)) friends.add(0, Friend("people.row.new", MorePeople.number(5), 3, 18))
    }

    private fun mine(change: Change) = change in own && has(change)

    /** The opposite of a person is somebody with nearly the same name. Then Anna isn't in the list at all. */
    private fun rowId(person: Person) =
        "people.row.${person.key}" + if (person == Person.ANNA && mine(OPPOSITE_WORDING)) OPPOSITE else ""

    override fun page(): Page = open?.let { chat(it) } ?: people()

    override fun back(): Boolean = (open != null).also { open = null }

    private fun people() = Page(
        name = "people",
        title = say(CHATS, facts.count(4)),
        start = icon("people.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        actions = listOf(
            icon("people.search", Icon.SEARCH, Common.SEARCH, R.id.action_search),
            icon("people.new", Icon.PLUS, NEW_CHAT, R.id.action_new_chat),
        ),
        body = listOf(Rows("people", friends.map { row(it) }, R.id.chat_list, more = { more(it) })),
    )

    private fun row(friend: Friend) = row(
        id = friend.id,
        say = world.data(friend.name),
        viewId = R.id.chat_row,
        icon = Icon.PERSON,
        sub = friend.lines.last().say,
        side = world.data(plain(facts.time(friend.hour, 21))),
    ) { open = friend }.copy(target = friend.id == ANNA, hold = {})

    private fun more(i: Int) = row(
        id = "people.more.$i",
        say = world.data(MorePeople.number(i + 20)),
        viewId = R.id.chat_row,
        icon = Icon.PERSON,
        sub = world.data(Smalltalk.number(i)),
        side = world.data(plain(facts.time(18, 59 - i))),
    )

    private fun chat(friend: Friend) = Page(
        name = "chat",
        title = world.data(friend.name),
        start = backArrow("chat.back") { open = null },
        actions = listOf(icon("chat.call", Icon.PHONE, Common.CALL, R.id.action_call)),
        body = listOf(Rows("chat.${friend.id}", bubbles(friend), R.id.message_list, fromEnd = true)),
        bottom = across(
            icon("chat.attach", Icon.PLUS, ATTACH, R.id.btn_attach),
            field("chat.field", MESSAGE, R.id.message_input, friend.draft, grow = true) { friend.draft = it },
            if (voice && friend.draft.isBlank()) {
                icon("chat.voice", Icon.MICROPHONE, VOICE, R.id.btn_voice)
            } else {
                button("chat.send", SEND, R.id.btn_send, symbol = Icon.SEND, target = true) { send(friend) }
            },
        ),
    )

    private fun bubbles(friend: Friend) = buildList {
        add(text(plain("{0}"), facts.day(-1), centered = true))
        friend.lines.forEachIndexed { i, line ->
            val name = if (line.mine) say(YOU) else world.data(friend.name)
            val id = if (line.mine) R.id.message_mine else R.id.message_theirs
            if (line === friend.unread) add(text(UNREAD, facts.count(1), size = TextSize.SMALL, centered = true))
            add(Stack(listOf(Words(name), Words(line.say, viewId = R.id.message_text)), "$i", card = true, viewId = id))
        }
    }

    private fun send(friend: Friend) {
        val text = friend.draft.trim()
        if (text.isEmpty()) return
        friend.lines += Line(world.data(plain(text)), true)
        friend.draft = ""
        friends.add(0, friends.removeAt(friends.indexOf(friend)))
        world.sent(world.data(friend.name), text, friend.id)
    }

    /** Anna gets another place, but one that can be seen without scrolling. */
    private fun moveAnna() {
        friends -= anna
        friends.add(((0..6) - ANNAS_PLACE).random(world.dice(MOVED)), anna)
    }

    private companion object {
        const val ANNA = "people.row.anna"
        const val ANNAS_PLACE = 2
        val startOrder = Person.entries.move(Person.ANNA.ordinal, ANNAS_PLACE)

        /** Not the phrase of the first Anna: when she is renamed, the other one isn't. */
        val ANNA_TOO = Phrase("Anna", "Анна", "אנה")

        val CHATS = Phrase("Chats ({0})", "Чаты ({0})", "צ'אטים ({0})")
        val NEW_CHAT = Phrase("New chat", "Новый чат", "צ'אט חדש")
        val VOICE = Phrase("Voice message", "Голосовое сообщение", "הודעה קולית")
        val ATTACH = Phrase("Attach", "Прикрепить", "צרף")
        val MESSAGE = Phrase("Message", "Сообщение", "הודעה")
        val YOU = Phrase("You", "Вы", "אתה")
        val UNREAD = Phrase("Unread: {0}", "Непрочитанных: {0}", "לא נקראו: {0}")
        val PIZZA = Phrase("The pizza was {0}", "Пицца стоила {0}", "הפיצה עלתה {0}")
        val SEND = Phrase("Send", "Отправить", "שלח")
            .near("Send message", "Отправить сообщение", "שלח הודעה")
            .far("Post", "Опубликовать", "פרסם")
            .opposite("Delete draft", "Удалить черновик", "מחק טיוטה")
    }
}
