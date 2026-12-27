package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Days on which the app needn't ask, because the page says which button it is. And the days that only look like it: there it asks. */
class FewerQuestionsTest {
    private val hash = WordHash("test")

    private fun Screen.at(id: String): Int = nodes.indices.single { nodes[it].viewId?.substringAfter(":id/") == id }

    private fun find(mark: Mark, now: Screen, kind: StepKind = StepKind.PRESS, once: Boolean = false, newScreen: Boolean = false): Answer =
        Finder().find(now, Step("s1", kind, mark, once = once, expected = Expected(newScreen = newScreen)), hash)

    private fun assertAsks(what: String, a: Answer) = assertWithMessage(what).that(a).isNotInstanceOf(Answer.Found::class.java)

    private fun assertFound(a: Answer, node: Int) = assertThat((a as? Answer.Found)?.node).isEqualTo(node)

    // ---- The same button with more words ----------------------------------------------------------------------------

    private fun lesson(says: String, id: String = "btn_lesson", top: Int = 700, title: String = "Piano lesson"): Screen = screen("com.piano", title = "Piano") {
        icon("Menu", id = "menu", box = Box(0, 60, 120, 180))
        text(title, id = "title", box = Box(140, 60, 700, 180))
        text("Week 4", id = "week", box = Box(40, 300, 700, 360))
        button(says, id = id, box = Box(40, top, 1_040, top + 130))
        text("Scales", id = "part_one", box = Box(40, 1_200, 700, 1_260))
        text("A song with two hands", id = "part_two", box = Box(40, 1_300, 700, 1_360))
        button("Profile", id = "profile", box = Box(40, 2_100, 500, 2_230))
    }

    private fun longer(from: String, to: String, id: String = "btn_lesson", top: Int = 700, once: Boolean = false, newScreen: Boolean = false): Answer {
        val shown = lesson(from)
        return find(MarkMaker.mark(shown, shown.at("btn_lesson"), hash), lesson(to, id, top), once = once, newScreen = newScreen)
    }

    @Test
    fun `more words that say something new are another button`() {
        for ((from, to) in listOf(
            "Start" to "Start your piano lesson", "Start lesson" to "Start today's lesson", "Log in" to "Log in again", "Start" to "Start free month", "Start" to "Start with a teacher",
            "Start lesson" to "Start tomorrow's lesson", "Reply" to "Reply to all",
            "Delete" to "Delete lesson", "Share" to "Share with everyone", "Start lesson" to "Stop the piano lesson", "Start" to "Start lesson 5",
            "Start lesson" to "Don't start the lesson", "Lesson" to "Piano lesson", "Add" to "Add again", "Save" to "Save and send",
        )) {
            assertAsks("$from, $to", longer(from, to))
        }
    }

    @Test
    fun `more words are not enough with another id, for what sends, or at the other end of the page`() {
        val to = "Start your piano lesson"
        assertAsks("another id", longer("Start", to, id = "btn_other"))
        assertAsks("sends", longer("Start", to, once = true))
        assertAsks("elsewhere", longer("Start", to, top = 1_700))
        val shown = lesson("Start")
        assertAsks(
            "another page",
            find(
                MarkMaker.mark(shown, shown.at("btn_lesson"), hash),
                screen("com.piano", title = "Shop") {
                    text("Shop", id = "shop_title", box = Box(140, 60, 700, 180))
                    button(to, id = "btn_lesson", box = Box(40, 700, 1_040, 830))
                },
            ),
        )
    }

    /** The same title on two shelves, once for 25 and once for 36. */
    private fun shelves(says: String, near: Boolean): Screen = screen("com.books", title = "Books") {
        icon("Menu", id = "menu", box = Box(0, 60, 120, 180))
        text("Books", id = "title", box = Box(140, 60, 700, 180))
        icon("Search", id = "search", box = Box(900, 60, 1_020, 180))
        list(id = "shelf", box = Box(0, 200, 1_080, 2_300)) {
            for ((k, name) in listOf(if (near) "Garden" else "Rivers", "Bread", if (near) "Trams" else "Garden").withIndex()) {
                group(id = "book", box = Box(0, 200 + k * 700, 1_080, 900 + k * 700)) {
                    text(name, id = "book_title", box = Box(40, 220 + k * 700, 900, 280 + k * 700))
                    button(says, id = "btn_keep", box = Box(40, 400 + k * 700, 500, 530 + k * 700))
                }
            }
        }
    }

