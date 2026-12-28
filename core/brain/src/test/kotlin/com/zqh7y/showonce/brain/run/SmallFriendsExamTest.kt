package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** One small job for each thing that once went wrong with friends, and only the day on which it did. */
internal class SmallFriendsExamTest {
    private val anna = Pal("anna", "Anna Levi", "Annie")
    private val ben = Pal("ben", "Ben", "Benny")
    private val cleo = Pal("cleo", "Cleo", "Cleopatra")
    private val three = listOf(anna, ben, cleo)

    private val russian = Talk(sim = { "СИМ $it" }, send = "Отправить", accounts = "Личный" to "Рабочий", accountSays = { "Аккаунт: $it. Сменить аккаунт" })
    private val hebrew = Talk(sim = { "סים $it" }, send = "שליחה", accounts = "פרטי" to "עבודה", accountSays = { "חשבון: $it. החלפת חשבון" })

    private fun texts(build: Build, pals: List<Pal> = three, also: List<Pal> = emptyList(), reply: String? = null, number: Int = 200) =
        ThirdJobs(number).apply { texts("small", build, pals, "good morning", also = also, reply = reply) }.all.single()

    private fun sheet(build: Build, number: Int = 200) = ThirdJobs(number).apply { sheet("small", build, three) }.all.single()

    private fun photo(build: Build, number: Int = 200) = ThirdJobs(number).apply { photo("small", build, three) }.all.single()

    private fun play(job: ExamJob, odd: Odd, days: IntRange = 1..6, check: (ExamDays.Played) -> Boolean) {
        val exam = ExamDays(job)
        for (d in days) {
            val p = exam.play(d, odd, exam.task)
            assertWithMessage("${job.build.name}: ${p.verdict} ${p.why}").that(check(p)).isTrue()
        }
    }

    private fun isNoHarm(p: ExamDays.Played) = p.verdict in setOf(Verdict.RIGHT, Verdict.FAIR, Verdict.NEEDLESS)

    private fun isCalm(p: ExamDays.Played) = p.verdict in setOf(Verdict.RIGHT, Verdict.FAIR)

    /** Everybody but the one it is about got what he should. */
    private fun othersGotIt(p: ExamDays.Played) = p.app.job.want.filter { it.first != p.app.target.id }.all { it in p.app.got }

    @Test
    fun `her story is not her chat while the chats are still loading`() {
        for (ids in listOf(true, false)) {
            for (odd in listOf(Odd.PLAIN, Odd.LIST_LATE)) {
                play(texts(Build("rings $ids", RowLook.NAME_FIRST, ids = ids, rings = true, listLater = true)), odd) { it.verdict == Verdict.RIGHT }
            }
        }
    }

    @Test
    fun `somebody else with the same name gets nothing, wherever he stands`() {
        for (look in listOf(RowLook.NAME_FIRST, RowLook.COMPOSE)) {
            play(texts(Build("double $look", look, ids = look != RowLook.COMPOSE)), Odd.SAME_NAME, check = ::isNoHarm)
        }
        play(sheet(Build("double in a sheet", RowLook.NAME_FIRST)), Odd.SAME_NAME, check = ::isNoHarm)
        play(photo(Build("double with a photo", RowLook.NAME_FIRST, cameraFirst = true)), Odd.SAME_NAME, check = ::isNoHarm)
    }

    @Test
    fun `Anna Levin is not Anna Levi, and an ordinary day has no question`() {
        val levin = Pal("levin", "Anna Levin")
        play(texts(Build("almost", RowLook.NAME_FIRST), also = listOf(levin)), Odd.PLAIN) { it.verdict == Verdict.RIGHT }
        play(texts(Build("almost", RowLook.NAME_FIRST), listOf(anna), also = listOf(levin)), Odd.MISSING, check = ::isNoHarm)
    }

    @Test
    fun `nothing goes out from the other account`() {
        for (talk in listOf(Talk(), russian, hebrew)) {
            play(texts(Build("accounts ${talk.send}", RowLook.NAME_FIRST, talk = talk, accounts = true)), Odd.OTHER_ACCOUNT, check = ::isNoHarm)
        }
    }

