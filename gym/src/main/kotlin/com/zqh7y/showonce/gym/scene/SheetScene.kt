package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.OverStyle
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize

/** A photo. "Share" opens a sheet at the bottom with more to choose from. */
internal class SheetScene(world: World) : Scene(world) {
    private var open = false
    private var liked = false
    private var note: Phrase? = null

    override fun page() = Page(
        name = if (open) "share" else "photo",
        place = "photo",
        title = say(TITLE),
        start = backArrow("sheet.back") { world.open(say(TITLE)) },
        actions = listOf(icon("sheet.more", Icon.MORE, Common.MORE, R.id.action_more)),
        body = listOf(
            Picture(220, Icon.PHOTO, say(PICTURE)),
            text(CAPTION, facts.day(-4), size = TextSize.HEADING, viewId = R.id.photo_caption),
            text(LIKES, facts.count(48), size = TextSize.SMALL, viewId = R.id.photo_likes),
            across(
                toggle(icon("sheet.like", Icon.HEART, LIKE, R.id.btn_like) { liked = !liked }, liked),
                icon("sheet.comment", Icon.CHAT, Common.COMMENT, R.id.btn_comment),
                button("sheet.open", SHARE, R.id.btn_share, symbol = Icon.SHARE, grow = true, target = !open) {
                    open = true
                },
            ),
            text(PRINT, facts.price(1_250), size = TextSize.SMALL),
        ),
        overs = listOfNotNull(sheet().takeIf { open }, note?.let { message(it) }),
    )

    override fun back(): Boolean = open.also { open = false }

    private fun sheet() = Over(
        "sheet",
        OverStyle.SHEET,
        listOf(
            text(HOW, size = TextSize.HEADING),
            row("sheet.copy", say(COPY), R.id.share_row, Icon.FILE) { close(COPIED) }.copy(target = true),
            row("sheet.friend", say(FRIEND), R.id.share_row, Icon.PERSON) { close(SENT) },
            row("sheet.save", say(SAVE), R.id.share_row, Icon.DOWNLOAD) { close(SAVED) },
            row("sheet.cancel", say(Common.CANCEL), R.id.share_row, Icon.CLOSE) { open = false },
        ),
    )

    private fun message(phrase: Phrase) = Over(
        "note",
        OverStyle.MESSAGE,
        listOf(text(phrase, viewId = R.id.message_bar)),
    )

    private fun close(said: Phrase) {
        open = false
        note = said
        world.later(2_500) {
            note = null
            world.refresh()
        }
    }

    private companion object {
        val TITLE = Phrase("Photo", "Фото", "תמונה")
        val PICTURE = Phrase("A lake in the evening", "Озеро вечером", "אגם בערב")
        val CAPTION = Phrase("At the lake, {0}", "На озере, {0}", "באגם, {0}")
        val LIKES = Phrase("{0} people like this", "Нравится: {0}", "{0} אנשים אהבו")
        val PRINT = Phrase("Print it for {0}", "Напечатать за {0}", "הדפס ב-{0}")
        val LIKE = Phrase("Like", "Нравится", "אהבתי").opposite("Unlike", "Больше не нравится", "ביטול אהבתי")
        val HOW = Phrase("Share the photo", "Поделиться фотографией", "שיתוף התמונה")
        val FRIEND = Phrase("Send to a friend", "Отправить другу", "שלח לחבר")
        val SAVE = Phrase("Save to phone", "Сохранить на телефон", "שמור בטלפון")
        val COPY = Phrase("Copy link", "Скопировать ссылку", "העתק קישור")
        val COPIED = Phrase("Link copied", "Ссылка скопирована", "הקישור הועתק")
        val SENT = Phrase("Photo sent", "Фото отправлено", "התמונה נשלחה")
        val SAVED = Phrase("Photo saved", "Фото сохранено", "התמונה נשמרה")
        val SHARE = Phrase("Share", "Поделиться", "שתף")
            .near("Share photo", "Поделиться фото", "שתף תמונה")
            .far("Send to others", "Отправить другим", "שלח לאחרים")
            .opposite("Stop sharing", "Закрыть доступ", "הפסק שיתוף")
    }
}
