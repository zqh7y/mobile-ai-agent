package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Corner
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Layers
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.plain

/** A drawn map. Its small buttons have no words, and the map below them says nothing at all. */
internal class MapScene(world: World) : Scene(world) {
    private var zoom = 3
    private var query = ""

    override fun page() = Page(
        name = "map",
        title = say(TITLE),
        start = icon("map.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        body = listOf(
            field("map.search", WHERE, R.id.input_search, query) { query = it },
            Layers(
                // The drawing depends on the zoom, so it travels in the value.
                base = Thing("map.area", Kind.AREA, viewId = R.id.map_view, value = "$zoom"),
                corners = mapOf(
                    Corner.TOP_END to icon("map.layers", Icon.PHOTO, LAYERS, R.id.btn_layers),
                    Corner.BOTTOM_START to text(plain(scale()), size = TextSize.SMALL, viewId = R.id.map_scale),
                    Corner.BOTTOM_END to Stack(
                        listOf(
                            icon("map.zoom_in", Icon.PLUS, ZOOM_IN, R.id.btn_zoom_in, target = true) {
                                if (zoom < 6) zoom++
                            },
                            icon("map.zoom_out", Icon.MINUS, ZOOM_OUT, R.id.btn_zoom_out) { if (zoom > 1) zoom-- },
                            icon("map.here", Icon.PIN, HERE, R.id.btn_here) { zoom = 5 },
                        ),
                        key = "zoom",
                    ),
                ),
            ),
            text(
                CARS,
                facts.count(6),
                facts.price(2_400),
                facts.time(18, 30),
                size = TextSize.SMALL,
                viewId = R.id.text_info,
            ),
        ),
        bottom = button("map.pick", PICK, R.id.btn_pick_place, symbol = Icon.CHECK, wide = true),
    )

    private fun scale() = "${6_400 shr zoom} m"

    private companion object {
        val TITLE = Phrase("Where to?", "Куда едем?", "לאן?")
        val WHERE = Phrase("Search the map", "Поиск по карте", "חיפוש במפה")
        val LAYERS = Phrase("Kind of map", "Вид карты", "סוג המפה")
        val ZOOM_OUT = Phrase("Zoom out", "Отдалить", "הקטן")
        val HERE = Phrase("My location", "Моё местоположение", "המיקום שלי")
        val CARS =
            Phrase(
                "{0} cars nearby, from {1}, back at {2}",
                "Машин рядом: {0}, от {1}, назад в {2}",
                "{0} רכבים בסביבה, מ-{1}, חזרה ב-{2}",
            )
        val PICK = Phrase("Set this place", "Выбрать это место", "בחר במקום הזה")
        val ZOOM_IN = Phrase("Zoom in", "Приблизить", "הגדל")
            .near("Zoom in on the map", "Приблизить карту", "הגדל את המפה")
            .far("Closer", "Крупнее", "קרוב יותר")
            .opposite("Zoom out", "Отдалить", "הקטן")
    }
}
