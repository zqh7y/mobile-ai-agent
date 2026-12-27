package com.zqh7y.showonce.chat.parse

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.chat.TaskName
import org.junit.Test

/** What people say instead of the words we wait for. A name in other words is that task, and whatever is unsure stays a question. */
class OtherWordsTest {
    private fun check(names: List<String>, vararg table: Pair<String, String>) {
        val p = parser(names.mapIndexed { i, n -> TaskName("n$i", n) })
        val wrong = table.mapNotNull { (text, meant) -> p.said(text).takeIf { it != meant }?.let { "$text: $it instead of $meant" } }
        assertWithMessage(wrong.joinToString("\n")).that(wrong).isEmpty()
    }

    @Test
    fun `whoever asks for what a task is called means the task`() {
        val lines = mapOf(
            "Выключить чайник" to listOf("выключи чайник", "выключите чайник", "выключи мой чайник", "пожалуйста, выключи чайник", "окей гугл выключи чайник"),
            "Остановить таймер" to listOf("останови таймер"),
            "Отменить такси" to listOf("отмени такси"),
            "Отключить будильник" to listOf("отключи будильник"),
            "Поставить будильник" to listOf("поставь будильник"),
            "Удалить спам" to listOf("удали спам"),
            "Убрать рекламу" to listOf("убери рекламу"),
            "Добавить в корзину" to listOf("добавь в корзину"),
            "Открыть дверь" to listOf("открой дверь", "откройте дверь"),
            "Показать погоду" to listOf("покажи погоду"),
            "Написать маме" to listOf("напиши маме"),
            "Подключиться к вайфаю" to listOf("подключись к вайфаю"),
            "Включи свет" to listOf("включить свет"),
            "Turn off heater" to listOf("turn off the heater", "hey turn off my heater", "please turn off the heater", "turn the heater off"),
            "Delete spam" to listOf("delete the spam"),
            "Stop music" to listOf("stop the music"),
            "Add to cart" to listOf("add to the cart"),
        )
        for ((name, typed) in lines) check(listOf("Work", name), *typed.map { it to "run $name" }.toTypedArray())
    }

    @Test
    fun `every verb has its own way to ask`() {
        val verbs = "сделать:сделай начать:начни послать:пошли заказать:закажи вызвать:вызови выбрать:выбери снять:сними поднять:подними принять:прими " +
            "найти:найди принести:принеси перевести:переведи закрыть:закрой посмотреть:посмотри проверить:проверь купить:купи вернуть:верни " +
            "забронировать:забронируй нажать:нажми скачать:скачай записать:запиши взять:возьми отправить:отправьте"
        for ((infinitive, asks) in verbs.split(' ').map { it.split(':') }) {
            assertWithMessage("$asks, $infinitive").that(Verbs.isSame(asks, infinitive)).isTrue()
        }
        for ((a, b) in listOf("включи" to "выключить", "открой" to "закрыть", "поставь" to "оставить", "утро" to "утром")) {
            assertWithMessage("$a, $b").that(Verbs.isSame(a, b)).isFalse()
        }
    }

    @Test
    fun `the opposite of a name is that task, but never for sure`() {
        check(listOf("Turn on heater", "Work"), "turn off the heater" to "run Turn on heater?", "turn heater off" to "run Turn on heater?", "turn on the heater" to "run Turn on heater")
        check(listOf("Включить чайник"), "выключи чайник" to "run Включить чайник?")
        check(listOf("Lights off"), "lights" to "run Lights off?", "dark" to "look dark")
        // With both of them nothing is unclear.
        check(listOf("Turn on heater", "Turn off heater"), "turn off the heater" to "run Turn off heater")
        check(listOf("Work", "Stop work"), "start work" to "run Work")
        check(listOf("Wolt: turn off"), "turn off" to "pause all")
    }

    @Test
    fun `a time can stand behind such a name`() {
        check(
            listOf("Выключить свет", "Начать смену", "Clock: Stopwatch", "Telegram: Anna"),
            "выключи свет через 10 минут" to "time Выключить свет once 2026-12-25 10:10",
            "выключи свет в 11 вечера" to "time Выключить свет 23:00",
            "начни смену завтра в 8" to "time Начать смену once 2026-12-26 8:00",
            "stopwatch in 5 minutes" to "time Clock: Stopwatch? once 2026-12-25 10:05",
            "stopwatch 5 minutes from now" to "time Clock: Stopwatch? once 2026-12-25 10:05",
            "stopwatch an hour from now" to "time Clock: Stopwatch? once 2026-12-25 11:00",
            "message anna in 5 minutes" to "time Telegram: Anna? once 2026-12-25 10:05",
            "напиши anna через 5 минут" to "time Telegram: Anna? once 2026-12-25 10:05",
        )
        check(
            listOf("Утро"),
            "утро завтра в обед" to "time Утро once 2026-12-26 12:00",
            "утро первого января в 9" to "time Утро once 2027-01-01 9:00",
            "утро двадцать пятого января в 9" to "time Утро once 2027-01-25 9:00",
            "каждый будний день в 7 30 утро" to "time Утро 1,2,3,4,5 7:30",
            "каждый будний день в 7 30 выходить на линию" to "time unknown(выходить на линию) 1,2,3,4,5 7:30",
        )
    }