    @Test
    fun `the button of a row got more words`() {
        val shown = shelves("Add", near = true)
        val mark = MarkMaker.mark(shown, shown.nodes.indices.first { shown.nodes[it].viewId?.endsWith("btn_keep") == true }, hash)
        assertAsks("near", find(mark, shelves("Add to my books", near = true)))
        assertAsks("far away", find(mark, shelves("Add to my books", near = false)))
        assertAsks("again", find(mark, shelves("Add again", near = true)))
    }

    // ---- Cut off by the edge ------------------------------------------------------------------------------------------

    /** A shelf that goes sideways in a list that goes down. The bottom edge cuts off the button, so nobody can read it. */
    private fun cut(shelfEnds: Int, listEnds: Int): Pair<Screen, List<Int>> {
        var outer = -1
        var inner = -1
        val s = screen("com.books", title = "Books") {
            text("Books", id = "title", box = Box(140, 60, 700, 180))
            text("Read again", id = "again", box = Box(140, 200, 700, 260))
            outer = list(id = "shelves", box = Box(0, 300, 1_080, listEnds)) {
                inner = list(id = "shelf", box = Box(0, 900, 1_080, shelfEnds)) {
                    group(id = "book", box = Box(0, 900, 500, 1_600)) {
                        text("Garden", id = "book_title", box = Box(40, 920, 400, 980))
                        button(null, id = "btn_keep", box = Box(40, 1_400, 400, 1_530))
                    }
                }
            }
        }
        return s to listOf(outer, inner)
    }

    private fun move(page: Screen): Move {
        val shown = screen("com.books", title = "Books") {
            text("Books", id = "title", box = Box(140, 60, 700, 180))
            text("Read again", id = "again", box = Box(140, 200, 700, 260))
            list(id = "shelves", box = Box(0, 300, 1_080, 2_300)) {
                list(id = "shelf", box = Box(0, 900, 1_080, 1_700)) {
                    group(id = "book", box = Box(0, 900, 500, 1_600)) {
                        text("Garden", id = "book_title", box = Box(40, 920, 400, 980))
                        button("Add", id = "btn_keep", box = Box(40, 1_400, 400, 1_530))
                    }
                }
            }
        }
        val seeker = Seeker(Step("s1", StepKind.PRESS, MarkMaker.mark(shown, shown.at("btn_keep"), hash)), hash)
        var now = 0L
        while (now < 60_000) {
            val m = seeker.next(Look(page), now)
            if (m !is Move.Wait) return m
            now += maxOf(m.millis, 50)
        }
        error("It waits for ever")
    }

    @Test
    fun `a button cut off by two lists is brought into view by the outer one`() {
        val (page, lists) = cut(shelfEnds = 1_500, listEnds = 1_500)
        assertThat(move(page)).isEqualTo(Move.Scroll(lists[0], forward = true))
    }

    @Test
    fun `only the list that cuts it off is moved, and a button in full view is asked about`() {
        val (page, lists) = cut(shelfEnds = 1_500, listEnds = 2_300)
        assertThat(move(page)).isEqualTo(Move.Scroll(lists[1], forward = true))
        assertThat(move(cut(shelfEnds = 1_700, listEnds = 2_300).first)).isInstanceOf(Move.AskWhich::class.java)
    }

    // ---- Another language ---------------------------------------------------------------------------------------------

    private class Words(val title: String, val line: String, val more: String, val send: String, val ask: String)

    private val english = Words("Moving house", "We carry it for you", "Prices for this year", "Send request", "Questions")
    private val russian = Words("Переезд", "Мы носим за вас", "Цены на этот год", "Отправить заявку", "Вопросы")

    private fun form(w: Words, sendId: String? = "btn_submit", second: String? = null): Screen = screen("com.move", title = "Move") {
        text(w.title, id = "title", box = Box(40, 60, 1_000, 160))
        text(w.line, id = "line", box = Box(40, 300, 1_000, 360))
        text(w.more, id = "more", box = Box(40, 400, 1_000, 460))
        button(w.send, id = sendId, box = Box(40, 900, 1_040, 1_030))
        button(second ?: w.ask, id = "btn_ask", box = Box(40, 1_300, 1_040, 1_430))
    }

    private fun translated(now: Screen): Answer = form(english).let { find(MarkMaker.mark(it, it.at("btn_submit"), hash), now, once = true) }

