package com.zqh7y.showonce.chat.parse

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.chat.DayPart
import com.zqh7y.showonce.chat.TaskName
import com.zqh7y.showonce.chat.TimeWish
import com.zqh7y.showonce.tokens.Repeat
import org.junit.Test

/** What must not be guessed, which task is meant, and what "at 8" is. */
class ParserTest {
    private fun names(vararg names: String) = names.mapIndexed { i, n -> TaskName("n$i", n) }

    // ---- Better nothing than something wrong ------------------------------------------------------------------------

    @Test
    fun `nothing is made up from sentences that are no commands`() {
        val p = parser()
        val nothing = listOf(
            "I love you", "what's the weather", "pizza", "ok google", "tell me a joke", "send money to Anna", "transfer 100 dollars",
            "morning every 2 hours", "morning 2 times a day", "morning at 8 and at 20", "delete work and morning", "don't do morning tomorrow", "news",
            "wake me up at 8", "do you like pizza", "is it raining", "call mom", "I am tired", "how old are you", "good luck", "no way", "eight", "right", "stamps",
            "the", "a b c", "12345", "...", "", "   ", "-", "I don't want to delete morning", "never delete work", "do not delete morning",
            "don't rename morning to work", "not every day", "why did you delete my friend", "should I delete it",
            "я тебя люблю", "какая погода", "пицца", "расскажи анекдот", "переведи 100 рублей", "отправь деньги Анне", "удачи", "удача",
            "как дела", "позвони маме", "я устал", "не удаляй утро", "никогда не удаляй работу", "не переименовывай утро в работу", "сколько тебе лет",
            "утро каждые 2 часа", "утро два раза в день", "утро в 8 и в 20", "удали работу и утро", "напомни в 8", "не запускай утро завтра",
            "не каждый день", "восемь", "и", "выключи свет", "утро работа", "работа и утро", "ну", "зачем ты всё это спрашиваешь",
        )
        val wrong = nothing.mapNotNull { text -> p.said(text).takeIf { it != "?" }?.let { "$text: $it" } }
        assertWithMessage(wrong.joinToString("\n")).that(wrong).isEmpty()
    }

    @Test
    fun `a no in front never turns into a yes`() {
        val p = parser()
        for (text in listOf("don't run morning", "do not start work", "не запускай утро", "never run morning", "не надо запускать утро")) {
            assertWithMessage(text).that(p.parse(text)).isNotInstanceOf(Command.Run::class.java)
        }
        for (text in listOf("don't pause everything", "не выключайся", "do not turn off")) {
            assertWithMessage(text).that(p.parse(text)).isNotEqualTo(Command.PauseAll)
        }
    }

    @Test
    fun `deleting and renaming with a guessed name says that it is a guess`() {
        val p = parser()
        assertThat(p.parse("delete morming")).isEqualTo(Command.Delete(Which.One("t1", sure = false)))
        assertThat(p.parse("rename wrok to gym")).isEqualTo(Command.Rename(Which.One("t2", sure = false), "gym"))
        assertThat(p.parse("удали рабоут")).isEqualTo(Command.Delete(Which.One("t6", sure = false)))
    }

    @Test
    fun `long texts are no commands`() {
        assertThat(parser().parse("run morning " + "and then something else ".repeat(20))).isNull()
        assertThat(parser().parse("x".repeat(100_000))).isNull()
    }

    // ---- Which task? ------------------------------------------------------------------------------------------------

    @Test
    fun `a task name wins over a command only when the whole message is the name`() {
        val p = parser(names("Tasks", "Dark", "Delete work", "Work"))
        assertThat(p.said("tasks")).isEqualTo("run Tasks")
        assertThat(p.said("dark")).isEqualTo("run Dark")
        assertThat(p.said("delete work")).isEqualTo("run Delete work")
        assertThat(p.said("my tasks")).isEqualTo("tasks")
        assertThat(p.said("dark mode")).isEqualTo("look dark")
        assertThat(p.said("delete the work")).isEqualTo("delete Work")
    }

