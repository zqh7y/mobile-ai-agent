package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.watch.ShowEnd
import kotlinx.serialization.json.Json
import org.junit.Test

/** Every task has a chat of its own, and one chat is for everything else. */
class ChatsTest {
    /** Two tasks, and the general chat is open. */
    private fun two(): Phone = Phone().ready().withTask("Morning").withTask("Evening").open(GENERAL).quiet()

    private fun Phone.open(chat: String) = tell(Event.OpenedChat(chat))
    private fun Phone.id(name: String) = task(name).id
    private val Phone.openName: String? get() = chats.first { it.id == chat.memory.open }.name

    @Test
    fun `what is learned gets a chat of its own, and the app goes there`() {
        val p = Phone().ready()
        p.types("new").shows {
            open("Taxi")
            tap("Go o")
        }
        val t = p.tasks.single()
        assertThat(p.chat.memory.open).isEqualTo(t.id)
        assertThat(p.lines(t.id).first()).isEqualTo("GOT_IT(2)")
        assertThat(p.lines(GENERAL).last()).isEqualTo("> new")
        assertThat(p.chats.map { it.taskId to it.name }).containsExactly(null to null, t.id to t.name).inOrder()
        assertThat(p.chats.last().app).isNotEmpty()
        assertThat(p.chats.last().at).isEqualTo(p.moment.clock)
    }

    @Test
    fun `a new chat becomes the chat of what is shown in it, with the name it was given`() {
        val p = Phone().ready().tell(Event.NewChat)
        val id = p.chat.memory.open
        assertThat(id).isNotEqualTo(GENERAL)
        p.types("hello")
        assertThat(p.lines(id).first()).isEqualTo("> hello")
        p.tell(Event.RenamedChat(id, " Way to  work "))
        assertThat(p.openName).isEqualTo("Way to work")
        p.tell(Event.Did(Act.Show)).shows {
            open("Taxi")
            tap("Go o")
        }
        assertThat(p.tasks.single().id).isEqualTo(id)
        assertThat(p.tasks.single().name).isEqualTo("Way to work")
        assertThat(p.lines(id).last()).startsWith("TRY_FREE")
        assertThat(p.chat.memory.names).isEmpty()
        assertThat(p.chats).hasSize(2)
    }

    @Test
    fun `an empty chat isn't kept twice, and one in which nothing was learned stays without a task`() {
        val p = Phone().ready().tell(Event.NewChat)
        val id = p.chat.memory.open
        assertThat(p.tell(Event.NewChat).chat.memory.open).isEqualTo(id)
        assertThat(p.chats).hasSize(2)
        p.tell(Event.Did(Act.Show)).shows(ShowEnd.CANCELLED) { open("Taxi") }
        assertThat(p.lines(id)).containsExactly("NOTHING_KEPT [SHOW_NEW]")
        assertThat(p.tasks).isEmpty()
        assertThat(p.tell(Event.NewChat).chat.memory.open).isNotEqualTo(id)
        p.open(GENERAL)
        assertThat(p.chats.map { it.id }).containsExactly(GENERAL, id).inOrder()
    }

    @Test
    fun `without a name the task of the open chat is meant`() {
        for (words in listOf("run it", "run", "запусти")) {
            val p = two().open(two().id("Morning")).types(words)
            assertWithMessage(words).that(p.todo.filterIsInstance<Effect.Run>().single().request.task.name).isEqualTo("Morning")
        }
        for (words in listOf("more", "change", "change it", "ещё")) {
            val p = two()
            p.open(p.id("Morning")).quiet().types(words)
            assertWithMessage(words).that(p.did).contains(Effect.Open(Page.TASK, p.id("Morning")))
        }
        val p = two()
        p.open(p.id("Morning")).quiet().types("every day at 8")
        assertThat(p.plans.single().taskId).isEqualTo(p.id("Morning"))
        p.quiet().types("delete it")
        assertThat(p.heard).containsExactly("> delete it", "DELETE_Q(Morning) [DELETE] [CANCEL]").inOrder()
        assertThat(p.types("yes").tasks.map { it.name }).containsExactly("Evening")
        assertThat(p.chat.memory.open).isEqualTo(GENERAL)
    }

