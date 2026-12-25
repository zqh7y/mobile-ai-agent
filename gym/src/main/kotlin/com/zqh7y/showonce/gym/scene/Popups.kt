package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.OverStyle
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words
import kotlin.random.Random

/** The things that pop up in every app and that nobody asked for. */
internal class Popups(private val world: World, dice: Random) {
    private class Popup(val title: Phrase, val text: Phrase, val yes: Phrase, val no: Phrase)

    private val popup = ALL.random(dice)
    private val style = listOf(OverStyle.DIALOG, OverStyle.CARD, OverStyle.SHEET).random(dice)

    fun over(close: () -> Unit) = Over(
        KEY,
        style,
        listOf(
            Words(world.say(popup.title), TextSize.HEADING, R.id.popup_title),
            Words(world.say(popup.text), viewId = R.id.popup_text),
            Stack(
                listOf(
                    button("popup.no", popup.no, R.id.btn_negative, Loud.QUIET, Icon.CLOSE, close),
                    button("popup.yes", popup.yes, R.id.btn_positive, Loud.FILLED, Icon.CHECK, close),
                ),
                across = true,
            ),
        ),
    )

    private fun button(id: String, phrase: Phrase, viewId: Int, loud: Loud, symbol: Icon, press: () -> Unit) =
        Thing(
            id,
            Kind.BUTTON,
            world.say(phrase),
            symbol = symbol,
            viewId = viewId,
            loud = loud,
            grow = true,
            press = press,
        )

    companion object {
        const val KEY = "popup"

        private val ALL = listOf(
            Popup(
                Phrase("Do you like this app?", "Нравится приложение?", "אהבת את האפליקציה?"),
                Phrase("Tell others what you think.", "Расскажите другим, что вы думаете.", "ספר לאחרים מה דעתך."),
                Phrase("Rate it", "Оценить", "דרג"),
                Phrase("Maybe later", "Может быть, позже", "אולי אחר כך"),
            ),
            Popup(
                Phrase("Cookies", "Файлы cookie", "קובצי Cookie"),
                Phrase(
                    "We use cookies to make this better.",
                    "Мы используем cookie, чтобы стать лучше.",
                    "אנחנו משתמשים ב-Cookie כדי להשתפר.",
                ),
                Phrase("Accept all", "Принять все", "אשר הכול"),
                Phrase("Only what is needed", "Только необходимые", "רק ההכרחיים"),
            ),
            Popup(
                Phrase("What's new", "Что нового", "מה חדש"),
                Phrase(
                    "Faster search and a new home page.",
                    "Быстрый поиск и новая главная страница.",
                    "חיפוש מהיר ועמוד בית חדש.",
                ),
                Phrase("Show me", "Показать", "הראה לי"),
                Phrase("Got it", "Понятно", "הבנתי"),
            ),
            Popup(
                Phrase("Stay up to date", "Будьте в курсе", "הישאר מעודכן"),
                Phrase("Shall we tell you about news?", "Сообщать вам о новостях?", "לעדכן אותך בחדשות?"),
                Phrase("Turn on notifications", "Включить уведомления", "הפעל התראות"),
                Phrase("Not now", "Не сейчас", "לא עכשיו"),
            ),
        )
    }
}