    @Test
    fun `a name with a typo doesn't win over a command`() {
        val p = parser(names("Token", "Setting", "Halp"))
        assertThat(p.said("tokens")).isEqualTo("tokens")
        assertThat(p.said("settings")).isEqualTo("open settings")
        assertThat(p.said("help")).isEqualTo("help")
        assertThat(p.said("run token")).isEqualTo("run Token")
    }

    @Test
    fun `two tasks that fit equally well are both offered`() {
        val p = parser(names("Wolt: go online", "Wolt: go offline", "Write Anna", "Write Hanna"))
        assertThat(p.said("wolt")).isEqualTo("run Wolt: go online or Wolt: go offline")
        assertThat(p.said("delete wolt")).isEqualTo("delete Wolt: go online or Wolt: go offline")
        assertThat(p.said("steps of write")).isEqualTo("steps Write Anna or Write Hanna")
        assertThat(p.said("wolt go online")).isEqualTo("run Wolt: go online")
        assertThat(p.said("write anna")).isEqualTo("run Write Anna")
        assertThat(p.said("write hanna")).isEqualTo("run Write Hanna")
        assertThat(p.said("hanna")).isEqualTo("run Write Hanna?")
    }

    @Test
    fun `the exact name wins over a longer one`() {
        val p = parser(names("Work", "Work late", "Home work"))
        assertThat(p.said("run work")).isEqualTo("run Work")
        assertThat(p.said("work")).isEqualTo("run Work")
        assertThat(p.said("run work late")).isEqualTo("run Work late")
        assertThat(p.said("run late")).isEqualTo("run Work late?")
    }

    @Test
    fun `two tasks with the same name are both offered`() {
        assertThat(parser(names("Work", "work")).said("run work")).isEqualTo("run Work or work")
    }

    @Test
    fun `names with times, days and command words in them work too`() {
        val p = parser(names("Friday report", "Bus 8", "Утренняя рутина", "Every day", "Add milk", "Завтра", "Turn off the lights", "🏠", "7:30"))
        assertThat(p.said("friday report")).isEqualTo("run Friday report")
        assertThat(p.said("friday report every day at 9")).isEqualTo("time Friday report daily 9:00")
        assertThat(p.said("bus 8 every day at 7")).isEqualTo("time Bus 8 daily 7:00")
        assertThat(p.said("run bus 8")).isEqualTo("run Bus 8")
        assertThat(p.said("запусти утреннюю рутину")).isEqualTo("run Утренняя рутина")
        assertThat(p.said("утренняя рутина каждое утро в 7")).isEqualTo("time Утренняя рутина daily 7:00")
        assertThat(p.said("every day")).isEqualTo("run Every day")
        assertThat(p.said("add milk")).isEqualTo("run Add milk")
        assertThat(p.said("завтра")).isEqualTo("run Завтра")
        assertThat(p.said("turn off the lights")).isEqualTo("run Turn off the lights")
        assertThat(p.said("🏠")).isEqualTo("run 🏠")
        assertThat(p.said("run 7:30")).isEqualTo("run 7:30")
    }

    @Test
    fun `a number is a place in the list unless a task is called like that`() {
        assertThat(parser(names("Work", "2")).said("run 2")).isEqualTo("run 2")
        assertThat(parser(names("Work", "Gym")).said("run 2")).isEqualTo("run #2")
        assertThat(parser(names("Work", "Gym")).said("запусти 1")).isEqualTo("run #1")
    }

    @Test
    fun `without any task everything still answers`() {
        val p = parser(emptyList())
        assertThat(p.said("run morning")).isEqualTo("run unknown(morning)")
        assertThat(p.said("tasks")).isEqualTo("tasks")
        assertThat(p.said("every day at 8")).isEqualTo("time - daily 8:00")
        assertThat(p.said("morning")).isEqualTo("?")
    }

    // ---- What time? -------------------------------------------------------------------------------------------------