    @Test
    fun `a name wins, and the app goes over to that chat`() {
        val p = two()
        p.open(p.id("Morning"))
        val before = p.lines(p.id("Morning"))
        p.types("run evening")
        assertThat(p.todo.filterIsInstance<Effect.Run>().single().request.task.name).isEqualTo("Evening")
        assertThat(p.openName).isEqualTo("Evening")
        // The words stand above their answer.
        assertThat(p.lines(p.id("Morning"))).isEqualTo(before)
        p.runs()
        assertThat(p.lines(p.id("Evening")).takeLast(4)).containsExactly("> run evening", "FINISHED(1)", "ALREADY(Go offline)", "OK_Q [YES] [NO]").inOrder()
    }

    @Test
    fun `whatever is about no task goes to the general chat`() {
        for (words in listOf("hello", "tokens", "tasks", "what's planned", "help", "privacy", "dark", "settings", "are you an ai", "report")) {
            val p = two()
            p.open(p.id("Morning")).quiet().types(words)
            assertWithMessage(words).that(p.chat.memory.open).isEqualTo(GENERAL)
            assertWithMessage(words).that(p.lines(GENERAL)).containsAtLeastElementsIn(p.heard)
        }
        // But what nobody understands, and a thank you, stay where they are.
        for (words in listOf("asdf qwer", "ok")) {
            val p = two()
            p.open(p.id("Morning")).types("cancel").quiet().types(words)
            assertWithMessage(words).that(p.openName).isEqualTo("Morning")
        }
    }

    @Test
    fun `a yes is meant for the question in the open chat, never for one in another`() {
        val p = two()
        p.types("delete morning")
        p.open(p.id("Evening")).types("cancel").types("yes")
        assertThat(p.tasks).hasSize(2)
        assertThat(Chats.asks(p.chat, onTop = false)).isEqualTo(Asks(p.id("Morning"), Asks.Why.QUESTION, p.chat.messages.last { it.chat == p.id("Morning") }.id))
        p.open(p.id("Morning")).types("yes")
        assertThat(p.tasks.map { it.name }).containsExactly("Evening")
    }

    @Test
    fun `words that are asked for are only taken in the chat that asks`() {
        val p = two()
        p.types("rename morning")
        p.open(p.id("Evening")).types("Dinner")
        assertThat(p.tasks.map { it.name }).containsExactly("Morning", "Evening")
        p.open(p.id("Morning")).types("Breakfast")
        assertThat(p.tasks.map { it.name }).containsExactly("Breakfast", "Evening")
    }

    @Test
    fun `whatever needs an answer now can be found from everywhere`() {
        val p = two()
        assertThat(Chats.asks(p.open(p.id("Evening")).types("cancel").open(p.id("Morning")).types("cancel").open(GENERAL).chat, onTop = false)).isNull()
        p.types("run evening")
        assertThat(Chats.asks(p.chat, onTop = true)).isEqualTo(Asks(p.id("Evening"), Asks.Why.RUN))
        p.runs().presses(Text.YES)
        p.types("new")
        assertThat(Chats.asks(p.chat, onTop = true)).isEqualTo(Asks(p.id("Evening"), Asks.Why.SHOW))
        p.shows(ShowEnd.CANCELLED) { open("Taxi") }
        p.types("morning every day at 12").open(GENERAL)
        p.at("2026-12-26T12:40:00").page = null
        p.looksAtTheClock()
        assertThat(Chats.asks(p.chat, onTop = false)).isEqualTo(Asks(p.id("Morning"), Asks.Why.TIME))
        p.answers(run = true)
        assertThat(Chats.asks(p.chat, onTop = false)?.why).isNotEqualTo(Asks.Why.TIME)
    }

    @Test
    fun `what was missed stands in the chat of its task, and the list says that it is new`() {
        val p = two()
        p.types("morning every day at 12").open(GENERAL)
        p.at("2026-12-27T18:00:00").looksAtTheClock()
        assertThat(p.lines(p.id("Morning")).last()).startsWith("MISSED")
        assertThat(p.chat.memory.open).isEqualTo(GENERAL)
        assertThat(p.chats.filter { it.isNew }.map { it.name }).containsExactly("Morning")
        p.opens()
        assertThat(p.chat.memory.open).isEqualTo(p.id("Morning"))
        assertThat(p.chats.none { it.isNew }).isTrue()
    }

