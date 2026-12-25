package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing

/** A sign-up form with a password. */
internal class FormScene(world: World) : Scene(world) {
    private val typed = mutableMapOf<String, String>()
    private var agreed = false
    private var sent = false

    override fun page(): Page = if (sent) welcome() else form()

    override fun back(): Boolean = sent.also { sent = false }

    private fun form() = Page(
        name = "form",
        title = say(TITLE),
        start = icon("form.close", Icon.CLOSE, Common.CLOSE, R.id.toolbar_back),
        body = listOf(
            text(STEP, facts.count(1), size = TextSize.SMALL, viewId = R.id.form_step),
            input("form.name", Common.NAME, R.id.input_name),
            input("form.email", Common.EMAIL, R.id.input_email),
            input("form.phone", Common.PHONE, R.id.input_phone),
            input("form.password", Common.PASSWORD, R.id.input_password, password = true),
            Thing("form.agree", Kind.CHECK, say(AGREE), viewId = R.id.check_terms, on = agreed) { agreed = !agreed },
            button("form.submit", CONTINUE, R.id.btn_continue, symbol = Icon.NEXT, wide = true, target = true) {
                sent = true
            },
            text(OFFER, facts.day(6), facts.price(490), size = TextSize.SMALL),
            link("form.login", LOGIN, R.id.link_login),
        ),
    )

    private fun input(id: String, hint: Phrase, viewId: Int, password: Boolean = false) =
        field(id, hint, viewId, typed[id].orEmpty(), password = password) { typed[id] = it }

    private fun welcome() = Page(
        name = "welcome",
        title = say(WELCOME),
        start = backArrow("welcome.back") { sent = false },
        body = listOf(
            text(CHECK_MAIL, viewId = R.id.text_info),
            button("welcome.start", START, R.id.btn_start, wide = true, target = true),
        ),
    )

    private companion object {
        val TITLE = Phrase("New account", "Новый аккаунт", "חשבון חדש")
        val STEP = Phrase("Step {0} of 3", "Шаг {0} из 3", "שלב {0} מתוך 3")
        val AGREE = Phrase("I agree to the rules", "Я согласен с правилами", "אני מסכים לכללים")
        val OFFER =
            Phrase(
                "Free until {0}, then {1} a month",
                "Бесплатно до {0}, потом {1} в месяц",
                "חינם עד {0}, אחר כך {1} לחודש",
            )
        val LOGIN = Phrase("I already have an account", "У меня уже есть аккаунт", "כבר יש לי חשבון")
        val WELCOME = Phrase("Welcome", "Добро пожаловать", "ברוך הבא")
        val CHECK_MAIL = Phrase("We sent you an e-mail.", "Мы отправили вам письмо.", "שלחנו לך מייל.")
        val START = Phrase("Start", "Начать", "התחל")
        val CONTINUE = Phrase("Continue", "Продолжить", "המשך")
            .near("Continue to step 2", "Продолжить регистрацию", "המשך בהרשמה")
            .far("Next step", "Следующий шаг", "לשלב הבא")
            .opposite("Cancel", "Отмена", "ביטול")
    }
}