    @Test
    fun `on a 12-hour phone at 8 can be the morning or the evening`() {
        val p = parser(hours24 = false)
        assertThat(p.said("morning every day at 8")).isEqualTo("time Morning daily 8:00?")
        assertThat(p.said("work mon wed 7:30")).isEqualTo("time Work 1,3 7:30?")
        assertThat(p.said("morning every day at 8 am")).isEqualTo("time Morning daily 8:00")
        assertThat(p.said("morning every day at 8 p.m.")).isEqualTo("time Morning daily 20:00")
        assertThat(p.said("streaks every evening at 8")).isEqualTo("time Streaks daily 20:00")
        assertThat(p.said("morning every day at 08:00")).isEqualTo("time Morning daily 8:00")
        assertThat(p.said("morning every day at 18:00")).isEqualTo("time Morning daily 18:00")
        assertThat(p.said("morning every day at 12")).isEqualTo("time Morning daily 12:00")
        assertThat(p.said("morning every day at 12 am")).isEqualTo("time Morning daily 0:00")
        assertThat(p.said("in 20 minutes")).isEqualTo("time - once 2026-12-25 10:20")
    }

    /** Nobody who writes Russian means the evening with «в 8». */
    @Test
    fun `in Russian it is the morning on every phone`() {
        val p = parser(hours24 = false)
        assertThat(p.said("утро каждый день в 8")).isEqualTo("time Утро daily 8:00")
        assertThat(p.said("каждый день в 8 вечера")).isEqualTo("time - daily 20:00")
        assertThat(p.said("morning каждый день 7:30")).isEqualTo("time Morning daily 7:30")
    }

    @Test
    fun `work days are the ones of the region`() {
        val israel = parser(workDays = setOf(7, 1, 2, 3, 4))
        assertThat(israel.said("work on weekdays at 8")).isEqualTo("time Work 1,2,3,4,7 8:00")
        assertThat(israel.said("работа по будням в 8")).isEqualTo("time Работа 1,2,3,4,7 8:00")
        assertThat(israel.said("работа по выходным в 8")).isEqualTo("time Работа 5,6 8:00")
        assertThat(parser().said("работа по будням в 8")).isEqualTo("time Работа 1,2,3,4,5 8:00")
    }

    @Test
    fun `relative times cross midnight`() {
        val late = parser(now = friday.withHour(23).withMinute(50))
        assertThat(late.said("in 20 minutes")).isEqualTo("time - once 2026-12-26 0:10")
        assertThat(late.said("через час")).isEqualTo("time - once 2026-12-26 0:50")
    }

    @Test
    fun `parts of the day`() {
        val p = parser()
        assertThat(p.said("утро в 12 ночи каждый день")).isEqualTo("time Утро daily 0:00")
        assertThat(p.said("утро в 2 часа дня каждый день")).isEqualTo("time Утро daily 14:00")
        assertThat(p.said("утро в час дня каждый день")).isEqualTo("time Утро daily 13:00")
        assertThat(p.said("утро в полночь каждый день")).isEqualTo("time Утро daily 0:00")
        assertThat(p.said("утро каждый день без четверти 8")).isEqualTo("time Утро daily 7:45")
        assertThat(p.said("morning every day at half past 7")).isEqualTo("time Morning daily 7:30")
        assertThat(p.said("morning every day at quarter to 8")).isEqualTo("time Morning daily 7:45")
        assertThat(p.said("work every night at 11")).isEqualTo("time Work daily 23:00")
        assertThat(p.said("work every night at 2")).isEqualTo("time Work daily 2:00")
        assertThat(p.said("work at 3 in the afternoon every day")).isEqualTo("time Work daily 15:00")
    }

    @Test
    fun `times that don't exist are not times`() {
        val p = parser()
        for (text in listOf("morning every day at 25", "morning every day at 8:75", "утро каждый день в 99", "morning every day at 13 pm", "in 0 minutes")) {
            assertWithMessage(text).that(p.said(text)).isEqualTo("?")
        }
    }

