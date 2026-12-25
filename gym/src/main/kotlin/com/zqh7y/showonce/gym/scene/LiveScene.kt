package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.plain
import java.util.Locale

/** A live match. Numbers and lines change four times a second and never stop. The button itself stands still. */
internal class LiveScene(world: World) : Scene(world) {
    private var tick = 0
    private var joined = world.startsOpposite

    init {
        next()
    }

    private fun next() {
        world.later(250) {
            tick++
            world.refresh()
            next()
        }
    }

    override fun page() = Page(
        name = "live",
        title = say(TITLE),
        start = backArrow("moving.back") { world.open(say(TITLE)) },
        actions = listOf(icon("moving.bell", Icon.BELL, Common.NOTIFICATIONS, R.id.action_notifications)),
        body = listOf(
            Picture(130, Icon.SUN),
            text(plain("3 : 2"), size = TextSize.BIG, viewId = R.id.live_score, centered = true),
            text(plain(clock()), viewId = R.id.live_clock, centered = true),
            Picture(6, share = tick % 40 / 40f, strong = true),
            text(WATCHING, facts.count(1_200 + tick * 7 % 90), size = TextSize.SMALL, viewId = R.id.live_viewers),
            text(LINES[tick / 4 % LINES.size], viewId = R.id.live_line),
            toggle(join(), joined),
            row("moving.table", say(TABLE, facts.day()), R.id.row_table, Icon.CALENDAR),
            row("moving.tickets", say(TICKETS, facts.price(4_500)), R.id.row_tickets, Icon.TICKET),
        ),
    )

    private fun join() =
        button("moving.join", JOIN, R.id.btn_join, symbol = Icon.PLUS, wide = true, target = true) { joined = !joined }

    private fun clock(): String {
        val seconds = 71 * 60 + tick / 4
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
    }

    private companion object {
        val TITLE = Phrase("Live match", "Матч в эфире", "משחק חי")
        val WATCHING = Phrase("{0} people are watching", "Смотрят: {0}", "{0} צופים")
        val TABLE = Phrase("Table of {0}", "Таблица на {0}", "טבלה ל-{0}")
        val TICKETS = Phrase("Tickets from {0}", "Билеты от {0}", "כרטיסים מ-{0}")
        val JOIN = Phrase("Join", "Присоединиться", "הצטרף")
            .near("Join the chat", "Присоединиться к чату", "הצטרף לצ'אט")
            .far("Take part", "Участвовать", "קח חלק")
            .opposite("Leave", "Покинуть", "עזוב")
        val LINES = listOf(
            Phrase("Corner for the guests", "Угловой у гостей", "קרן לאורחים"),
            Phrase("What a save!", "Какой сейв!", "איזו הצלה!"),
            Phrase("The ball is out", "Мяч за линией", "הכדור בחוץ"),
            Phrase("A new player comes on", "Выходит новый игрок", "שחקן חדש נכנס"),
            Phrase("Free kick on the left", "Штрафной слева", "בעיטה חופשית משמאל"),
        )
    }
}
