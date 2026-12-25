package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.OverStyle
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words

/** A short message lies on the save button for a few seconds, at the start and after every save. */
internal class NoteScene(world: World) : Scene(world) {
    private var title = ""
    private var body = ""
    private var message: Phrase? = OFFLINE
    private var shownTimes = 0

    init {
        hideLater()
    }

    override fun page() = Page(
        name = "note",
        title = say(TITLE),
        start = backArrow("snackbar.back") { world.open(say(NOTES)) },
        actions = listOf(icon("snackbar.delete", Icon.TRASH, DELETE, R.id.action_delete)),
        body = listOf(
            field("snackbar.title", HEADING, R.id.input_title, title) { title = it },
            field("snackbar.text", TEXT, R.id.input_text, body) { body = it }.copy(tall = 120),
            text(INFO, facts.count(26), facts.day(-1), size = TextSize.SMALL, viewId = R.id.text_info),
            text(SPACE, facts.price(290), size = TextSize.SMALL),
        ),
        bottom = button("snackbar.save", SAVE, R.id.btn_save, symbol = Icon.CHECK, wide = true, target = true) {
            message = SAVED
            hideLater()
        },
        overs = listOfNotNull(message?.let { bar(it) }),
    )

    private fun bar(phrase: Phrase) = Over(
        "message",
        OverStyle.MESSAGE,
        listOf(
            Stack(
                listOf(
                    Words(say(phrase), viewId = R.id.message_bar, grow = true),
                    Thing(
                        "snackbar.ok",
                        Kind.BUTTON,
                        say(GOT_IT),
                        viewId = R.id.message_action,
                        loud = Loud.QUIET,
                        symbol = Icon.CHECK,
                    ) { message = null },
                ),
                across = true,
            ),
        ),
    )

    private fun hideLater() {
        val mine = ++shownTimes
        world.later(4_000) {
            // A newer message has its own four seconds.
            if (mine == shownTimes) message = null
            world.refresh()
        }
    }

    private companion object {
        val TITLE = Phrase("Edit note", "Изменить заметку", "עריכת פתק")
        val NOTES = Phrase("Notes", "Заметки", "פתקים")
        val DELETE = Phrase("Delete", "Удалить", "מחק")
        val HEADING = Phrase("Heading", "Заголовок", "כותרת")
        val TEXT = Phrase("Text", "Текст", "טקסט")
        val INFO = Phrase("{0} words, changed on {1}", "Слов: {0}, изменено {1}", "{0} מילים, שונה ב-{1}")
        val SPACE = Phrase("More space for {0} a month", "Больше места за {0} в месяц", "עוד מקום ב-{0} לחודש")
        val OFFLINE =
            Phrase(
                "You are offline. Notes stay on this phone.",
                "Нет сети. Заметки остаются на телефоне.",
                "אין רשת. הפתקים נשארים בטלפון.",
            )
        val SAVED = Phrase("Note saved", "Заметка сохранена", "הפתק נשמר")
        val GOT_IT = Phrase("OK", "ОК", "אוקיי")
        val SAVE = Phrase("Save", "Сохранить", "שמור")
            .near("Save note", "Сохранить заметку", "שמור פתק")
            .far("Done", "Готово", "סיום")
            .opposite("Don't save", "Не сохранять", "אל תשמור")
    }
}
