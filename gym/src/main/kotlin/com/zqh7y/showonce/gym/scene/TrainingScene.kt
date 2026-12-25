package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize

/** A page that needs time to load. The waiting itself is done by the stage, because other changes need it too. */
internal class TrainingScene(world: World) : Scene(world) {
    private var running = world.startsOpposite

    override fun page() = Page(
        name = "training",
        title = say(TITLE),
        start = icon("training.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        actions = listOf(icon("training.settings", Icon.GEAR, Common.SETTINGS, R.id.action_settings)),
        body = listOf(
            Picture(120, Icon.SUN),
            text(DAY, facts.count(8), facts.day(), size = TextSize.HEADING, viewId = R.id.training_day),
            toggle(start(), running),
            card(text(WARM_UP), text(SQUATS, facts.count(15)), text(PLANK, facts.count(45)), text(STRETCH)),
            row("training.plan", say(PLAN), R.id.row_plan, Icon.CALENDAR),
            row("training.coach", say(COACH, facts.price(2_900)), R.id.row_coach, Icon.PERSON),
        ),
        bottom = homeBar("training"),
    )

    private fun start() =
        button("training.start", START, R.id.btn_training, symbol = Icon.PLAY, wide = true, target = true) {
            running = !running
        }

    private companion object {
        val TITLE = Phrase("Training", "Тренировка", "אימון")
        val DAY = Phrase("Day {0}, {1}", "День {0}, {1}", "יום {0}, {1}")
        val WARM_UP = Phrase("Warm up", "Разминка", "חימום")
        val SQUATS = Phrase("Squats, {0} times", "Приседания, {0} раз", "סקוואטים, {0} פעמים")
        val PLANK = Phrase("Plank, {0} seconds", "Планка, {0} секунд", "פלאנק, {0} שניות")
        val STRETCH = Phrase("Stretching", "Растяжка", "מתיחות")
        val PLAN = Phrase("My plan", "Мой план", "התוכנית שלי")
        val COACH = Phrase("Ask a coach, {0}", "Спросить тренера, {0}", "שאל מאמן, {0}")
        val START = Phrase("Start training", "Начать тренировку", "התחל אימון")
            .near("Start today's training", "Начать сегодняшнюю тренировку", "התחל את האימון של היום")
            .far("Let's go", "Поехали", "יוצאים לדרך")
            .opposite("End training", "Закончить тренировку", "סיים אימון")
    }
}
