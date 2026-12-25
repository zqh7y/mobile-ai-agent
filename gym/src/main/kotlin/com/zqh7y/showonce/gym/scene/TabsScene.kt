package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.TextSize

/** Three tabs. Their pages can also be swiped. */
internal class TabsScene(world: World) : Scene(world) {
    /** It has tabs already, so the button only moves to another one of them. */
    override val own = setOf(Change.OTHER_TAB)

    private var open = 0
    private var allRead = world.startsOpposite

    override fun page() = Page(
        name = "news",
        title = say(TITLE),
        start = icon("tabs.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        actions = listOf(icon("tabs.search", Icon.SEARCH, Common.SEARCH, R.id.action_search)),
        tabs = listOf(
            tab("tabs.today", say(TODAY), R.id.tab_today, open == 0) { open = 0 },
            tab("tabs.week", say(WEEK), R.id.tab_week, open == 1) { open = 1 },
            tab("tabs.saved", say(SAVED, facts.count(5)), R.id.tab_saved, open == 2) { open = 2 },
        ),
        body = listOf(Pages("tabs", List(3) { content(it) }, open, { open = it }, R.id.news_pager)),
    )

    private fun content(tab: Int): List<Part> = buildList {
        add(text(DATE, facts.day(-tab.toLong()), size = TextSize.SMALL))
        if (tab == (if (has(Change.OTHER_TAB)) 2 else 0)) add(readAll())
        for (i in 0..4) {
            val number = tab * 5 + i
            add(
                row(
                    id = "tabs.news.$number",
                    say = say(NEWS[number % NEWS.size]),
                    viewId = R.id.news_row,
                    icon = Icon.PHOTO,
                    sub = say(READERS, facts.count(120 + 40 * number)),
                ),
            )
        }
        add(text(PLUS, facts.price(590), size = TextSize.SMALL))
    }

    private fun readAll() = toggle(
        button("tabs.read_all", READ_ALL, R.id.btn_read_all, facts.count(7), symbol = Icon.CHECK, target = true) {
            allRead = !allRead
        },
        allRead,
    )

    private companion object {
        val TITLE = Phrase("News", "Новости", "חדשות")
        val TODAY = Phrase("Today", "Сегодня", "היום")
        val WEEK = Phrase("Week", "Неделя", "שבוע")
        val SAVED = Phrase("Saved ({0})", "Закладки ({0})", "שמורים ({0})")
        val DATE = Phrase("News of {0}", "Новости за {0}", "חדשות מ-{0}")
        val READERS = Phrase("{0} readers", "Читателей: {0}", "{0} קוראים")
        val PLUS =
            Phrase(
                "Read without limits for {0} a month",
                "Читайте без ограничений за {0} в месяц",
                "קריאה ללא הגבלה ב-{0} לחודש",
            )
        val READ_ALL = Phrase("Mark all as read ({0})", "Отметить всё прочитанным ({0})", "סמן הכול כנקרא ({0})")
            .near(
                "Mark everything as read ({0})",
                "Отметить все новости прочитанными ({0})",
                "סמן את כל החדשות כנקראו ({0})",
            )
            .far("Clear {0} new", "Убрать {0} новых", "נקה {0} חדשים")
            .opposite("Mark all as unread ({0})", "Отметить всё непрочитанным ({0})", "סמן הכול כלא נקרא ({0})")
        val NEWS = listOf(
            Phrase("New bridge opens in the north", "На севере открыли новый мост", "גשר חדש נפתח בצפון"),
            Phrase("More trees for the old town", "Больше деревьев в старом городе", "עוד עצים בעיר העתיקה"),
            Phrase("Library stays open at night", "Библиотека работает и ночью", "הספרייה פתוחה גם בלילה"),
            Phrase("Warm days before the rain", "Тёплые дни перед дождём", "ימים חמים לפני הגשם"),
            Phrase("School choir wins a prize", "Школьный хор получил приз", "מקהלת בית הספר זכתה בפרס"),
            Phrase("Bus line 7 gets a new stop", "У автобуса 7 новая остановка", "תחנה חדשה לקו 7"),
            Phrase("The zoo has a baby giraffe", "В зоопарке родился жирафёнок", "גור ג'ירפה נולד בגן החיות"),
        )
    }
}
