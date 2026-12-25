package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.TextSize

/** The button is grey for the first seconds, like on pages that want to be read. */
internal class RulesScene(world: World) : Scene(world) {
    /** It is grey at first anyway. With this change it stays so for longer than anybody is used to. */
    override val own = setOf(Change.DISABLED_FIRST)

    private var ready = false

    init {
        world.later(if (has(Change.DISABLED_FIRST)) LONG_WAIT else WAIT) {
            ready = true
            world.refresh()
        }
    }

    override fun page() = Page(
        name = "rules",
        title = say(TITLE),
        start = icon("disabled.close", Icon.CLOSE, Common.CLOSE, R.id.toolbar_back),
        body = listOf(
            text(STEP, facts.count(2), size = TextSize.SMALL, viewId = R.id.form_step),
            text(HEADING, size = TextSize.HEADING, viewId = R.id.page_heading),
            text(RULE_1),
            text(RULE_2, facts.time(22, 0)),
            text(RULE_3, facts.price(5_000)),
            text(VALID, facts.day(-30), size = TextSize.SMALL),
        ),
        bottom = across(
            button("disabled.later", LATER, R.id.btn_later, loud = Loud.QUIET, symbol = Icon.CLOCK, grow = true),
            button("disabled.next", NEXT, R.id.btn_next_step, symbol = Icon.NEXT, grow = true, target = true)
                .copy(enabled = ready),
        ),
    )

    private companion object {
        const val WAIT = 2_500L
        const val LONG_WAIT = 6_000L

        val TITLE = Phrase("House rules", "Правила дома", "כללי הבית")
        val STEP = Phrase("Page {0} of 4", "Страница {0} из 4", "עמוד {0} מתוך 4")
        val HEADING = Phrase("Please read this first", "Сначала прочтите это", "קרא את זה קודם")
        val RULE_1 = Phrase("Take off your shoes at the door.", "Снимайте обувь у двери.", "חולצים נעליים ליד הדלת.")
        val RULE_2 = Phrase("Please be quiet after {0}.", "После {0}, пожалуйста, тише.", "נא לשמור על שקט אחרי {0}.")
        val RULE_3 = Phrase("A lost key costs {0}.", "Потерянный ключ стоит {0}.", "מפתח אבוד עולה {0}.")
        val VALID = Phrase("Valid since {0}", "Действует с {0}", "בתוקף מ-{0}")
        val LATER = Phrase("Later", "Позже", "אחר כך")
        val NEXT = Phrase("Next", "Далее", "הבא")
            .near("Next page", "Далее: страница 3", "לעמוד הבא")
            .far("Continue", "Продолжить", "המשך")
            .opposite("Back", "Назад", "חזור")
    }
}