    @Test
    fun `in another language only words that are known to the last one count`() {
        fun with(send: String) = Words(russian.title, russian.line, russian.more, send, russian.ask)
        assertAsks("a word nobody knows", translated(form(russian)))
        assertAsks("two that send", translated(form(russian, second = "Отправить жалобу")))
        assertAsks("another id", translated(form(russian, sendId = "btn_first")))
        assertAsks("does something else", translated(form(with("Удалить заявку"))))
        assertAsks("nobody can read it", translated(form(with("Заявку долой"))))
        assertAsks("the opposite", translated(form(with("Не отправить заявку"))))
        assertAsks("only this button is Russian", translated(form(Words(english.title, english.line, english.more, russian.send, english.ask))))
        val delete = form(Words(english.title, english.line, english.more, "Delete account", english.ask))
        assertAsks("what can't be taken back", find(MarkMaker.mark(delete, delete.at("btn_submit"), hash), form(with("Удалить заявку"))))
    }

    // ---- Ids written in another way ------------------------------------------------------------------------------------

    /** The same settings once as a web page and once built by the app. */
    private fun player(native: Boolean, second: String = "btn_stop", play: String? = null, prefix: String = "com.radio:id/"): Screen {
        fun ScreenBuilder.thing(id: String, role: Role, text: String?, box: Box, press: Boolean = false) =
            node(Node(role = role, viewId = if (native) prefix + id else id, text = text, box = box, clickable = press))
        return screen("com.radio", title = "Radio") {
            thing("title", Role.TEXT, null, Box(40, 60, 1_000, 160))
            thing("wave", Role.IMAGE, null, Box(40, 300, 1_000, 700))
            thing("btn_play", Role.BUTTON, play, Box(40, 900, 500, 1_030), press = true)
            thing(second, Role.BUTTON, null, Box(540, 900, 1_000, 1_030), press = true)
        }
    }

    @Test
    fun `an id is the same with and without the name of the app in front`() {
        val shown = player(native = false)
        val now = player(native = true)
        val mark = MarkMaker.mark(shown, shown.at("btn_play"), hash)
        val same = Ids.asOn(mark, Look(now), hash)
        assertThat(same.viewId).isEqualTo("com.radio:id/btn_play")
        assertThat(same.screen.ids).isEqualTo(Look(now).print(hash).ids)
        // And back again.
        assertThat(Ids.asOn(same, Look(shown), hash).viewId).isEqualTo("btn_play")
    }

    @Test
    fun `ids of another app, of another page, or a mix of both stay what they are`() {
        val shown = player(native = false)
        val mark = MarkMaker.mark(shown, shown.at("btn_play"), hash)
        assertThat(Ids.asOn(mark, Look(player(native = true, prefix = "com.other:id/")), hash)).isEqualTo(mark)
        val other = screen("com.radio", title = "Radio") {
            text("Radio", id = "title")
            button("Play", id = "btn_play")
        }
        assertThat(Ids.asOn(mark, Look(other), hash)).isEqualTo(mark)
        assertThat(Ids.asOn(mark, Look(shown), hash)).isEqualTo(mark)
        // The same id, but it does something else today.
        val now = player(native = true, play = "Delete")
        val play = player(native = false, play = "Play")
        assertAsks("Delete", find(MarkMaker.mark(play, play.at("btn_play"), hash), now))
    }

    // ---- A row whose name is only read aloud ---------------------------------------------------------------------------

    private class Line(val name: String?, val aloud: String? = null)

    private fun chats(vararg lines: Line): Screen = screen("com.chat", title = "Chats") {
        text("Chats", id = "toolbar", box = Box(40, 60, 700, 160))
        list(id = "chat_list", box = Box(0, 200, 1_080, 2_200)) {
            for ((k, l) in lines.withIndex()) {
                val y = 200 + k * 200
                group(id = "chat_row", clickable = true, description = l.aloud, box = Box(0, y, 1_080, y + 200)) {
                    if (l.name != null) text(l.name, id = "row_title", box = Box(170, y + 40, 900, y + 100))
                    text("See you at $k", id = "row_text", box = Box(170, y + 110, 900, y + 160))
                }
            }
        }
    }