    @Test
    fun `writing to somebody is the task with that name, and it asks`() {
        val p = parser(listOf(TaskName("n1", "Telegram: Anna"), TaskName("n2", "Анна")))
        for (text in listOf("message anna", "text anna", "write to anna", "send a message to anna")) {
            assertWithMessage(text).that(p.parse(text)).isEqualTo(Command.Run(Which.One("n1", sure = false, asks = true)))
        }
        for (text in listOf("напиши анне", "отправь сообщение анне")) {
            assertWithMessage(text).that((p.parse(text) as Command.Run).task).isEqualTo(Which.One("n2", asks = true))
        }
        check(listOf("Work"), "message anna" to "?", "напиши анне" to "?", "don't message work" to "?")
    }

    @Test
    fun `what nobody can do here is said as it is`() {
        val names = listOf("Morning", "Утро", "Message mom")
        check(
            names,
            "morning every other day at 8" to "can't Morning every_other_day 8:00",
            "morning every 3 days" to "can't Morning every_other_day",
            "утро через день в 8" to "can't Утро every_other_day 8:00",
            "утро раз в два дня" to "can't Утро every_other_day",
            "каждый второй день в 9 утро" to "can't Утро every_other_day 9:00",
            "cancel morning today" to "can't Morning one_day",
            "skip morning today" to "can't Morning one_day",
            "skip morning tomorrow" to "can't Morning one_day",
            "отмени утро на сегодня" to "can't Утро one_day",
            "утро не сегодня" to "can't Утро one_day",
            "пропусти утро завтра" to "can't Утро one_day",
            "run morning 3 times" to "can't Morning several_times",
            "message mom twice" to "can't Message mom several_times",
            "запусти утро три раза" to "can't Утро several_times",
            "run it 3 times" to "can't - several_times",
            "сделай три раза" to "can't - several_times",
            // These still are times.
            "morning in 3 days at 8" to "time Morning once 2026-12-28 8:00",
            "утро через неделю в 8" to "time Утро once 2027-01-01 8:00",
        )
    }

    @Test
    fun `other words for what is known`() {
        check(
            listOf("Утро", "Morning", "Wolt: go online"),
            "зделай утро" to "run Утро",
            "окей гугл запусти утро" to "run Утро",
            "ok google morning" to "run Morning",
            "hey can you go online please" to "run Wolt: go online?",
            "delete step 2 from morning" to "steps Morning",
            "удали шаг 2 из утра" to "steps Утро",
            "удали последний шаг" to "steps -",
            "delete the last step" to "steps -",
            "отправил не тому" to "broken -",
            "не туда нажал" to "broken -",
            "ты сделал не то" to "broken -",
            "что пошло не так" to "broken -",
            "what went wrong" to "broken -",
            "it did the wrong thing" to "broken -",
            "that was the wrong person" to "broken -",
            "как начать" to "help",
            "с чего начать" to "help",
            "что делать дальше" to "help",
            "what can this do" to "help",
            "how to start" to "help",
            "why did it stop" to "why -",
            "почему остановился" to "why -",
            "что случилось" to "why -",
            "why did morning stop" to "why Morning",
            "undo" to "undo",
            "bring it back" to "undo",
            "верни" to "undo",
            "вернуть" to "undo",
            "верни утро" to "undo",
            "отмени удаление" to "undo",
            "верни деньги" to "plans",
        )
    }

    @Test
    fun `a yes has to be spelled right`() {
        val p = parser()
        for (text in listOf("верни", "верн", "хорош", "хоршо", "коненчо", "корректно", "yess", "corect", "surre")) {
            assertWithMessage(text).that(p.parse(text)).isNotEqualTo(Command.Yes)
        }
        for (text in listOf("верно", "хорошо", "yes", "sure", "of course", "да, удали")) assertWithMessage(text).that(p.parse(text)).isEqualTo(Command.Yes)
    }
}
