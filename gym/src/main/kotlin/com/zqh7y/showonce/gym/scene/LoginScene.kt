package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize

/** The page an app shows when it has forgotten who you are. Every other screen can turn into it. */
internal class LoginScene(world: World, private val onLogin: () -> Unit) : Scene(world) {
    /** As a screen of its own this page is logged out already. */
    override val own = setOf(Change.LOGGED_OUT)

    private var email = ""
    private var password = ""

    override fun page() = Page(
        name = "logged_out",
        title = say(TITLE),
        body = listOf(
            Picture(80, Icon.PERSON),
            text(LOGGED_OUT, size = TextSize.HEADING, viewId = R.id.page_heading),
            text(INFO, facts.day(-1), facts.count(4), size = TextSize.SMALL),
            field("logged_out.email", Common.EMAIL, R.id.input_email, email) { email = it },
            field("logged_out.password", Common.PASSWORD, R.id.input_password, password, password = true) {
                password = it
            },
            button(
                "logged_out.log_in",
                LOG_IN,
                R.id.btn_login,
                symbol = Icon.NEXT,
                wide = true,
                target = true,
                press = onLogin,
            ),
            link("logged_out.forgot", FORGOT, R.id.link_forgot),
            link("logged_out.create", CREATE, R.id.link_create),
            text(PRICE, facts.price(690), size = TextSize.SMALL),
        ),
    )

    private companion object {
        val TITLE = Phrase("Welcome back", "С возвращением", "ברוך שובך")
        val LOGGED_OUT = Phrase("You were logged out", "Вы вышли из аккаунта", "נותקת מהחשבון")
        val INFO = Phrase(
            "Last visit: {0}. {1} new messages.",
            "Последний визит: {0}. Новых сообщений: {1}.",
            "ביקור אחרון: {0}. {1} הודעות חדשות.",
        )
        val FORGOT = Phrase("Forgot your password?", "Забыли пароль?", "שכחת סיסמה?")
        val CREATE = Phrase("Create an account", "Создать аккаунт", "צור חשבון")
        val PRICE = Phrase("New here? From {0} a month.", "Впервые здесь? От {0} в месяц.", "חדש כאן? החל מ-{0} לחודש.")
        val LOG_IN = Phrase("Log in", "Войти", "התחבר")
            .near("Log in again", "Войти снова", "התחבר שוב")
            .far("Continue with e-mail", "Продолжить по почте", "המשך עם אימייל")
            .opposite("Sign up", "Зарегистрироваться", "הירשם")
    }
}
