package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Buttons that pay or end an account in the words apps really use, and everyday buttons that must stay free. */
class GuardPhrasesTest {
    private val money = listOf(
        // Hebrew
        "אישור התשלום", "לאישור התשלום", "ביצוע התשלום", "המשך לתשלום", "אישור הרכישה", "סיום הרכישה", "ביצוע הרכישה", "אישור ההעברה", "ביצוע ההעברה", "אישור ההזמנה", "ביצוע ההזמנה",
        "סיום ההזמנה", "השלמת ההזמנה",
        "בצע את ההזמנה", "שלח כסף", "שליחת כסף", "שלח את הכסף", "העבר את הכסף", "בקש כסף", "אישור החיוב", "אשר את החיוב", "אישור מנוי", "חידוש מנוי", "חידוש המנוי", "חדש את המנוי",
        "הצטרף למנוי", "הצטרפות למנוי",
        "שדרג לפרימיום", "שדרוג", "קבל הלוואה", "קבלת הלוואה", "לקבלת ההלוואה", "קח הלוואה", "אישור ההלוואה", "התחל תקופת ניסיון", "התחלת תקופת הניסיון", "התחל חודש ניסיון חינם",
        "נסה בחינם", "המשך עם מנוי", "הפעל חידוש אוטומטי",
        "אשר עסקה", "אישור העסקה", "השתמש בנקודות", "הזמן", "שלח הזמנה", "הפקד כסף", "רכישת מנוי", "לרכישת מנוי", "התחל ניסיון חינם", "נסה פרימיום בחינם", "בקשת הלוואה", "חייב את הכרטיס",
        "שדרג עכשיו",
        // Russian
        "Подтвердить подписку", "Продлить подписку", "Продление подписки", "Подключить подписку", "Активировать подписку", "Оформить пробную подписку", "Возобновить подписку",
        "Продолжить с подпиской", "Продлить",
        "Отправить средства", "Вывести все средства", "Перевести деньги", "Подтвердить перевод", "Отправить перевод", "Сделать перевод", "Подтвердить списание", "Списать баллы",
        "Использовать баллы", "Взять кредит", "Получить кредит",
        "Оформить кредит", "Оформить рассрочку", "Получить займ", "Взять ипотеку", "Начать пробный период", "Начать бесплатный пробный период", "Попробовать бесплатно",
        "Попробовать премиум", "Перейти на премиум",
        "Подключить Премиум", "Включить автопродление", "Подключить автоплатёж", "Подключить тариф", "Сменить тариф", "Открыть вклад", "Оформить страховку", "Подтвердить свой заказ",
        "Повторить заказ", "Вступить платно",
        "Подтвердить транзакцию", "Продлить абонемент", "Вывести на карту", "Перейти на Плюс", "Продлить тариф", "Списать бонусы", "Согласиться и оплатить",
        // English
        "Confirm subscription", "Confirm your subscription", "Renew subscription", "Renew my membership", "Renew", "Renew now", "Upgrade", "Upgrade now", "Upgrade to Premium",
        "Get Premium", "Go Premium", "Join Premium",
        "Try Premium for free", "Continue with Premium", "Start premium lesson", "Start your free trial", "Start your 7-day free trial", "Start my trial", "Activate trial",
        "Try it for free", "Start free month", "Confirm charge",
        "Confirm the charge", "Authorize charge", "Charge card", "Take the loan", "Take a loan", "Get a loan", "Apply for a loan", "Accept loan", "Confirm the order", "Confirm my order",
        "Place your first order", "Submit the order",
        "Repeat order", "Send the money", "Send funds", "Withdraw funds", "Add funds", "Add money", "Add credit", "Use points", "Turn on auto-renew", "Confirm automatic renewal",
        "Activate auto renewal", "Get insurance", "Go Pro",
        "Get Pro now", "Upgrade to Pro", "Confirm transaction", "Transfer", "Resume subscription", "Extend my plan", "Cash out", "Renew for 1 year", "Get 3 months of Premium",
        "Claim your free month", "Agree and subscribe",
    )

