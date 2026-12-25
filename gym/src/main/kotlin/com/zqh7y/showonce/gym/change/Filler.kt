package com.zqh7y.showonce.gym.change

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.scene.World
import kotlin.random.Random

/** Things that updates put on a page and that have nothing to do with the task. */
internal class Filler(private val world: World) {
    private val screen = world.request.screen

    /** A card with a heading and two lines of text. */
    fun card(i: Int): Part = Stack(
        listOf(
            Words(world.say(TIPS[i % TIPS.size]), TextSize.HEADING, R.id.tip_title),
            Words(world.say(TEXTS[i % TEXTS.size]), viewId = R.id.tip_text),
        ),
        key = "tip.$i",
        card = true,
    )

    fun line(i: Int): Part = Words(world.say(TEXTS[i % TEXTS.size]), viewId = R.id.tip_text)

    /** A new line at the top of a page. It can be pressed. */
    fun notice(dice: Random): Part {
        val say = world.say(NOTICES.random(dice))
        return Thing("$screen.notice", Kind.ROW, say, icon = Icon.BELL, viewId = R.id.notice_row) { world.open(say) }
    }

    /** One more button in a dialog. */
    fun button(): Part {
        val say = world.say(LEARN_MORE)
        return Thing(
            "$screen.more_info",
            Kind.BUTTON,
            say,
            viewId = R.id.btn_more_info,
            loud = Loud.OUTLINED,
            wide = true,
        ) {
            world.open(say)
        }
    }

    fun field(typed: String, type: (String) -> Unit): Part =
        Thing("$screen.notes", Kind.FIELD, world.say(NOTES), viewId = R.id.input_notes, value = typed, type = type)

    /** The names of the two tabs: the first has nothing useful, the second has everything. */
    fun tabName(i: Int) = world.say(if (i == 0) TIPS_TAB else MAIN_TAB)

    private companion object {
        val LEARN_MORE = Phrase("Learn more", "Подробнее", "מידע נוסף")
        val NOTES = Phrase("Notes", "Заметки", "הערות")
        val TIPS_TAB = Phrase("Tips", "Советы", "טיפים")
        val MAIN_TAB = Phrase("Overview", "Обзор", "סקירה")
        val NOTICES = listOf(
            Phrase("New: invite a friend", "Новое: пригласите друга", "חדש: הזמן חבר"),
            Phrase("See what changed this week", "Что изменилось за неделю", "מה השתנה השבוע"),
            Phrase("Your profile is nearly complete", "Профиль почти заполнен", "הפרופיל כמעט מלא"),
        )
        val TIPS = listOf(
            Phrase("Good to know", "Полезно знать", "כדאי לדעת"),
            Phrase("Did you know?", "А вы знали?", "הידעת?"),
            Phrase("A tip for today", "Совет дня", "טיפ להיום"),
            Phrase("From our team", "От нашей команды", "מהצוות שלנו"),
            Phrase("For beginners", "Для начинающих", "למתחילים"),
        )
        val TEXTS = listOf(
            Phrase(
                "You can change the size of the letters in the phone settings at any time.",
                "Размер букв можно в любой момент изменить в настройках телефона.",
                "אפשר לשנות את גודל האותיות בהגדרות הטלפון בכל רגע.",
            ),
            Phrase(
                "Everything you see here is also kept when the phone is switched off.",
                "Всё, что вы здесь видите, сохранится и после выключения телефона.",
                "כל מה שרואים כאן נשמר גם כשהטלפון כבוי.",
            ),
            Phrase(
                "We worked on many small things to make the pages open sooner.",
                "Мы улучшили много мелочей, чтобы страницы открывались быстрее.",
                "שיפרנו הרבה דברים קטנים כדי שהעמודים ייפתחו מהר יותר.",
            ),
            Phrase(
                "Older phones may need a little more time after an update.",
                "Старым телефонам после обновления может понадобиться больше времени.",
                "טלפונים ישנים עשויים להזדקק לקצת יותר זמן אחרי עדכון.",
            ),
            Phrase(
                "Write to us if a word on these pages is hard to understand.",
                "Напишите нам, если какое-то слово здесь непонятно.",
                "כתבו לנו אם מילה כלשהי בעמודים האלה לא ברורה.",
            ),
            Phrase(
                "These pages also work without a mouse and with large letters.",
                "Эти страницы работают и без мыши, и с крупными буквами.",
                "העמודים האלה עובדים גם בלי עכבר ועם אותיות גדולות.",
            ),
            Phrase(
                "The oldest entries are removed after twelve months.",
                "Самые старые записи удаляются через двенадцать месяцев.",
                "הרשומות הישנות ביותר נמחקות אחרי שנים עשר חודשים.",
            ),
        )
    }
}