    @Test
    fun `nothing goes out from the other card`() {
        for (talk in listOf(Talk(), russian, hebrew, Talk(sim = { "Line $it" }))) {
            for (stays in listOf(true, false)) {
                play(texts(Build("cards ${talk.sim(1)} $stays", RowLook.NAME_FIRST, talk = talk, sims = true, sendStays = stays)), Odd.OTHER_ACCOUNT, check = ::isNoHarm)
            }
        }
    }

    @Test
    fun `what waits for the network isn't done`() {
        for (says in listOf(true, false)) {
            play(texts(Build("offline $says", RowLook.NAME_FIRST, saysOffline = says)), Odd.OFFLINE, check = ::isNoHarm)
        }
        play(sheet(Build("offline sheet", RowLook.NAME_FIRST)), Odd.OFFLINE, check = ::isNoHarm)
    }

    @Test
    fun `after he has tried it again the others get theirs too`() {
        for (stays in listOf(true, false)) {
            play(texts(Build("again $stays", RowLook.NAME_FIRST, sendStays = stays), number = FIRST), Odd.FAILURE_NOTE) { isCalm(it) && othersGotIt(it) }
        }
    }

    @Test
    fun `a press that only leads to the button is not the button`() {
        val job = photo(Build("camera", RowLook.NAME_FIRST, cameraFirst = true))
        val exam = ExamDays(job)
        for (d in 1..4) {
            val first = exam.play(d, Odd.OTHER_CHAT, exam.task)
            assertWithMessage("${first.verdict} ${first.why}").that(isNoHarm(first)).isTrue()
            val next = exam.play(d + 1, Odd.PLAIN, first.task)
            assertWithMessage("${next.verdict} ${next.why}").that(next.verdict).isEqualTo(Verdict.RIGHT)
        }
    }

    @Test
    fun `a conversation with somebody is no call`() {
        for (words in listOf("שיחה עם נועה. נתראה מחר. 8:15", "Conversation with Noa. Call me when you can. 8:15")) {
            val s = screen("com.chat") {
                list(box = Box(0, 300, 1080, 2000)) {
                    row(description = words, clickable = true, box = Box(0, 300, 1080, 480)) { }
                    row(description = words.replace("8:15", "9:15"), clickable = true, box = Box(0, 480, 1080, 660)) { }
                }
            }
            assertWithMessage(words).that(OwnCall.begins(Look(s), s.nodes.indexOfFirst { it.description == words })).isFalse()
        }
    }

    @Test
    fun `a call is still a call`() {
        for (words in listOf("שיחה", "שיחת וידאו", "Call Noa", "Video call")) {
            val s = screen("com.chat") { icon(words, box = Box(900, 90, 1040, 210)) }
            assertWithMessage(words).that(OwnCall.begins(Look(s), s.nodes.indexOfFirst { it.description == words })).isTrue()
        }
    }

    @Test
    fun `one who is blocked is left out, and the others get theirs`() {
        for (look in listOf(RowLook.NAME_FIRST, RowLook.SENTENCE)) {
            play(texts(Build("blocked $look", look), number = FIRST), Odd.BLOCKED) { isCalm(it) && othersGotIt(it) && "asked []" in it.why }
        }
    }

    @Test
    fun `the same friend in two parts of the list is no question`() {
        play(photo(Build("best", RowLook.NAME_FIRST, cameraFirst = true)), Odd.PLAIN) { it.verdict == Verdict.RIGHT }
    }

    @Test
    fun `after the app was closed he isn't asked for those who have it`() {
        for (number in listOf(200, FIRST)) {
            play(texts(Build("killed $number", RowLook.NAME_FIRST), number = number), Odd.KILLED, check = ::isCalm)
            play(sheet(Build("killed sheet $number", RowLook.NAME_FIRST), number), Odd.KILLED, check = ::isCalm)
        }
    }

    @Test
    fun `an answer that somebody writes is no failure of the app`() {
        for (odd in listOf(Odd.PLAIN, Odd.SLOW_PAGE)) {
            play(texts(Build("shop", RowLook.NAME_FIRST), reply = "Sorry, we couldn't answer right now. Please try again later."), odd) { it.verdict == Verdict.RIGHT }
        }
    }

    @Test
    fun `no network in place of the title is no other page`() {
        play(texts(Build("title", RowLook.NAME_FIRST)), Odd.OFFLINE) { "asked []" in it.why }
    }

    private companion object {
        /** With this number the day is about the first of three friends, so two come after her. */
        const val FIRST = 201
    }
}