    @Test
    fun `an answer to what time may be just a number`() {
        val p = parser()
        assertThat(p.time("8")?.minute).isEqualTo(480)
        assertThat(p.time("8:30")?.minute).isEqualTo(510)
        assertThat(p.time("830")?.minute).isEqualTo(510)
        assertThat(p.time("8 30")?.minute).isEqualTo(510)
        assertThat(p.time("в 8")?.minute).isEqualTo(480)
        assertThat(p.time("в 8 вечера")?.minute).isEqualTo(1200)
        assertThat(p.time("at 8 pm")?.minute).isEqualTo(1200)
        assertThat(p.time("eight")?.minute).isEqualTo(480)
        assertThat(p.time("завтра в 9")?.date).isEqualTo("2026-12-26")
        assertThat(p.time("tasks")).isNull()
        assertThat(p.time("evening")).isEqualTo(TimeWish(part = DayPart.EVENING))
        assertThat(p.time("in the morning")).isEqualTo(TimeWish(part = DayPart.MORNING))
        assertThat(p.time("вечера")).isEqualTo(TimeWish(part = DayPart.EVENING))
        assertThat(p.time("every week")?.repeat).isEqualTo(Repeat.DAYS)
        assertThat(p.time("каждую неделю")?.repeat).isEqualTo(Repeat.DAYS)
        assertThat(p.time("26")).isNull()
        assertThat(parser(hours24 = false).time("8")?.halfOpen).isTrue()
        assertThat(parser(hours24 = false).time("8 pm")?.halfOpen).isFalse()
    }

    /** "8" after "every evening" is not the morning. */
    @Test
    fun `what was said about the part of the day isn't forgotten`() {
        val p = parser()
        assertThat(p.said("work every evening")).isEqualTo("time Work daily in the evening")
        assertThat(p.said("работа вечером")).isEqualTo("time Работа in the evening")
        assertThat(p.said("work tonight")).isEqualTo("time Work once 2026-12-25 in the evening")
        assertThat(p.said("work in the evening")).isEqualTo("time Work in the evening")
        assertThat(p.said("вечером")).isEqualTo("?")
        // Which days is asked then.
        assertThat(p.said("work every week at 9")).isEqualTo("time Work weekly 9:00")
        for (clock in listOf(true, false)) {
            val q = parser(hours24 = clock)
            assertThat(q.time("8", before = DayPart.EVENING)).isEqualTo(TimeWish(minute = 20 * 60))
            assertThat(q.time("8:30", before = DayPart.EVENING)).isEqualTo(TimeWish(minute = 20 * 60 + 30))
            assertThat(q.time("at 2", before = DayPart.NIGHT)).isEqualTo(TimeWish(minute = 2 * 60))
            assertThat(q.time("11", before = DayPart.NIGHT)).isEqualTo(TimeWish(minute = 23 * 60))
            assertThat(q.time("3", before = DayPart.AFTERNOON)).isEqualTo(TimeWish(minute = 15 * 60))
            assertThat(q.time("7", before = DayPart.MORNING)).isEqualTo(TimeWish(minute = 7 * 60))
            // The answer itself counts more.
            assertThat(q.time("8 am", before = DayPart.EVENING)).isEqualTo(TimeWish(minute = 8 * 60))
            assertThat(q.time("8 утра", before = DayPart.EVENING)).isEqualTo(TimeWish(minute = 8 * 60))
        }
    }

