package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize

/** A list of shelves, and every shelf is a list of its own that scrolls sideways. */
internal class ShelvesScene(world: World) : Scene(world) {
    private val kept = mutableSetOf<String>().apply { if (world.startsOpposite) add(TARGET) }

    override fun page() = Page(
        name = "shelves",
        title = say(TITLE),
        start = icon("nested.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        actions = listOf(icon("nested.search", Icon.SEARCH, Common.SEARCH, R.id.action_search)),
        body = listOf(Rows("shelves", List(SHELVES.size) { shelf(it) }, R.id.shelf_list, more = { shelf(it + 10) })),
    )

    private fun shelf(s: Int) = Stack(
        listOf(
            text(SHELVES[s % SHELVES.size], facts.day(-s.toLong()), size = TextSize.HEADING, viewId = R.id.shelf_title),
            Rows("shelf.$s", List(6) { book(s, it) }, R.id.shelf, across = true, more = { book(s, it + 20) }),
        ),
        key = "shelf.$s",
    )

    private fun book(s: Int, b: Int): Stack {
        val number = s * 5 + b
        val id = "nested.keep.$s.$b"
        return Stack(
            listOf(
                Picture(80, Icon.FILE),
                text(BOOKS[number % BOOKS.size], viewId = R.id.book_title),
                text(PRICE, facts.price(1_900 + 100 * number), facts.count(180 + number), size = TextSize.SMALL),
                toggle(
                    button(id, KEEP, R.id.btn_keep, loud = Loud.OUTLINED, symbol = Icon.PLUS, target = id == TARGET) {
                        if (!kept.remove(id)) kept += id
                    },
                    id in kept,
                ),
            ),
            key = "book.$s.$b",
            card = true,
            width = 164,
        )
    }

    private companion object {
        /** The second book on the second shelf: a finger has to look twice. */
        const val TARGET = "nested.keep.1.1"

        val TITLE = Phrase("Books", "Книги", "ספרים")
        val PRICE = Phrase("{0}, {1} pages", "{0}, {1} стр.", "{0}, {1} עמודים")
        val KEEP = Phrase("Add", "Добавить", "הוסף")
            .near("Add to my books", "Добавить в мои книги", "הוסף לספרים שלי")
            .far("Keep it", "Отложить", "שמור לי")
            .opposite("Remove", "Убрать", "הסר")
        val SHELVES = listOf(
            Phrase("New since {0}", "Новинки с {0}", "חדשים מאז {0}"),
            Phrase("Read again", "Перечитать", "לקרוא שוב"),
            Phrase("Short ones", "Короткие", "קצרים"),
            Phrase("For children", "Для детей", "לילדים"),
        )
        val BOOKS = listOf(
            Phrase("The long road", "Долгая дорога", "הדרך הארוכה"),
            Phrase("Winter bread", "Зимний хлеб", "לחם של חורף"),
            Phrase("Two rivers", "Две реки", "שני נהרות"),
            Phrase("A quiet house", "Тихий дом", "בית שקט"),
            Phrase("Salt and light", "Соль и свет", "מלח ואור"),
            Phrase("The last tram", "Последний трамвай", "החשמלית האחרונה"),
            Phrase("Grandma's garden", "Бабушкин сад", "הגינה של סבתא"),
            Phrase("Letters home", "Письма домой", "מכתבים הביתה"),
            Phrase("The paper boat", "Бумажный кораблик", "סירת הנייר"),
            Phrase("Blue hour", "Синий час", "השעה הכחולה"),
            Phrase("Seven keys", "Семь ключей", "שבעה מפתחות"),
        )
    }
}
