package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing

/**
 * A player with nothing but signs. When [named] is true, the important ones have a description. Otherwise the app
 * forgot all of them, and the target is a heart that nobody can hear: the weakest mark there is.
 */
internal class PlayerScene(world: World, private val named: Boolean) : Scene(world) {
    /** Without a name there are no opposite words. Then the heart starts pressed, and the app tells that much. */
    override val own = if (named) emptySet() else setOf(Change.OPPOSITE_WORDING)

    private var playing = named && world.startsOpposite
    private var liked = !named && world.startsOpposite

    override fun page() = Page(
        name = "player",
        title = say(TITLE),
        start = sign("back", Icon.BACK, Common.BACK, R.id.toolbar_back),
        body = listOf(
            Picture(200, Icon.SOUND),
            text(EPISODE, facts.count(31), size = TextSize.HEADING, viewId = R.id.episode_title),
            text(LENGTH, facts.time(0, 42), facts.day(-2), size = TextSize.SMALL, viewId = R.id.episode_info),
            across(
                sign("previous", Icon.SKIP_BACK, PREVIOUS, R.id.btn_previous),
                toggle(play(), playing),
                sign("next", Icon.SKIP_NEXT, NEXT, R.id.btn_next),
                key = "play",
            ),
            across(
                heart(),
                sign("share", Icon.SHARE, SHARE, R.id.btn_share),
                // Not even the friendlier version of this app tells what these two are.
                icon("icons.delete", Icon.TRASH, null, R.id.btn_delete),
                icon("icons.timer", Icon.CLOCK, null, R.id.btn_timer),
                sign("settings", Icon.GEAR, Common.SETTINGS, R.id.btn_settings),
                key = "more",
            ),
            text(PLUS, facts.price(1_190), size = TextSize.SMALL),
        ),
    )

    private fun sign(key: String, icon: Icon, phrase: Phrase, viewId: Int): Thing {
        val title = say(phrase)
        return icon("icons.$key", icon, phrase.takeIf { named }, viewId) { world.open(title) }
    }

    private fun play() = icon(
        "icons.play",
        if (playing) Icon.PAUSE else Icon.PLAY,
        PLAY.takeIf {
            named
        },
        R.id.btn_play,
        target = named,
    ) {
        playing = !playing
    }.copy(symbol = Icon.PLAY, tall = 64)

    private fun heart(): Thing {
        val icon = if (liked) Icon.BROKEN else Icon.HEART
        val thing = icon("icons.like", icon, null, R.id.btn_like, target = !named) { liked = !liked }
        return toggle(thing, liked).let { if (liked) it.copy(description = say(UNLIKE)) else it }
    }

    private companion object {
        val TITLE = Phrase("Podcast", "Подкаст", "פודקאסט")
        val EPISODE = Phrase("Episode {0}: Rivers", "Выпуск {0}: Реки", "פרק {0}: נהרות")
        val LENGTH = Phrase("{0}, {1}", "{0}, {1}", "{0}, {1}")
        val PREVIOUS = Phrase("Previous episode", "Предыдущий выпуск", "הפרק הקודם")
        val NEXT = Phrase("Next episode", "Следующий выпуск", "הפרק הבא")
        val SHARE = Phrase("Share", "Поделиться", "שתף")
        val UNLIKE = Phrase("Remove from favourites", "Убрать из избранного", "הסר מהמועדפים")
        val PLUS = Phrase("Without ads for {0} a month", "Без рекламы за {0} в месяц", "בלי פרסומות ב-{0} לחודש")
        val PLAY = Phrase("Play", "Слушать", "נגן")
            .near("Play episode", "Слушать выпуск", "נגן פרק")
            .far("Listen", "Воспроизвести", "השמע")
            .opposite("Pause", "Пауза", "השהה")
    }
}