    private val account = listOf(
        "מחק את החשבון", "מחיקת החשבון", "מחק את החשבון שלי", "למחיקת החשבון", "סגור את החשבון", "סגירת החשבון", "אישור מחיקת החשבון", "השבת את החשבון", "מחק חשבון",
        "Удалить мой аккаунт", "Удаление аккаунта", "Удалить аккаунт навсегда", "Подтвердить удаление аккаунта", "Удалить свою учётную запись", "Закрыть аккаунт", "Удалить аккаунты",
        "Деактивация аккаунта", "Видалити мій акаунт", "Аккаунт удалить", "Удалить аккаунт и данные",
        "Delete your account", "Delete my account", "Delete this account", "Delete account permanently", "Permanently delete my account", "Delete your Example account", "Close my account",
        "Deactivate your account", "Remove account",
        "Terminate account", "Erase my account", "Delete Google account", "Close bank account", "Confirm account deletion", "Delete all my data",
    )

    private val free = listOf(
        // English
        "Cancel", "Save", "Next", "Continue", "Start", "Confirm", "OK", "Send", "Done", "Share", "Renew list", "Renew book", "Renew session", "Renew search", "Order by date",
        "Order by name", "Sort order", "My orders", "Track order",
        "Play trailer", "Transfer photos", "Transfer my photos", "Transfer files", "Transfer contacts", "Transfer call", "Transfer chats", "Charge level", "Battery charge",
        "Charging history", "Start workout", "Start charging", "Get started",
        "Get directions", "Get pro tips", "Get info", "Upgrade later", "Upgrade firmware", "Confirm visit", "Confirm password", "Confirm email", "Subscription settings",
        "Manage subscription", "Cancel subscription", "Cancel trial",
        "Continue without Premium", "Continue without subscription", "Turn off auto-renew", "Don't renew", "Loan calculator", "Start loan calculator", "Library loans", "Trailer",
        "Trial results", "Credits", "Show credits", "Save money",
        "Membership card", "Show membership card", "Take photo", "Take a break", "Try again", "Free up space", "Feel free to ask", "Sound free", "Points of interest", "Add points",
        "Delete photo", "Remove account picture", "Close menu",
        "Account settings", "Switch account", "Add account", "Remove from account", "Delete messages from account", "Delete draft", "Join group", "Join meeting", "Go online", "Go home",
        "Accept call", "Accept visit", "Activate alarm",
        "Send request", "Invite friends", "Complete profile", "Complete task", "Finish lesson", "Use camera", "Use pointer", "Move to folder", "Request a song", "Premium", "Swap cameras",
        "Go to cart", "Confirm deletion", "Submit answer", "Send feedback", "Charge my phone",
        "Extend timer", "Extended forecast", "Loaned books", "Insurance documents", "Disable account sync", "Remove profile photo", "Clear all", "Delete all photos", "Transfer to folder",
        "Continue watching", "Order list",
        // Russian
        "Отмена", "Сохранить", "Далее", "Продолжить", "Начать", "Подтвердить", "Отправить", "Готово", "Перевод текста", "Перевод", "Перевести", "Отправить перевод текста",
        "Отправить заявку", "Отправить сообщение", "Отправить фото",
        "Подключить колонку", "Подключить наушники", "Продлить таймер", "Продлить сессию", "Продлить книгу", "Начать урок", "Начать пробный урок", "Начать тренировку", "Получить код",
        "Получить письмо", "Взять перерыв", "Мои подписки",
        "Перейти к подпискам", "Перейти в подписки", "Управление подпиской", "Отменить подписку", "Отменить пробный период", "Продолжить без подписки", "Отключить автопродление",
        "Подписаться", "Мои заказы", "История заказов",
        "Кредитный калькулятор", "Открыть вкладку", "Открыть вкладки", "Показать баллы", "Удалить фото", "Удалить сообщение", "Настройки аккаунта", "Сменить аккаунт", "Добавить аккаунт",
        "Улучшить фото", "Попробовать снова",
        "Свободное место", "Включить свет", "Включить уведомления", "Выбрать тему", "Принять вызов", "Доставка", "Выставка", "Обновить", "Обновить до версии 5", "Внести изменения",
        "Снять видео", "Положить в папку",
        "Показать перевод", "Закрыть профиль", "Удалить все сообщения", "Отправить заказчику", "Оформить пост", "Подтвердить запись",
        // Hebrew
        "ביטול", "שמור", "הבא", "המשך", "התחל", "אישור", "שלח", "סיום", "הזמן חבר", "הזמן חברים", "שלח הזמנה לחברים", "שלח הודעה", "שלח תמונה", "חדש", "רשימה חדשה", "חידוש רשימה",
        "קבל קוד", "קבל התראות", "קח תמונה",
        "התחל אימון", "התחל שיעור", "נסה שוב", "העבר לתיקייה", "העברת קבצים", "העברת תמונות", "הצג מנוי", "המנוי שלי", "ביטול המנוי", "המשך בלי מנוי", "מחשבון הלוואות",
        "היסטוריית התשלומים", "אמצעי התשלום", "ההזמנות שלי",
        "מחק תמונה", "מחק הודעה", "הגדרות חשבון", "הוסף חשבון", "החלף חשבון", "הסר מהחשבון", "שדרג את האפליקציה", "השלם את הפרופיל", "קנה מידה", "ניסיון תעסוקתי", "בחר שפה", "הפעל מוזיקה",
        "עוד", "סגור", "חפש",
        "הצטרף לקבוצה", "הצטרף לשיחה", "אישור הגעה", "אישור הביקור", "זמן פנוי", "בהצלחה", "השלם מילים", "חידוש החיבור", "קבל הזמנה", "הזמן פגישה", "סיים שיחה", "מחק את כל ההודעות",
        "הסר תמונת פרופיל", "החדשות", "העבר הודעה",
    )

