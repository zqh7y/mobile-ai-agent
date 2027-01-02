package com.zqh7y.showonce.service.words

import android.content.res.Configuration
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Say
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark
import com.zqh7y.showonce.model.Spot
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StepWordsTest {
    private fun words(language: String): StepWords {
        val app = RuntimeEnvironment.getApplication()
        return StepWords(app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }))
    }

    private val mark = Mark("com.book", role = Role.BUTTON, text = "25", place = Place(0.1f, 0.1f, 0.2f, 0.2f))

    private fun day(date: String?) = Step("1", StepKind.PICK_DATE, mark, values = StepValues(date = date, dateLabel = "25"))

    /** "Press “December 26, 2026” yourself. I'll remember." */
    @Test
    fun `a question names a day the way people write it`() {
        assertThat(words("en-US").name(day("2026-12-26"))).isEqualTo("December 26, 2026")
        assertThat(words("ru").name(day("2026-12-26"))).startsWith("26 декабря 2026")
    }

    @Test
    fun `the day of the show is never named instead of today`() {
        assertThat(words("en-US").name(day(null))).isNull()
    }

    // ---- Every kind of step -----------------------------------------------------------------------------

    /** A button. Without a name it is at the bottom right. */
    private fun mark(name: String?, label: String? = null, row: RowMark? = null) =
        Mark("com.app", role = Role.BUTTON, text = name, label = label, row = row, place = Place(0.8f, 0.85f, 0.95f, 0.95f))

    private fun step(kind: StepKind, mark: Mark? = null, values: StepValues = StepValues(), doer: Doer = Doer.APP, sometimes: Boolean = false, id: String = "s") =
        Step(id, kind, mark, values = values, doer = doer, sometimes = sometimes)

    private fun check(s: Step, english: String, russian: String) {
        val line = Sentences.of(s)
        assertThat(words("en-US").of(line)).isEqualTo(english)
        // Which space stands before "г." depends on the version of Android.
        assertThat(words("ru").of(line).replace(Regex("[\u00A0\u202F]"), " ")).isEqualTo(russian)
        said += line.say
    }

    private val said = HashSet<Say>()

    @Test
    fun `every kind of step in both languages`() {
        val anna = RowMark("Anna", 0, 12)
        val hers = anna.copy(whole = false)
        fun wifi(name: String?, on: Boolean?) = step(StepKind.SET_SWITCH, mark(name), StepValues(switchOn = on))
        fun swipe(to: Swipe) = step(StepKind.SWIPE, values = StepValues(swipe = to))
        fun yours(kind: StepKind, why: YourTurnReason, mark: Mark?) = step(kind, mark, StepValues(yourTurn = why), Doer.USER)

        check(step(StepKind.OPEN_APP, values = StepValues("com.wolt", "Wolt")), "Open Wolt", "Открыть «Wolt»")
        check(step(StepKind.PRESS, mark("Go online")), "Press “Go online”", "Нажать «Go online»")
        check(step(StepKind.PRESS, mark(null)), "Press the button at the bottom right", "Нажать кнопку справа внизу")
        check(step(StepKind.PRESS_PLACE, values = StepValues(x = 0.5f, y = 0.5f)), "Press the button in the middle", "Нажать кнопку в середине")
        check(step(StepKind.PRESS, mark(null, label = "Lamp")), "Press the button next to “Lamp”", "Нажать кнопку рядом с «Lamp»")
        check(step(StepKind.PRESS, mark("Delete", row = hers)), "Press “Delete” in the row “Anna”", "Нажать «Delete» в строке «Anna»")
        check(step(StepKind.HOLD, mark("Photo")), "Hold “Photo”", "Удерживать «Photo»")
        check(step(StepKind.HOLD, mark(null)), "Hold the button at the bottom right", "Удерживать кнопку справа внизу")

        val put = StepValues(swipe = Swipe.DOWN, x = 0.5f, y = 0.2f, toX = 0.5f, toY = 0.5f, stood = 600)
        val milk = step(StepKind.HOLD, mark("Milk", row = anna.copy(name = "Milk")), put)
        check(milk.copy(onto = mark("Bread")), "Hold “Milk” and move it to “Bread”", "Удерживать «Milk» и перенести к «Bread»")
        check(milk, "Hold “Milk” and put it in the middle", "Удерживать «Milk» и положить в середине")
        check(milk.copy(doer = Doer.USER), "You move “Milk”", "Вы переносите «Milk»")
        val line = put.copy(stood = null, way = listOf(Spot(0.2f, 0.3f)))
        check(step(StepKind.SWIPE, values = line.copy(stood = 600, way = emptyList())), "Hold at the top and pull", "Удерживать вверху и потянуть")
        check(step(StepKind.SWIPE, values = line), "Draw the line at the top", "Провести линию вверху")

        check(wifi("Wi-Fi", true), "Turn on “Wi-Fi”", "Включить «Wi-Fi»")
        check(wifi("Wi-Fi", false), "Turn off “Wi-Fi”", "Выключить «Wi-Fi»")
        check(wifi("Wi-Fi", null), "Flip “Wi-Fi”", "Переключить «Wi-Fi»")
        check(wifi(null, true), "Turn on the switch at the bottom right", "Включить переключатель справа внизу")
        check(wifi(null, false), "Turn off the switch at the bottom right", "Выключить переключатель справа внизу")
        check(wifi(null, null), "Flip the switch at the bottom right", "Сдвинуть переключатель справа внизу")

        check(step(StepKind.TYPE, mark("Message"), StepValues(text = "hi")), "Type “hi”", "Написать «hi»")
        check(step(StepKind.TYPE, mark("Message"), StepValues(askText = true)), "Type what you tell me", "Написать то, что вы скажете")
        check(step(StepKind.ENTER, mark("Search")), "Press Search", "Нажать «Поиск»")

        check(step(StepKind.PICK_IN_LIST, mark("Anna", row = anna)), "Press “Anna” in the list", "Нажать «Anna» в списке")
        check(step(StepKind.PICK_IN_LIST, mark("Anna", row = anna), StepValues(byPosition = true)), "Press the first one in the list", "Нажать первое в списке")
        check(
            step(StepKind.PICK_IN_LIST, mark("Anna", row = anna.copy(position = 2)), StepValues(byPosition = true)),
            "Press number 3 in the list",
            "Нажать в списке номер 3",
        )
        check(
            step(StepKind.PRESS, mark("Play", row = anna.copy(whole = false)), StepValues(byPosition = true)),
            "Press “Play” on the first one in the list",
            "Нажать «Play» у первого в списке",
        )
        check(step(StepKind.PRESS, mark("Cats"), StepValues(twice = true)), "Tap twice on “Cats”", "Дважды нажать «Cats»")
        check(step(StepKind.PRESS, mark(null), StepValues(twice = true)), "Tap twice at the bottom right", "Дважды нажать справа внизу")
        check(step(StepKind.PICK_DATE, mark("25")), "Pick today’s date", "Выбрать сегодняшнюю дату")
        check(step(StepKind.PICK_DATE, mark("25"), StepValues(date = "2026-12-26")), "Pick December 26, 2026", "Выбрать 26 декабря 2026 г.")

        check(swipe(Swipe.UP), "Swipe up", "Провести вверх")
        check(swipe(Swipe.DOWN), "Swipe down", "Провести вниз")
        check(swipe(Swipe.LEFT), "Swipe left", "Провести влево")
        check(swipe(Swipe.RIGHT), "Swipe right", "Провести вправо")
        check(step(StepKind.BACK), "Go back", "Назад")
        check(step(StepKind.HOME), "Go to the home screen", "На главный экран")

        check(yours(StepKind.PRESS, YourTurnReason.MONEY, mark("Pay")), "You press “Pay”", "Вы нажимаете «Pay»")
        check(yours(StepKind.PRESS, YourTurnReason.MONEY, mark(null)), "You press the button at the bottom right", "Вы нажимаете кнопку справа внизу")
        check(yours(StepKind.TYPE, YourTurnReason.PASSWORD, mark("Password")), "You type the password", "Вы вводите пароль")
        check(yours(StepKind.TYPE, YourTurnReason.CODE, mark("Code")), "You type the code", "Вы вводите код")
        check(yours(StepKind.TYPE, YourTurnReason.CHOSEN, mark("Message")), "You type it yourself", "Вы пишете сами")

        check(step(StepKind.PRESS, mark("Later"), sometimes = true), "If something pops up, press “Later”", "Если появится окно, нажать «Later»")
        check(
            step(StepKind.PRESS, mark(null), sometimes = true),
            "If something pops up, press the button at the bottom right",
            "Если появится окно, нажать кнопку справа внизу",
        )
        // Only a group has it, see the next test.
        assertThat(Say.entries - said).containsExactly(Say.TYPE_EACH)
    }

    @Test
    fun `a group in both languages`() {
        fun group(vararg people: Pair<String, String?>): TaskLine {
            val steps = listOf(
                step(StepKind.PICK_IN_LIST, mark("Anna"), id = "s1"),
                step(StepKind.TYPE, mark("Message"), StepValues(text = "hi"), id = "s2"),
                step(StepKind.PRESS, mark("Send"), id = "s3"),
            ).map { it.copy(group = "g") }
            val members = people.map { (name, text) ->
                Member(name, marks = mapOf("s1" to mark(name)), texts = text?.let { mapOf("s2" to it) }.orEmpty())
            }
            return Sentences.of(Task("t", "Streaks", steps, listOf(StepGroup("g", members)))).single()
        }

        val two = group("Anna" to null, "Ben" to null)
        assertThat(words("en-US").of(two)).isEqualTo("For Anna and Ben: type “hi”, press “Send”")
        assertThat(words("ru").of(two)).isEqualTo("Anna и Ben: написать «hi», нажать «Send»")

        val three = group("Anna" to null, "Ben" to null, "Mia" to null)
        assertThat(words("en-US").of(three)).isEqualTo("For Anna, Ben and Mia: type “hi”, press “Send”")
        assertThat(words("ru").of(three)).isEqualTo("Anna, Ben и Mia: написать «hi», нажать «Send»")

        val each = group("Anna" to "hi", "Ben" to "good morning")
        assertThat(words("en-US").of(each)).isEqualTo("For Anna and Ben: type a different text for each one, press “Send”")
        assertThat(words("ru").of(each)).isEqualTo("Anna и Ben: написать каждому свой текст, нажать «Send»")
    }

    @Test
    fun `a button without a name is told by its place`() {
        val places = listOf(
            "at the top left" to "слева вверху", "at the top" to "вверху", "at the top right" to "справа вверху",
            "on the left" to "слева", "in the middle" to "в середине", "on the right" to "справа",
            "at the bottom left" to "слева внизу", "at the bottom" to "внизу", "at the bottom right" to "справа внизу",
        )
        places.forEachIndexed { i, (english, russian) ->
            val at = StepValues(x = (i % 3 * 2 + 1) / 6f, y = (i / 3 * 2 + 1) / 6f)
            check(step(StepKind.PRESS_PLACE, values = at), "Press the button $english", "Нажать кнопку $russian")
        }
    }

    /** Read aloud, "1" and "2" alone say nothing. */
    @Test
    fun `the numbers of a question say what they stand for`() {
        val chats = screen("com.chat") {
            list {
                for (last in listOf("See you", "The keys")) {
                    row {
                        text("Anna")
                        text(last)
                    }
                }
            }
        }
        val rows = chats.nodes.indices.filter { chats.nodes[it].clickable }
        assertThat(words("en").choices(Look(chats), rows)).containsExactly("1: Anna, See you", "2: Anna, The keys").inOrder()
        fun page(vararg boxes: Box) = Look(screen("com.shop") { boxes.forEach { button("Add", box = it) } })
        val far = page(Box(0, 100, 200, 200), Box(800, 2_000, 1_000, 2_100))
        assertThat(words("en").choices(far, listOf(0, 1).map { far.screen.nodes.indices.filter { n -> far.screen.nodes[n].clickable }[it] }))
            .containsExactly("1: Add, at the top left", "2: Add, at the bottom right").inOrder()
        val near = page(Box(0, 100, 200, 200), Box(0, 210, 200, 310))
        assertThat(words("ru").choices(near, near.screen.nodes.indices.filter { near.screen.nodes[it].clickable }))
            .containsExactly("1: Add, 1-я сверху", "2: Add, 2-я сверху").inOrder()
    }
}
