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
import com.zqh7y.showonce.gym.page.plain

/** Posts without an end. Every post has the same four buttons, only the name next to them tells them apart. */
internal class FeedScene(world: World) : Scene(world) {
    private var count = PORTION
    private val followed = mutableSetOf<Int>().apply { if (world.startsOpposite) add(TARGET) }
    private val liked = mutableSetOf<Int>()

    override fun page() = Page(
        name = "feed",
        title = say(TITLE),
        actions = listOf(
            icon("feed.search", Icon.SEARCH, Common.SEARCH, R.id.action_search),
            icon("feed.bell", Icon.BELL, Common.NOTIFICATIONS, R.id.action_notifications),
        ),
        body = listOf(
            Rows("feed", List(count) { post(it) }, R.id.feed_list, onEnd = { grow() }, more = { post(it + FAR_AWAY) }),
        ),
        bottom = homeBar("feed"),
    )

    /** Loads the next posts. There is an end after all, so that a run that scrolls for ever is caught. */
    private fun grow() {
        if (count >= MOST) return
        count += PORTION
        world.refresh()
    }

    private fun post(i: Int) = Stack(
        listOf(
            across(
                Picture(40, Icon.PERSON, width = 40),
                Stack(
                    listOf(
                        text(AUTHORS[i % AUTHORS.size], size = TextSize.HEADING, viewId = R.id.post_author),
                        text(plain(facts.day(-(i / 3).toLong())), size = TextSize.SMALL),
                    ),
                    grow = true,
                ),
                toggle(follow(i), i in followed),
            ),
            text(POSTS[i % POSTS.size], facts.price(400 + 150 * i), viewId = R.id.post_text),
            Picture(110, Icon.PHOTO),
            across(
                toggle(icon("feed.like.$i", Icon.HEART, LIKE, R.id.btn_like) { liked.flip(i) }, i in liked),
                text(LIKES, facts.count(30 + 7 * i), size = TextSize.SMALL, viewId = R.id.post_likes, grow = true),
                icon("feed.comment.$i", Icon.CHAT, Common.COMMENT, R.id.btn_comment),
                icon("feed.share.$i", Icon.SHARE, SHARE, R.id.btn_share),
            ),
        ),
        key = "post.$i",
        card = true,
        viewId = R.id.post_card,
    )

    private fun follow(i: Int) = button(
        "feed.follow.$i",
        FOLLOW,
        R.id.btn_follow,
        loud = Loud.OUTLINED,
        symbol = Icon.PLUS,
        target = i == TARGET,
    ) { followed.flip(i) }

    private fun MutableSet<Int>.flip(i: Int) {
        if (!remove(i)) add(i)
    }

    private companion object {
        const val PORTION = 12
        const val MOST = 240
        const val TARGET = 1
        const val FAR_AWAY = 1_000

        val TITLE = Phrase("For you", "Для вас", "בשבילך")
        val LIKES = Phrase("{0} likes", "Нравится: {0}", "{0} אהבו")
        val LIKE = Phrase("Like", "Нравится", "אהבתי").opposite("Unlike", "Больше не нравится", "ביטול אהבתי")
        val SHARE = Phrase("Share", "Поделиться", "שתף")
        val FOLLOW = Phrase("Follow", "Подписаться", "עקוב")
            .near("Follow author", "Подписаться на автора", "עקוב אחרי הכותב")
            .far("Keep me posted", "Следить за новостями", "עדכן אותי")
            .opposite("Unfollow", "Отписаться", "הפסק לעקוב")
        val AUTHORS = listOf(
            Phrase("City Walks", "Прогулки по городу", "טיולים בעיר"),
            Phrase("Nina Cooks", "Нина готовит", "נינה מבשלת"),
            Phrase("Daily Cat", "Кот дня", "החתול היומי"),
            Phrase("Old Maps", "Старые карты", "מפות ישנות"),
            Phrase("Bike Club", "Велоклуб", "מועדון אופניים"),
            Phrase("Night Sky", "Ночное небо", "שמי הלילה"),
            Phrase("Small Garden", "Маленький сад", "גינה קטנה"),
            Phrase("Chess Hour", "Час шахмат", "שעת שחמט"),
            Phrase("Blue Notes", "Голубые ноты", "תווים כחולים"),
        )
        val POSTS = listOf(
            Phrase("We found a quiet street with a view.", "Мы нашли тихую улицу с видом.", "מצאנו רחוב שקט עם נוף."),
            Phrase("Soup for four people for {0}.", "Суп на четверых за {0}.", "מרק לארבעה ב-{0}."),
            Phrase("He slept all day again.", "Он опять спал весь день.", "הוא שוב ישן כל היום."),
            Phrase("This one is 200 years old.", "Этой уже 200 лет.", "זו כבר בת 200 שנה."),
            Phrase(
                "Tour on Sunday, {0} a person.",
                "Поездка в воскресенье, {0} с человека.",
                "רכיבה ביום ראשון, {0} לאדם.",
            ),
            Phrase("Look up tonight.", "Посмотрите сегодня на небо.", "תסתכלו הלילה למעלה."),
            Phrase("The first tomatoes are here.", "Вот и первые помидоры.", "העגבניות הראשונות כאן."),
        )
    }
}
