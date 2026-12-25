package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize
import kotlin.random.Random

/**
 * A page with a pop-up that comes at once, after a while or after the first press. The seed decides, or the change that
 * brings a pop-up everywhere else.
 */
internal class VisitScene(world: World) : Scene(world) {
    /** Two pop-ups on top of each other would be one too many. */
    override val own = setOf(Change.POPUP_BEFORE, Change.POPUP_AFTER)

    private var inside = world.startsOpposite
    private val dice = Random(world.request.seed)
    private val popups = Popups(world, dice)
    private val moment = dice.nextInt(3)
    private val decided = own.any { has(it) }
    private var popup = if (decided) has(Change.POPUP_BEFORE) else moment == 0
    private var popupWaits = if (decided) has(Change.POPUP_AFTER) else moment == 2

    init {
        if (!decided && moment == 1) world.later(dice.nextLong(400, 3_000)) { show() }
    }

    override fun page() = Page(
        name = "visit",
        title = say(TITLE),
        start = icon("visit.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        body = listOf(
            Picture(140, Icon.HOME, say(PLACE)),
            text(PLACE, size = TextSize.HEADING, viewId = R.id.place_name),
            text(OPEN_UNTIL, facts.time(21, 0), facts.day(), size = TextSize.SMALL),
            toggle(checkIn(), inside),
            row("visit.history", say(VISITS, facts.count(23)), R.id.row_history, Icon.CLOCK),
            row("visit.prices", say(PRICES, facts.price(1_800)), R.id.row_prices, Icon.TICKET),
        ),
        overs = if (popup) listOf(popups.over { popup = false }) else emptyList(),
    )

    override fun back(): Boolean = popup.also { popup = false }

    private fun checkIn() =
        button("visit.check_in", CHECK_IN, R.id.btn_check_in, symbol = Icon.CHECK, wide = true, target = true) {
            inside = !inside
            if (popupWaits) world.later(500) { show() }
            popupWaits = false
        }

    private fun show() {
        popup = true
        world.refresh()
    }

    private companion object {
        val TITLE = Phrase("Your visit", "Ваш визит", "הביקור שלך")
        val PLACE = Phrase("Swimming hall", "Бассейн", "בריכת שחייה")
        val OPEN_UNTIL = Phrase("Open until {0}, {1}", "Открыто до {0}, {1}", "פתוח עד {0}, {1}")
        val VISITS = Phrase("My visits ({0})", "Мои визиты ({0})", "הביקורים שלי ({0})")
        val PRICES = Phrase("Day ticket: {0}", "Билет на день: {0}", "כרטיס יומי: {0}")
        val CHECK_IN = Phrase("Check in", "Отметить приход", "רישום כניסה")
            .near("Check in here", "Отметить приход здесь", "רישום כניסה כאן")
            .far("I'm here", "Я на месте", "הגעתי")
            .opposite("Check out", "Отметить уход", "רישום יציאה")
    }
}