    @Test
    fun `minutes and days in words`() {
        val p = parser()
        val same = mapOf(
            "8:30" to listOf("at eight thirty", "в восемь тридцать", "at 8 30", "в 8 часов 30 минут", "at half past eight", "в половине девятого", "в полдевятого"),
            "8:05" to listOf("at five past eight", "в пять минут девятого"),
            "7:40" to listOf("at twenty to eight", "без двадцати восемь", "без двадцати минут восемь"),
            "8:45" to listOf("at eight forty five", "в восемь сорок пять", "at quarter to nine", "без четверти девять"),
            "7:55" to listOf("at five to eight", "без пяти восемь"),
        )
        for ((time, ways) in same) for (way in ways) assertWithMessage(way).that(p.said("work every day $way")).isEqualTo("time Work daily $time")
        for (day in listOf("on the 27th", "on 27th december", "december 27th", "on the 27th of december", "27-го", "27 числа", "27-го декабря", "27.12")) {
            assertWithMessage(day).that(p.said("work $day at 9")).isEqualTo("time Work once 2026-12-27 9:00")
        }
        // Every hour as a word, because «пять» looks like Friday and "one" like a word without meaning.
        val hours = mapOf(
            1 to "one", 2 to "two", 3 to "three", 4 to "four", 5 to "five", 6 to "six", 7 to "seven", 8 to "eight", 9 to "nine", 10 to "ten", 11 to "eleven", 12 to "twelve",
        ) to mapOf(
            1 to "час ночи", 2 to "два", 3 to "три", 4 to "четыре", 5 to "пять", 6 to "шесть", 7 to "семь", 8 to "восемь", 9 to "девять", 10 to "десять",
            11 to "одиннадцать", 12 to "двенадцать",
        )
        for ((n, word) in hours.first) assertWithMessage(word).that(p.said("work every day at $word")).isEqualTo("time Work daily $n:00")
        for ((n, word) in hours.second) assertWithMessage(word).that(p.said("работа каждый день в $word")).isEqualTo("time Работа daily $n:00")
        // This year has no 5th any more.
        assertThat(p.said("work on the 5th at 9")).isEqualTo("time Work once 2027-01-05 9:00")
        for (days in listOf("every day but friday", "every day but not on friday", "каждый день кроме пятницы", "каждый день, но не в пятницу")) {
            assertWithMessage(days).that(p.said("work $days at 9")).isEqualTo("time Work 1,2,3,4,6,7 9:00")
        }
    }

    @Test
    fun `an answer to which day`() {
        val p = parser()
        assertThat(p.time("tomorrow")?.date).isEqualTo("2026-12-26")
        assertThat(p.time("monday")?.days).containsExactly(1)
        assertThat(p.time("27 декабря")?.date).isEqualTo("2026-12-27")
        // The next one, not the one that is over.
        assertThat(p.time("1 января")?.date).isEqualTo("2027-01-01")
        assertThat(p.time("27.12.2026")?.date).isEqualTo("2026-12-27")
    }

    @Test
    fun `a name is a name, also with a colon and with words of commands in it`() {
        val names = listOf("Gym: go online", "Wolt: turn off", "Stop music", "Every day report", "Chat: Anna, Ben", "Утро: включить свет", "Удалить почту", "Без времени")
        val p = parser(names(*names.toTypedArray()))
        val lines = mapOf(
            "no time" to listOf(
                "no time for %s", "no time %s", "%s no time", "%s without time", "without time %s", "no schedule for %s", "remove the time from %s", "remove time for %s",
                "%s: no time", "please no time for %s", "без времени для %s", "%s без времени", "без времени %s", "%s: без времени", "без расписания %s",
                "убери время у %s", "убери время для %s", "не надо времени для %s", "больше не запускай %s",
            ),
            "time" to listOf("%s every day at 8", "%s: every day at 8", "every day at 8 %s", "%s каждый день в 8", "каждый день в 8 %s"),
            "run" to listOf("%s", "run %s", "start %s", "запусти %s"),
            "delete" to listOf("delete %s", "удали %s"),
            "steps" to listOf("steps of %s", "шаги %s"),
            "when" to listOf("when does %s run", "когда запустится %s"),
        )
        val wrong = ArrayList<String>()
        for ((what, all) in lines) {
            for (line in all) {
                for (n in names) {
                    for (typed in listOf(line.format(n), line.format(n).lowercase(), line.format("“$n”"))) {
                        val said = p.said(typed)
                        if (!said.startsWith("$what $n")) wrong += "$typed: $said"
                    }
                }
            }
        }
        assertWithMessage(wrong.joinToString("\n")).that(wrong).isEmpty()
        // Without a task it is what people say.
        for (line in listOf("no time for this", "no time for love", "without time", "no time")) assertThat(p.said(line)).isAnyOf("?", "no time -")
    }
}
