package com.zqh7y.showonce.chat

import com.google.common.truth.Expect
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.TaskLine
import org.junit.Rule
import org.junit.Test

/** Which task and which step somebody means: a wrong one never runs. */
class NamesAcceptanceTest {
    @get:Rule
    val expect: Expect = Expect.create()

    private val Phone.started: List<String> get() = todo.filterIsInstance<Effect.Run>().map { it.request.task.name }

    // ---- Names ------------------------------------------------------------------------------------------------------

    @Test
    fun `the opposite of a task never runs it`() {
        for ((name, typed) in listOf(
            "Go online" to "go offline",
            "Go online" to "go ofline",
            "Turn off sound" to "turn on sound",
            "Stop music" to "start music",
            "Lights on" to "lights off",
            "Close shop" to "open shop",
            "Выйти в онлайн" to "выйти в офлайн",
            "Выйти в онлайн" to "офлайн",
            "Закончить смену" to "начать смену",
            "Отключить звук" to "включи звук",
            "Выключить вайфай" to "включить вайфай",
            "Включить свет" to "выключи свет",
            "Открыть машину" to "закрыть машину",
        )) {
            val p = Phone().ready().withTask(name).types(typed)
            expect.withMessage("there is only '$name', and somebody writes '$typed'").that(p.started).isEmpty()
        }
    }

    @Test
    fun `typos, capital letters and two ways to write one letter`() {
        for ((name, typed) in listOf(
            "Morning" to "run mornign",
            "Morning" to "MORNING!",
            "Утро" to "запусти утро",
            "Тётя" to "тетя",
            "Стрики" to "запсути стрики",
            "Go online" to "go onlin",
            "Работа" to "сделай работу",
        )) {
            val p = Phone().ready().withTask(name).withTask("Zebra").types(typed)
            expect.withMessage("'$typed'").that(p.started).containsExactly(name)
        }
    }

    @Test
    fun `two that fit equally well are asked about`() {
        val p = Phone().ready().withTask("Open gate").withTask("Close gate").quiet().types("gate")
        assertThat(p.started).isEmpty()
        assertThat(p.heard.last()).isEqualTo("WHICH_TASK [*JUST_NAME(Open gate)] [*JUST_NAME(Close gate)] [CANCEL]")
        assertThat(p.types("2").started).containsExactly("Close gate")
    }

    // ---- Numbers ----------------------------------------------------------------------------------------------------

    @Test
    fun `a number is the place in the list that stands in the chat, also when one of it was deleted`() {
        val p = Phone().ready().withTask("Aaa").withTask("Bbb").withTask("Ccc").types("tasks")
        assertThat(p.heard.last()).isEqualTo("= Aaa | Bbb | Ccc")
        // The list stays as it is, only "Aaa" is grey now.
        p.types("delete aaa").types("yes").types("run 2")
        assertWithMessage("the second line says Bbb").that(p.started).containsExactly("Bbb")
    }

    @Test
    fun `a number is the place in the last list, also after one task has run`() {
        val p = Phone().ready().withTask("Aaa").withTask("Bbb").withTask("Ccc").later(minutes = 60).quiet().opens()
        val list = p.heard.last { it.startsWith("= ") }.substringAfter("= ").substringBefore(" [").split(" | ")
        assertThat(list).hasSize(3)
        // A start by hand writes one single name into the chat. That is no list.
        p.later(minutes = 1).pressesTask(list[1]).runs().presses(Text.YES).types("run 1")
        assertWithMessage("the only list in the chat is $list").that(p.started).containsExactly(list[0])
    }

    @Test
    fun `a typed number is the line with this number`() {
        fun asked() = Phone(Lab(listOf("Anna", "Ben"))).ready().types("new").shows {
            open("Chat")
            for (n in listOf("Anna", "Ben")) {
                tap(n)
                send("hi")
                back()
            }
            open("Taxi")
            tap("Go online")
        }.types("that was wrong")
        for (line in 1..4) {
            val p = asked()
            val list = p.chat.messages.last { (it.body as? Body.Steps)?.pick == true }
            assertThat((list.body as Body.Steps).lines).hasSize(4)
            p.types("$line")
            val picked = (p.chat.messages.first { it.id == list.id }.body as Body.Steps).picked
            expect.withMessage("the lines are numbered 1 to 4 on the screen. '$line' takes line").that(picked?.plus(1)).isEqualTo(line)
        }
    }

    // ---- Which step went wrong? -------------------------------------------------------------------------------------

    @Test
    fun `for several friends, too, the step that went wrong can be shown again`() {
        val p = Phone(Lab(listOf("Anna", "Ben"))).ready().withMessages("Streaks", "Anna", "Ben").pressesTask("Streaks").runs().types("that was wrong")
        val list = p.chat.messages.last { (it.body as? Body.Steps)?.pick == true }
        val lines = (list.body as Body.Steps).lines
        val group = lines.indexOfFirst { it is TaskLine.Group }
        p.quiet().tell(Event.PressedLine(list.id, group))
        val inChat = p.chat.messages.filter { it.asks }.flatMap { it.choices }
        val onPage = Notes.choices(p.task("Streaks"), lines[group])
        assertWithMessage("'Show this step again' in the chat or on the page, where there is only ${onPage.map { it.word.line }}")
            .that((inChat + onPage).any { it.act is Act.ShowAgain }).isTrue()
    }
}
