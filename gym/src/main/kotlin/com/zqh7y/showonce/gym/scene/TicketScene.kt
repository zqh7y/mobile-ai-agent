package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize

/**
 * The same page in two versions, like an app that tries out a new look on half of its users. An even seed shows the old
 * one, an odd seed the new one: other order, other ids, some other words.
 */
internal class TicketScene(world: World) : Scene(world) {
    private val new = world.request.seed % 2 != 0
    private var shown = world.startsOpposite

    override fun page() = Page(
        name = if (new) "trip_new" else "trip_old",
        title = say(if (new) TITLE_NEW else TITLE),
        start = backArrow("ticket.back") { world.open(say(TRIPS)) },
        actions = if (new) listOf(share(), more()) else listOf(more()),
        body = if (new) newBody() else oldBody(),
    )

    private fun oldBody(): List<Part> = listOf(
        text(ROUTE, size = TextSize.HEADING, viewId = R.id.trip_route),
        text(WHEN, facts.day(2), facts.time(8, 15), viewId = R.id.trip_time),
        toggle(show(R.id.btn_show_ticket), shown),
        code(),
        row("ticket.route", say(STOPS, facts.count(6)), R.id.trip_row, Icon.PIN),
        row("ticket.refund", say(REFUND, facts.price(3_400)), R.id.trip_row, Icon.TRASH),
        row("ticket.help", say(Common.HELP), R.id.trip_row, Icon.CHAT),
        share().copy(symbol = Icon.SHARE),
    )

    private fun newBody(): List<Part> = listOf(
        Picture(110, Icon.PHOTO),
        card(
            text(WHEN, facts.day(2), facts.time(8, 15), size = TextSize.HEADING, viewId = R.id.header_time),
            text(ROUTE, viewId = R.id.header_route),
            across(
                button(
                    "ticket.route",
                    STOPS,
                    R.id.action_stops,
                    facts.count(6),
                    loud = Loud.OUTLINED,
                    symbol = Icon.PIN,
                    grow = true,
                ),
                toggle(show(R.id.action_ticket).copy(grow = true, wide = false), shown),
            ),
            key = "trip",
        ),
        code(),
        button(
            "ticket.refund",
            REFUND,
            R.id.action_refund,
            facts.price(3_400),
            loud = Loud.QUIET,
            symbol = Icon.TRASH,
            wide = true,
        ),
        button("ticket.help", Common.HELP, R.id.action_help, loud = Loud.QUIET, symbol = Icon.CHAT, wide = true),
    )

    private fun show(viewId: Int) =
        button("ticket.show", SHOW, viewId, symbol = Icon.TICKET, wide = true, target = true) { shown = !shown }

    /** The place of the code is always there, so that the page doesn't jump. */
    private fun code(): Part =
        if (shown) Picture(90, Icon.TICKET, say(CODE), strong = true) else text(HIDDEN, size = TextSize.SMALL)

    private fun share() = icon("ticket.share", Icon.SHARE, SHARE, R.id.action_share)

    private fun more() = icon("ticket.more", Icon.MORE, Common.MORE, R.id.action_more)

    private companion object {
        val TITLE = Phrase("My trip", "Моя поездка", "הנסיעה שלי")
        val TITLE_NEW = Phrase("Trip to the sea", "Поездка на море", "נסיעה לים")
        val TRIPS = Phrase("All trips", "Все поездки", "כל הנסיעות")
        val ROUTE = Phrase("Central station to Harbour", "Вокзал — Порт", "תחנה מרכזית – נמל")
        val WHEN = Phrase("{0}, {1}", "{0}, {1}", "{0}, {1}")
        val STOPS = Phrase("Stops ({0})", "Остановки ({0})", "תחנות ({0})")
        val REFUND = Phrase("Return for {0}", "Вернуть за {0}", "החזר ב-{0}")
        val SHARE = Phrase("Share", "Поделиться", "שתף")
        val HIDDEN = Phrase("Show the code when you get on.", "Покажите код при посадке.", "הצג את הקוד בעלייה.")
        val CODE = Phrase("Ticket code", "Код билета", "קוד הכרטיס")
        val SHOW = Phrase("Show ticket", "Показать билет", "הצג כרטיס")
            .near("Show my ticket", "Показать мой билет", "הצג את הכרטיס שלי")
            .far("Open QR code", "Открыть QR-код", "פתח קוד QR")
            .opposite("Hide ticket", "Скрыть билет", "הסתר כרטיס")
    }
}