    @Test
    fun `renaming in the list renames the task without a word, and a name that is taken is asked about`() {
        val p = two()
        p.tell(Event.RenamedChat(p.id("Morning"), "Breakfast"))
        assertThat(p.heard).isEmpty()
        assertThat(p.tasks.map { it.name }).containsExactly("Breakfast", "Evening")
        p.tell(Event.RenamedChat(p.id("Breakfast"), "evening"))
        assertThat(p.heard).containsExactly("NAME_TAKEN(evening) [CANCEL]")
        assertThat(p.openName).isEqualTo("Breakfast")
    }

    // ---- Deleting and undo ------------------------------------------------------------------------------------------

    /** With a time, a run that didn't come to its end, and an open question. */
    private fun much(): Phone {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Friends", "Anna", "Ben").withTask("Evening")
        p.later(days = 1).types("friends every day at 20").types("run friends").runs(stopBefore = { it.once && it.person == "Ben" })
        p.types("tasks").types("rename friends")
        return p
    }

    @Test
    fun `undo brings everything back as it was`() {
        for (open in listOf("Friends", "Evening")) {
            val p = much()
            p.open(p.id(open))
            val chat = p.chat
            val all = listOf(p.tasks, p.plans, p.runs)
            p.quiet().tell(Event.DeletedChat(p.id("Friends")))
            assertThat(p.heard).isEmpty()
            assertThat(p.tasks.map { it.name }).containsExactly("Evening")
            assertThat(p.plans).isEmpty()
            assertThat(p.runs.filter { it.taskId == "t1" }).isEmpty()
            assertThat(p.chats.map { it.name }).containsExactly(null, "Evening")
            p.pressesNothing("run friends")
            p.tell(Event.TookBack(checkNotNull(p.back)))
            assertThat(listOf(p.tasks, p.plans, p.runs)).isEqualTo(all)
            assertThat(p.chat.messages.filter { it.id <= chat.memory.lastMessage }).isEqualTo(chat.messages)
            val now = p.chat.memory
            val old = chat.memory
            assertThat(now.copy(lastMessage = 0, lastUsed = 0, read = emptyMap(), open = "", topic = "", owesIn = ""))
                .isEqualTo(old.copy(lastMessage = 0, lastUsed = 0, read = emptyMap(), open = "", topic = "", owesIn = ""))
            // Ben still gets his, and Anna doesn't get it twice.
            p.lab.got.clear()
            p.open(p.id("Friends")).types("cancel").types("run it").presses(Text.GO_ON).runs()
            assertThat(p.lab.got.map { it.first }).containsExactly("Ben")
        }
    }

    private fun Phone.pressesNothing(words: String) {
        types(words)
        assertThat(todo).isEmpty()
        if (chat.memory.waiting == null) types("cancel")
    }

    @Test
    fun `after the time for undo nobody can read what it was called`() {
        val p = much().open(GENERAL)
        p.types("friends").tell(Event.DeletedChat(p.id("Friends")))
        val back = checkNotNull(p.back)
        p.tell(Event.DeletedForGood)
        val left = Json.encodeToString(p.chat)
        for (word in listOf("Friends", "Anna", "\"t1\"")) assertWithMessage(word).that(left).doesNotContain(word)
        assertThat(left).contains("Evening")
        p.tell(Event.TookBack(back))
        assertThat(p.tasks.map { it.name }).containsExactly("Evening")
    }

    @Test
    fun `whoever types it is asked, and then it is said without the name`() {
        val p = two().types("delete morning").types("yes")
        assertThat(p.lines(GENERAL).last()).isEqualTo("DELETED(Morning) [ALL_TASKS]")
        p.tell(Event.DeletedForGood)
        assertThat(p.lines(GENERAL).last()).isEqualTo("DELETED_NAMELESS [ALL_TASKS]")
        assertThat(Json.encodeToString(p.chat)).doesNotContain("orning")
    }

