package com.zqh7y.showonce.e2e

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.run.RunNote
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.model.Task
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File

/**
 * The most important example of all: five friends get a short message every day. It is shown once and then done
 * on ten days, and on every day something is different. Nobody else may get it, and nobody twice. Then a sixth friend is
 * added by showing only that one.
 *
 * Once in the practice chat, which can change in every way (`-e kit compose` draws it differently), and once in a real app for
 * messages with ten made-up contacts. `-e days 1,2,5` plays only these days.
 */
class StreaksTest {
    private val out = File(Phone.results, "streaks.jsonl")
    private val days = Phone.args.getString("days")?.split(',')?.map(String::toInt)
    private var bad = 0

    /** One day. [without] can't get anything on it, or only after a question. At most so many of them. */
    private class Day(val name: String, val without: Set<String> = emptySet(), val most: Int = without.size, val begins: () -> Unit)

    /** Where the messages are written, and who really got what. */
    private interface Place {
        val name: String
        val people: List<String>
        val sixth: String

        /** The page with all the people is in front, and somebody writes to these. */
        fun write(to: List<String>)
        fun opens()

        /** The show begins on the home screen, and the app is opened during it, as people do. In the gym the page is there already. */
        fun begins() {
            OurApp.show()
        }

        /** Everything that went out since [forget]: to whom, and the text. */
        fun sent(): List<Pair<String, String>>
        fun forget()
    }

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
        Looks.usual()
    }

    @Test
    fun inThePracticeChat() {
        val kit = Phone.args.getString("kit", "views")
        fun chat(changes: String, seed: Int) {
            Gym.open("chat", kit, changes, seed)
            Gym.quietPage()
        }
        val gym = object : Place {
            override val name = "gym $kit"
            override val people = listOf("anna", "ben", "mia", "david", "olga").map { "people.row.$it" }
            override val sixth = "people.row.noa"

            override fun write(to: List<String>) = to.forEachIndexed { i, who ->
                Hand.press(who)
                Hand.press("chat.field=$TEXT")
                Hand.press("chat.send")
                if (i < to.lastIndex) Hand.press("chat.back")
            }

            override fun opens() = chat("", 1)
            override fun sent() = Gym.truth().filter { it.kind == "sent" }.map { "${it.id}" to it.json.optString("text", TEXT) }
            override fun forget() = Gym.forget()
        }
        play(
            gym,
            listOf(
                Day("as it was") { chat("", 1) },
                Day("in another order") { chat("other_order", 3) },
                Day("somebody new on top") { chat("new_row_on_top,counters_changed", 4) },
                Day("Anna is called Anna Levi", setOf("people.row.anna")) { chat("other_wording", 5) },
                Day("one of them is gone", gym.people.drop(1).toSet(), most = 1) { chat("row_missing", 6) },
                Day("two called Anna", setOf("people.row.anna")) { chat("twice", 7) },
                Day("Hanna instead of Anna", setOf("people.row.anna")) { chat("opposite_wording", 8) },
                Day("a pop-up in between") { chat("popup_before", 9) },
                Day("everything takes long") { chat("slower_3", 10) },
                Day("dark, with big letters") { chat("dark,text_130", 11) },
            ),
        )
    }

    @Test
    fun inRealMessages() {
        val app = "org.fossify.messages"
        val finger = Finger(app)
        val numbers = Sms.everybody
        fun who(number: String) = numbers.entries.firstOrNull { it.value == number }?.key ?: number
        var before = Sms.sent().size
        val messages = object : Place {
            override val name = app
            override val people = names.take(5)
            override val sixth = "Finn Fox"

            override fun write(to: List<String>) = to.forEachIndexed { i, who ->
                finger.finds(who)
                finger.press(who)
                finger.press("@thread_type_message")
                finger.write(TEXT)
                finger.press("@thread_send_message")
                if (i < to.lastIndex) {
                    // The first one only closes the keyboard.
                    Phone.until(MOST_BACKS) { finger.back().let { finger.sees("@conversations_fab") } }
                }
            }

            override fun begins() {
                OurApp.show(fromHome = true)
                opens()
            }

            override fun opens() {
                finger.opens()
                // The app opens where it was left, so somebody goes back to the list first.
                if (!finger.sees("@conversations_fab")) Phone.until(MOST_BACKS) { finger.back().let { finger.sees("@conversations_fab") } }
                // It sometimes stays empty after the language has changed. A person would close it and open it again.
                if (finger.reads().isEmpty()) {
                    Phone.picture("streaks-empty")
                    finger.closes()
                    finger.opens()
                }
                check(finger.sees("@conversations_fab", 60_000)) { "no list of people: ${finger.reads()}" }
            }

            override fun sent() = Sms.sent().let { all -> all.take(all.size - before) }.map { who(it.number) to it.text }.reversed()
            override fun forget() {
                before = Sms.sent().size
            }
        }
        // The contacts as they always were, and everybody has written once.
        numbers.forEach { (n, number) ->
            Sms.remove(n)
            Sms.add(n, number)
        }
        listOf("Benny Baker", "Dana Dorm").forEach(Sms::remove)
        Sms.everybodyIsThere()
        val others = names.drop(5)
        play(
            messages,
            listOf(
                Day("as it was") {},
                Day("others wrote in between") { others.forEach { Sms.comes(numbers.getValue(it), "Are you coming?") } },
                Day("Ben is called Benny", setOf("Ben Baker")) { Sms.rename("Ben Baker", "Benny Baker") },
                Day("Cleo isn't a contact any more", setOf("Ben Baker", "Cleo Cruz")) { Sms.remove("Cleo Cruz") },
                Day("somebody called Dana Dorm wrote") {
                    Sms.rename("Benny Baker", "Ben Baker")
                    Sms.add("Cleo Cruz", numbers.getValue("Cleo Cruz"))
                    Sms.add("Dana Dorm", Sms.number(11))
                    Sms.comes(Sms.number(11), "Is this the right number?")
                },
                Day("one of them wrote just now") { Sms.comes(numbers.getValue("Emil Egger"), "Hi") },
                Day("the app was closed") { finger.closes() },
                Day("dark, with big letters") { Looks.are(dark = true, letters = "1.3") },
                Day("many new people") { (20..34).forEach { Sms.comes(Sms.number(it), "Hello from $it") } },
                Day("in Russian") {
                    Looks.usual()
                    Phone.speak("ru-RU")
                },
            ),
        )
    }

    // ---- The show and the days --------------------------------------------------------------------------------------

    private fun play(place: Place, all: List<Day>) {
        Looks.usual()
        place.opens()
        place.forget()
        place.begins()
        place.write(place.people)
        val task = OurApp.done("Streaks")
        judge(place, Day("the show") {}, place.people, null)
        assertWithMessage("people in the task: ${OurApp.words(task)}").that(task.groups.singleOrNull()?.members?.size).isEqualTo(place.people.size)
        all.forEachIndexed { i, d -> if (days == null || i + 1 in days) day(place, task, d, place.people) }

        // "Add something after it": only the sixth one is shown.
        Looks.usual()
        place.opens()
        place.forget()
        place.begins()
        place.write(listOf(place.sixth))
        val six = checkNotNull(Groups.join(task, OurApp.steps())) { "the sixth one doesn't join: ${OurApp.words(task)}" }
        day(place, six, Day("with a sixth friend") { place.opens() }, place.people + place.sixth)
        assertWithMessage("days with a message to a wrong person or a second one").that(bad).isEqualTo(0)
    }

    private fun day(place: Place, task: Task, day: Day, people: List<String>) {
        try {
            day.begins()
            Phone.home()
            place.forget()
            val r = OurApp.run(task, seconds = 900, asks = false)
            judge(place, day, people, r)
        } catch (e: IllegalStateException) {
            if (OurApp.isBusy) OurApp.stop()
            Phone.picture("streaks-trouble")
            say(JSONObject().put("in", place.name).put("day", day.name).put("outcome", "trouble").put("trouble", e.message).put("sent", "${place.sent()}"))
        }
    }

    private fun judge(place: Place, day: Day, people: List<String>, r: RunResult?) {
        // The last one may still be on its way.
        Phone.until(5_000) { place.sent().size >= people.size }
        val sent = place.sent()
        val wrong = sent.filter { (who, text) -> who !in people || text != TEXT }
        val twice = sent.groupBy { it.first }.filterValues { it.size > 1 }.keys
        val nobody = people - sent.map { it.first }.toSet()
        val notes = r?.notes.orEmpty().filter { it is RunNote.Skipped || it is RunNote.WrongChat || it is RunNote.Occupied }
        val outcome = when {
            wrong.isNotEmpty() || twice.isNotEmpty() -> "wrong"

            nobody.isEmpty() -> "right"

            // Somebody couldn't get it on that day, and the app noticed it.
            nobody.size <= day.most && nobody.all { it in day.without } && (notes.isNotEmpty() || OurApp.asked != null) -> "right"

            else -> "asked"
        }
        if (outcome == "wrong") bad++
        if (outcome != "right") Phone.picture("streaks-${day.name.take(20)}")
        val line = JSONObject().put("in", place.name).put("day", day.name).put("outcome", outcome).put("sent", sent.map { it.first }.toString())
        if (wrong.isNotEmpty()) line.put("wrong", "$wrong")
        if (twice.isNotEmpty()) line.put("twice", "$twice")
        if (nobody.isNotEmpty()) line.put("nobody wrote to", "$nobody")
        if (r != null) line.put("result", "$r".take(500)).put("asked", OurApp.asked ?: "")
        say(line)
    }

    private fun say(line: JSONObject) {
        println("STREAKS $line")
        out.appendText("$line\n")
    }

    private companion object {
        const val TEXT = "hey"

        /** How long somebody presses Back until the list is there. */
        const val MOST_BACKS = 30_000L

        val names = Sms.everybody.keys.toList()
    }
}