    private fun anna(now: Screen): Answer {
        val shown = chats(Line("Ben"), Line("Mia"), Line("Anna"), Line("Olga"))
        val row = shown.nodes.indices.filter { shown.nodes[it].viewId?.endsWith("chat_row") == true }[2]
        return find(MarkMaker.mark(shown, row, hash), now, StepKind.PICK_IN_LIST)
    }

    @Test
    fun `a name that is only read aloud picks nobody`() {
        assertAsks("her name", anna(chats(Line("Ben"), Line("Mia"), Line(null, "Anna"), Line("Olga"))))
        assertAsks("somebody else", anna(chats(Line("Ben"), Line("Mia"), Line(null, "Anna Levi"), Line("Olga"))))
        assertAsks("Ben is written there", anna(chats(Line("Ben", "Anna"), Line("Mia"), Line("Dana"), Line("Olga"))))
        assertAsks("two of them", anna(chats(Line("Ben"), Line(null, "Anna"), Line(null, "Anna"), Line("Olga"))))
        assertAsks("nobody else has a name", anna(chats(Line(null, "Anna"), Line(null), Line(null))))
    }

    // ---- The only text field ---------------------------------------------------------------------------------------------

    private fun letter(ids: String, fields: Int = 1, top: Int = 1_900, title: String = "Olga", first: Boolean = false): Screen = screen("com.mail", title = "Mail") {
        icon("Back", id = "${ids}1", box = Box(0, 60, 120, 180))
        text(title, id = "${ids}2", box = Box(140, 60, 700, 180))
        icon("Call", id = "${ids}3", box = Box(900, 60, 1_020, 180))
        text("Yesterday it rained", id = "${ids}4", box = Box(40, 400, 900, 460))
        text("Only until noon", id = "${ids}5", box = Box(40, 600, 900, 660))
        if (first) field(id = "${ids}8", box = Box(40, 1_600, 1_040, 1_730))
        repeat(fields) { k -> field(id = "${ids}6$k", box = Box(150, top - k * 300, 900, top + 130 - k * 300)) }
    }

    private fun typed(now: Screen): Answer = letter("old").let { find(MarkMaker.mark(it, it.at("old60"), hash), now, StepKind.TYPE) }

    @Test
    fun `an update renamed everything, and there is still only one text field`() {
        val now = letter("new")
        assertFound(typed(now), now.at("new60"))
    }

    @Test
    fun `one of two text fields, one elsewhere or one on another page is asked about`() {
        assertAsks("two", typed(letter("new", fields = 2)))
        assertAsks("one came before it", typed(letter("new", first = true)))
        assertAsks("elsewhere", typed(letter("new", top = 1_000)))
        assertAsks(
            "another page",
            typed(
                screen("com.mail", title = "Mail") {
                    icon("Back", id = "new1", box = Box(0, 60, 120, 180))
                    text("Search", id = "new2", box = Box(140, 60, 700, 180))
                    field(id = "new3", box = Box(150, 1_900, 900, 2_030))
                },
            ),
        )
    }

    // ---- The button itself is out of view -------------------------------------------------------------------------------

    private fun episode(visible: Boolean, says: String = "Download", ownId: String = "btn_download", keyboard: Boolean = false): Screen = screen("com.pod", title = "Pod") {
        text("Episode 12", id = "title", box = Box(40, 60, 700, 160))
        text("About bees", id = "about", box = Box(40, 260, 700, 320))
        button(says, id = ownId, visible = visible, box = if (visible) Box(40, 900, 1_040, 1_030) else Box(40, 2_250, 1_040, 2_380))
        if (!visible) button("Download", id = "tile_button", box = Box(40, 900, 1_040, 1_030))
        text("Sound: 40 minutes", id = "sound", box = Box(40, 1_100, 700, 1_160))
        if (keyboard) keyboard(top = 1_500)
    }

    @Test
    fun `the button is under the keyboard, and what looks like it is something else`() {
        val shown = episode(visible = true)
        val mark = MarkMaker.mark(shown, shown.at("btn_download"), hash)
        assertThat(find(mark, episode(visible = false, keyboard = true))).isEqualTo(Answer.NotHereYet(NotHere.UNDER_KEYBOARD))
        assertThat(find(mark, episode(visible = false))).isEqualTo(Answer.NotHereYet(NotHere.NOTHING_FITS))
    }