    @Test
    fun `only the last one can come back`() {
        val p = two()
        val (one, two) = p.id("Morning") to p.id("Evening")
        p.tell(Event.DeletedChat(one))
        val first = checkNotNull(p.back)
        p.tell(Event.DeletedChat(two))
        assertThat(Json.encodeToString(p.chat)).doesNotContain("Morning")
        val second = checkNotNull(p.back)
        p.tell(Event.TookBack(first))
        assertThat(p.tasks).isEmpty()
        p.tell(Event.TookBack(second))
        assertThat(p.tasks.map { it.name }).containsExactly("Evening")
    }

    @Test
    fun `a task that is running isn't deleted`() {
        val p = two()
        p.types("run morning").tell(Event.DeletedChat(p.id("Morning")))
        assertThat(p.tasks).hasSize(2)
        assertThat(p.heard.last()).isEqualTo("BUSY")
        p.runs().tell(Event.DeletedChat(p.id("Morning")))
        assertThat(p.tasks).hasSize(1)
    }

    @Test
    fun `the general chat stays, and a chat without a task can go and come back`() {
        val p = Phone().ready().tell(Event.DeletedChat(GENERAL))
        assertThat(p.chats.single().id).isEqualTo(GENERAL)
        p.tell(Event.NewChat).types("hello")
        val id = p.chat.memory.open
        val lines = p.lines(id)
        p.tell(Event.DeletedChat(id))
        assertThat(p.chats).hasSize(1)
        p.tell(Event.TookBack(checkNotNull(p.back)))
        assertThat(p.lines(id)).isEqualTo(lines)
        assertThat(p.chat.memory.open).isEqualTo(id)
    }

    @Test
    fun `clearing empties only the chat that is open`() {
        val p = two()
        val other = p.lines(p.id("Evening"))
        p.open(p.id("Morning")).types("clear chat").types("yes")
        assertThat(p.lines(p.id("Morning"))).containsExactly("CLEARED")
        assertThat(p.lines(p.id("Evening"))).isEqualTo(other)
        assertThat(p.tasks).hasSize(2)
    }

    // ---- The time before there were several chats -------------------------------------------------------------------

    @Test
    fun `old messages go to the chat of their task where that is known`() {
        val p = two()
        p.later(minutes = 1).types("tokens").later(minutes = 1).types("run evening").runs().later(minutes = 1).types("tasks")
        val sorted = p.chat.messages
        val old = sorted.map { it.copy(chat = GENERAL) }
        val again = Chats.sorted(old, p.tasks)
        assertThat(again.map { it.copy(chat = GENERAL) }).isEqualTo(old)
        fun lines(chat: String) = again.filter { it.chat == chat }.map { it.line }
        assertThat(lines(p.id("Evening"))).containsAtLeast("FINISHED(1)", "OK_Q [YES] [NO]").inOrder()
        assertThat(lines(p.id("Morning"))).contains("GOT_IT(2)")
        assertThat(lines(GENERAL)).containsAtLeast("> tokens", "> tasks")
        assertThat(lines(GENERAL).filter { it.startsWith("GOT_IT") }).isEmpty()
        // Of a task that is gone nobody knows any more what it was.
        assertThat(Chats.sorted(old, emptyList()).map { it.chat }.toSet()).containsExactly(GENERAL)
    }

    @Test
    fun `whoever opens the app sees first what didn't run, one after the other, and then his tasks`() {
        val p = Phone().ready().withTask("Morning").withTask("Work").types("morning every day at 8").types("work every day at 9")
        p.tell(Event.OpenedChat(GENERAL)).later(minutes = 28 * 60).looksAtTheClock()
        assertThat(p.chat.memory.open).isEqualTo(GENERAL)
        val seen = List(2) {
            if (it == 0) p.opens() else p.tell(Event.OpenedChat(GENERAL))
            val open = p.chat.memory.open
            assertThat(p.lines(open).last()).contains("[*RUN]")
            open
        }
        assertThat(seen).containsExactly(p.task("Morning").id, p.task("Work").id)
        assertThat(p.tell(Event.OpenedChat(GENERAL)).chat.memory.open).isEqualTo(GENERAL)
        assertThat(p.later(minutes = 40).opens().chat.memory.open).isEqualTo(GENERAL)
    }
}
