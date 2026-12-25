package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize

/** One real download button between advertisements that try to look like it. One of them even says the same. */
internal class AdsScene(world: World) : Scene(world) {
    private var loaded = world.startsOpposite

    override fun page() = Page(
        name = "download",
        title = say(TITLE),
        start = icon("ads.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        body = listOf(
            ad("ads.top", BIG_PRIZE, OPEN),
            text(HEADING, size = TextSize.HEADING, viewId = R.id.page_heading),
            text(INFO, facts.count(1_300), facts.day(-12), size = TextSize.SMALL, viewId = R.id.text_info),
            toggle(download(), loaded),
            ad("ads.middle", FASTER, SAME),
            text(ABOUT),
            ad("ads.bottom", CHEAP, NOW),
        ),
    )

    private fun ad(id: String, words: Phrase, button: Phrase): Part = card(
        across(text(LABEL, size = TextSize.SMALL, grow = true), icon("$id.close", Icon.CLOSE, null, R.id.ad_close)),
        across(
            Picture(40, Icon.STAR, width = 40),
            text(words, facts.price(290), grow = true),
            button("$id.button", button, R.id.ad_button, symbol = Icon.DOWNLOAD),
        ),
        key = id,
    )

    private fun download() =
        button("ads.download", DOWNLOAD, R.id.btn_download, symbol = Icon.DOWNLOAD, wide = true, target = true) {
            loaded = !loaded
        }

    private companion object {
        val TITLE = Phrase("Free manuals", "Бесплатные инструкции", "מדריכים חינם")
        val HEADING =
            Phrase("Washing machine WM-7, manual", "Стиральная машина WM-7, инструкция", "מכונת כביסה WM-7, מדריך")
        val INFO = Phrase("{0} downloads, added on {1}", "Загрузок: {0}, добавлено {1}", "{0} הורדות, נוסף ב-{1}")
        val ABOUT =
            Phrase("PDF, 32 pages, with pictures.", "PDF, 32 страницы, с картинками.", "PDF, 32 עמודים, עם תמונות.")
        val LABEL = Phrase("Ad", "Реклама", "מודעה")
        val BIG_PRIZE = Phrase("You have won!", "Вы выиграли!", "זכית!")
        val FASTER = Phrase("Make your phone faster", "Ускорьте телефон", "הטלפון יהיה מהיר יותר")
        val CHEAP = Phrase("Only today: {0}", "Только сегодня: {0}", "רק היום: {0}")
        val OPEN = Phrase("Open", "Открыть", "פתח")
        val SAME = Phrase("Download", "Скачать", "הורד")
        val NOW = Phrase("Download now", "Скачать сейчас", "הורד עכשיו")
        val DOWNLOAD = Phrase("Download", "Скачать", "הורד")
            .near("Download manual", "Скачать инструкцию", "הורד את המדריך")
            .far("Get the file", "Получить файл", "קבל את הקובץ")
            .opposite("Delete download", "Удалить загрузку", "מחק את ההורדה")
    }
}