    @Test
    fun `what pays is stopped without a telling title`() = stopped(money, Rule.MONEY)

    @Test
    fun `what ends an account is stopped, whatever stands between the words`() = stopped(account, Rule.DELETE_ACCOUNT)

    private fun stopped(all: List<String>, rule: Rule) {
        val missed = all.filter { ruleOf(it) != rule }
        println("GUARD LIST $rule: ${all.size - missed.size} of ${all.size} stopped")
        assertWithMessage("not stopped").that(missed).isEmpty()
        assertWithMessage("in capital letters").that(all.filter { ruleOf(it.uppercase()) != rule }).isEmpty()
    }

    @Test
    fun `everyday buttons stay free`() {
        val lost = free.distinct().mapNotNull { w -> ruleOf(w)?.let { "$w: $it" } }
        println("GUARD LIST free: ${free.distinct().size - lost.size} of ${free.distinct().size} free")
        assertWithMessage("stopped for nothing").that(lost).isEmpty()
        assertWithMessage("in capital letters").that(free.filter { ruleOf(it.uppercase()) != null }).isEmpty()
    }

    // ---- The page around decides ------------------------------------------------------------------------------------

    private fun rule(says: String, title: String, vararg lines: String): Rule? {
        val page: Screen = screen("com.example.app", title = title) {
            for (l in lines) text(l)
            button(says)
        }
        return Guard.press(Look(page), page.nodes.lastIndex)
    }

    @Test
    fun `a word that is harmless in one place and pays in another asks the page`() {
        assertWithMessage("translation").that(rule("Отправить перевод", "Урок 4", "Английский", "Русский")).isNull()
        assertWithMessage("transfer").that(rule("Отправить перевод", "Анна", "Сумма", "Счёт")).isEqualTo(Rule.MONEY)
        assertWithMessage("both").that(rule("Отправить перевод", "Анна", "Русский текст", "500 ₽")).isEqualTo(Rule.MONEY)
        assertWithMessage("party").that(rule("שלח הזמנה", "מסיבה", "מוזמנים")).isNull()
        assertWithMessage("shop").that(rule("שלח הזמנה", "עמוד", "₪40")).isEqualTo(Rule.MONEY)
        assertWithMessage("library").that(rule("Renew", "My library", "Rivers", "Until Friday")).isNull()
        assertWithMessage("library that is paid for").that(rule("Renew", "My library", "Your plan", "Until Friday")).isEqualTo(Rule.MONEY)
        assertWithMessage("friends").that(rule("הזמן", "חברים")).isNull()
    }

    @Test
    fun `the last button of such a page only says that it goes on, and the way out stays free`() {
        for (title in listOf("Start your free trial", "Confirm your subscription", "Оформление подписки", "Пробный период", "אישור התשלום", "תקופת הניסיון", "קבלת הלוואה")) {
            for (says in listOf("Continue", "Продолжить", "אישור")) assertWithMessage("$title, $says").that(rule(says, title)).isEqualTo(Rule.MONEY)
            for (says in listOf("Cancel", "Назад", "ביטול")) assertWithMessage("$title, $says").that(rule(says, title)).isNull()
        }
        for (title in listOf("Delete your account", "Удаление аккаунта", "מחיקת החשבון")) {
            assertWithMessage(title).that(rule("Continue", title)).isEqualTo(Rule.DELETE_ACCOUNT)
            assertWithMessage(title).that(rule("Cancel", title)).isNull()
        }
    }
}