    @Test
    fun `hidden buttons that are not ours change nothing`() {
        val shown = episode(visible = true)
        val mark = MarkMaker.mark(shown, shown.at("btn_download"), hash)
        for (now in listOf(episode(visible = false, says = "Remove"), episode(visible = false, ownId = "btn_other"))) {
            assertThat(find(mark, now)).isNotEqualTo(Answer.NotHereYet(NotHere.NOTHING_FITS))
        }
    }

    // ---- What a press did out of view ------------------------------------------------------------------------------------

    private fun map(scale: String, info: String? = null, says: String = "Closer"): Screen = screen("com.map", title = "Map") {
        button(says, id = "btn_in", box = Box(800, 900, 1_000, 1_030))
        text(scale, id = "scale", visible = false, box = Box(40, 2_390, 200, 2_400))
        if (info != null) text(info, id = "info", visible = false, box = Box(40, 2_390, 900, 2_400))
    }

    private fun after(before: Screen, now: Screen, since: Long, once: Boolean = false): After {
        val node = before.at("btn_in")
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(before, node, hash), once = once, expected = Expected(anyChange = true))
        return Aftermath(hash).check(step, Look(before), node, Look(now), since)
    }

    @Test
    fun `what changes out of view is no proof that the press worked`() {
        assertThat(after(map("800 m"), map("400 m"), 1_000)).isEqualTo(After.WAIT)
        assertThat(after(map("800 m"), map("400 m"), 3_000)).isEqualTo(After.NOTHING)
        assertThat(after(map("800 m"), map("800 m"), 3_000)).isEqualTo(After.NOTHING)
        assertThat(after(map("800 m"), map("800 m", info = "6 cars"), 3_000)).isEqualTo(After.NOTHING)
        assertThat(after(map("800 m"), map("400 m"), 3_000, once = true)).isEqualTo(After.NOTHING)
    }

    // ---- Another page in the same frame -----------------------------------------------------------------------------------

    private fun frame(title: String, line: String, says: String, top: Int = 800): Screen = screen("com.radio", title = null) {
        text(title, id = "title", box = Box(40, top, 1_000, top + 80))
        text(line, id = "text", box = Box(40, 1_000, 1_000, 1_060))
        button("Back", id = "no", box = Box(40, 1_900, 500, 2_030))
        button(says, id = "yes", box = Box(540, 1_900, 1_000, 2_030))
    }

    @Test
    fun `a yes to something else is asked about, in the same words and in another language`() {
        for ((says, now) in listOf("OK" to "OK", "Yes" to "Yes", "Delete" to "Delete", "Confirm" to "Подтвердить", "Continue" to "Continue")) {
            for (top in listOf(60, 800)) {
                val shown = frame("Welcome", "Good to see you", says, top)
                val mark = MarkMaker.mark(shown, shown.at("yes"), hash)
                assertAsks("$says, $top", find(mark, frame("Remove all stations", "They are gone then", now, top)))
                assertFound(find(mark, shown), shown.at("yes"))
            }
        }
    }

    @Test
    fun `the keyboard is hidden before anything else is taken for our button`() {
        val shown = episode(visible = true)
        val mark = MarkMaker.mark(shown, shown.at("btn_download"), hash)
        for (now in listOf(episode(visible = false, says = "Download again", keyboard = true), episode(visible = false, ownId = "btn_other", keyboard = true))) {
            assertThat(find(mark, now)).isEqualTo(Answer.NotHereYet(NotHere.UNDER_KEYBOARD))
        }
        assertAsks("ours is out of view and says something else", find(mark, episode(visible = false, says = "Remove")))
    }

    @Test
    fun `the field may be typed into only when it still asks for the same`() {
        fun entry(ids: String, hint: String?): Screen = screen("com.notes", title = null) {
            for ((k, t) in listOf("New entry", "Garden", "Remember the water").withIndex()) text(t, id = "$ids$k", box = Box(40, 300 + k * 100, 900, 360 + k * 100))
            field(hint, id = "${ids}9", box = Box(150, 1_900, 900, 2_030))
        }
        for ((was, now, isSame) in listOf(Triple(null, null, true), Triple("Note", "Note", true), Triple(null, "Search", false), Triple("Note", "Search", false), Triple("Note", null, false))) {
            val shown = entry("old", was)
            val a = find(MarkMaker.mark(shown, shown.at("old9"), hash), entry("new", now), StepKind.TYPE)
            assertWithMessage("$was, $now").that(a is Answer.Found).isEqualTo(isSame)
        }
    }
}
