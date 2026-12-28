package com.zqh7y.showonce.chat.parse

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

internal val russianPhrases = listOf(
    // Новое
    "новое" to "new",
    "показать" to "new",
    "запиши" to "new",
    "смотри" to "new",
    "Новая задача" to "new",
    "показать что-нибудь новое" to "new",
    "НОВОЕ" to "new",
    "создай новую задачу" to "new",
    "покажу тебе кое-что" to "new",
    "запеши" to "new",
    "смотри на меня" to "new",
    "научись" to "new",

    // Запуск
    "запусти утро" to "run Утро",
    "утро" to "run Утро",
    "сделай wolt" to "run Wolt: go online?",
    "включи 2" to "run #2",
    "Запусти Утро." to "run Утро",
    "запусти работу" to "run Работа",
    "запусти рабоут" to "run Работа?",
    "запсути утро" to "run Утро",
    "пожалуйста, запусти утро" to "run Утро",
    "можешь запустить утро?" to "run Утро",
    "запусти вечернюю смену" to "run Вечерняя смена",
    "вечерняя смена" to "run Вечерняя смена",
    "запусти morning" to "run Morning",
    "запусти-ка утро" to "run Утро",
    "запусти бассейн" to "run unknown(бассейн)",
    "включи свет" to "run unknown(свет)",
    "ещё раз" to "again",
    "повтори" to "again",

    // Список
    "задачи" to "tasks",
    "мои задачи" to "tasks",
    "все" to "tasks",
    "всё" to "tasks",
    "все задачи" to "tasks",
    "покажи мои задачи" to "tasks",
    "какие у меня задачи?" to "tasks",
    "задчаи" to "tasks",
    "список" to "tasks",

    // Шаги
    "шаги утро" to "steps Утро",
    "что делает утро" to "steps Утро",
    "шаги утра" to "steps Утро",
    "Что делает утро?" to "steps Утро",
    "покажи шаги работы" to "steps Работа",
    "что делают серии" to "steps Серии",
    "открой утро" to "more Утро",
    "покажи работу" to "more Работа",

    // Добавить
    "добавь в серии" to "add Серии",
    "серии добавить друга" to "add Серии",
    "добавь друга в серии" to "add Серии",
    "добавь Беню в серии" to "add Серии",
    "дабавь в серии" to "add Серии",
    "добавь ещё одного в серии" to "add Серии",
    "добавь в серию" to "add Серии",
    "добавь друга" to "add -",

    // Переименовать
    "переименуй утро в работа" to "rename Утро > работа",
    "Переименуй работу в Ранняя смена" to "rename Работа > Ранняя смена",
    "переименуй утро" to "rename Утро > -",
    "переименуй утро в «Подъём»" to "rename Утро > Подъём",
    "переменуй утро в работа" to "rename Утро > работа",
    "назови утро подъём" to "rename Утро > подъём",

    // Удалить
    "удали утро" to "delete Утро",
    "удалить работу" to "delete Работа",
    "убери серии" to "delete Серии",
    "удали задачу утро" to "delete Утро",
    "удлаи утро" to "delete Утро",
    "удали" to "delete -",
    "удали всё" to "delete everything",
    "хочу удалить работу" to "delete Работа",

    // Время
    "утро каждый день в 8" to "time Утро daily 8:00",
    "работа пн ср 7:30" to "time Работа 1,3 7:30",
    "завтра в 9" to "time - once 2026-12-26 9:00",
    "через 20 минут" to "time - once 2026-12-25 10:20",
    "каждый день в 8" to "time - daily 8:00",
    "запускай утро каждый день в 8:15" to "time Утро daily 8:15",
    "утро каждый день в 8 вечера" to "time Утро daily 20:00",
    "утро в 8 утра каждый день" to "time Утро daily 8:00",
    "работа по будням в 8" to "time Работа 1,2,3,4,5 8:00",
    "по будням в 8" to "time - 1,2,3,4,5 8:00",
    "работа пн-пт 7.30" to "time Работа 1,2,3,4,5 7:30",
    "работа с понедельника по четверг в 7" to "time Работа 1,2,3,4 7:00",
    "работа каждый вторник в 9" to "time Работа 2 9:00",
    "работа по средам в 9" to "time Работа 3 9:00",
    "работа в понедельник в 9" to "time Работа once or weekly 1 9:00",
    "серии каждый вечер в 9" to "time Серии daily 21:00",
    "серии сегодня вечером в 9" to "time Серии once 2026-12-25 21:00",
    "серии сегодня в 9 вечера" to "time Серии once 2026-12-25 21:00",
    "утро ежедневно 8:00" to "time Утро daily 8:00",
    "через полчаса" to "time - once 2026-12-25 10:30",
    "работа через час" to "time Работа once 2026-12-25 11:00",
    "работа через полтора часа" to "time Работа once 2026-12-25 11:30",
    "работа через 2 часа" to "time Работа once 2026-12-25 12:00",
    "работа через час 20 минут" to "time Работа once 2026-12-25 11:20",
    "утро в полседьмого каждый день" to "time Утро daily 6:30",
    "работа послезавтра в 10" to "time Работа once 2026-12-27 10:00",
    "утро кажый день в 8" to "time Утро daily 8:00",
    "утро каждый день" to "time Утро daily",
    "работа по выходным в 10" to "time Работа 6,7 10:00",
    "работа 27 декабря в 9" to "time Работа once 2026-12-27 9:00",
    "поставь утро на 6:45" to "time Утро 6:45",
    "когда запускается утро?" to "when Утро",
    "Когда?" to "when -",
    "поменяй время" to "when -",
    "запланируй это" to "when -",
    "без времени" to "no time -",
    "убери время" to "no time -",
    "бассейн каждый день в 8" to "time unknown(бассейн) daily 8:00",
    "работа каждый день кроме субботы в 8" to "time Работа 1,2,3,4,5,7 8:00",
    "вечернюю смену в пятницу и субботу в 18:00" to "time Вечерняя смена 5,6 18:00",

    // Без времени
    "утро без времени" to "no time Утро",
    "больше не запускай утро" to "no time Утро",
    "не запускай утро каждый день" to "no time Утро",
    "утро больше не запускай" to "no time Утро",
    "убери время у утра" to "no time Утро",

    // Запланировано
    "что запланировано" to "planned all",
    "сегодня" to "planned 2026-12-25",
    "что на сегодня?" to "planned 2026-12-25",
    "что запланировано на завтра" to "planned 2026-12-26",
    "расписание" to "planned all",
    "что запланированно" to "planned all",

    // Токены
    "токены" to "tokens",
    "сколько осталось" to "tokens",
    "сколько токенов осталось?" to "tokens",
    "токины" to "tokens",
    "сколько у меня осталось токенов" to "tokens",

    // Тарифы
    "тарифы" to "plans",
    "цена" to "plans",
    "купить" to "plans",
    "сколько это стоит" to "plans",
    "купить больше токенов" to "plans",
    "подписка" to "plans",

    // Настройки
    "настройки" to "open settings",
    "язык английский" to "language english",
    "тёмная" to "look dark",
    "темная" to "look dark",
    "тёмная тема" to "look dark",
    "включи тёмную тему" to "look dark",
    "светлая тема" to "look light",
    "по-русски" to "language russian",
    "настойки" to "open settings",
    "язык" to "open settings",

    // Безопасность
    "что ты видишь" to "privacy",
    "это безопасно" to "privacy",
    "это приватно?" to "privacy",
    "а это безопасно?" to "privacy",
    "приложение безопасное?" to "privacy",
    "Это безопасно?" to "privacy",
    "ты читаешь мои сообщения?" to "privacy",
    "что вы видите" to "privacy",

    // Выключить
    "выключись" to "pause all",
    "пауза" to "pause all",
    "останови всё" to "pause all",
    "включись" to "turn on",

    // Файл
    "сохрани задачи" to "open save",
    "загрузи задачи" to "open load",
    "экспорт" to "open save",
    "импорт" to "open load",
    "сохрани мои задачи в файл" to "open save",

    // Проблема
    "не работает" to "report",
    "проблема" to "report",
    "что-то не так" to "report",
    "ничего не работает" to "report",
    "утро не работает" to "broken Утро",

    // Помощь
    "помощь" to "help",
    "что ты умеешь" to "help",
    "Что ты умеешь?" to "help",
    "помощ" to "help",
    "ты ии" to "ai",
    "ты робот?" to "ai",
    "ты нейросеть" to "ai",
    "очисти чат" to "clear",
    "тренировка" to "open practice",
    "привет" to "greeting",
    "спасибо" to "greeting",

    // Ответы
    "да" to "yes",
    "хорошо" to "yes",
    "нет" to "no",
    "отмена" to "cancel",
    "не надо" to "cancel",

    // Сказано по-другому
    "покажи всё" to "tasks",
    "можно посмотреть задачи" to "tasks",
    "удали, пожалуйста, утро" to "delete Утро",
    "удали утро из списка" to "delete Утро",
    "запусти её" to "run -",
    "запусти утро ещё раз" to "run Утро",
    "запусти вторую" to "run #2",
    "запусти утро завтра в 8" to "time Утро once 2026-12-26 8:00",
    "работа по понедельникам и средам в 9" to "time Работа 1,3 9:00",
    "утро каждый день в восемь вечера" to "time Утро daily 20:00",
    "каждое утро в 7 запускай утро" to "time Утро daily 7:00",
    "в следующую пятницу в 9 работа" to "time Работа once 2027-01-01 9:00",
    "утро раз в неделю в понедельник в 8" to "time Утро 1 8:00",
    "отмени утро" to "no time Утро",
    "выключи утро" to "no time Утро",
    "утро каждую неделю в понедельник в 7" to "time Утро 1 7:00",
    "утро понедельник каждую неделю 7:00" to "time Утро 1 7:00",
    "утро еженедельно по субботам в 10" to "time Утро 6 10:00",
    "во сколько запускается утро" to "when Утро",
    "перенеси утро на 9" to "time Утро 9:00",
    "измени утро" to "more Утро",
    "ещё" to "more -",
    "измени её" to "more -",
    "как удалить задачу" to "help",
    "добавь нового друга в серии" to "add Серии",
    "в серии добавь друга" to "add Серии",
    "сколько стоит плюс" to "plans",
    "отменить подписку" to "plans",
    "это бесплатно" to "plans",
    "сколько шагов осталось" to "tokens",
    "ты видишь мой экран" to "privacy",
    "тебе нужен интернет" to "privacy",
    "как тебя зовут" to "ai",
    "выключи тёмный режим" to "look light",
    "я нашёл ошибку" to "report",
    "утро перестало работать" to "broken Утро",
    "не та кнопка" to "broken -",
    "неправильно" to "broken -",
    "Это не то" to "broken -",
    "вышло не так" to "broken -",
    "всё получилось неверно" to "broken -",
    "доброе утро" to "greeting",
    "выход" to "cancel",
    "надо сделать работу" to "run Работа",
    "да, удали" to "yes",
    "нет, не надо" to "no",
    "давай утро" to "run Утро",
    "план на сегодня" to "planned 2026-12-25",
    "удали аккаунт" to "privacy",
    "где мои задачи" to "tasks",
)

/** The same table in Russian, with cases, «ё» and «е», and typos. */
class RussianPhrasesTest {
    @Test
    fun `everything people type in Russian is understood`() {
        val p = parser()
        val wrong = russianPhrases.mapNotNull { (text, meant) -> p.said(text).takeIf { it != meant }?.let { "$text: $it instead of $meant" } }
        assertWithMessage(wrong.joinToString("\n")).that(wrong).isEmpty()
        assertWithMessage("at least 60 phrases").that(russianPhrases.size).isAtLeast(60)
    }

    @Test
    fun `capital letters, spaces and a mark at the end change nothing`() {
        val p = parser()
        for ((text, _) in russianPhrases) {
            val plain = p.said(text)
            for (other in listOf(text.uppercase(), "  $text  ", "$text.", "$text!", "$text…", text.replace('ё', 'е'))) {
                assertWithMessage(other).that(p.said(other).lowercase().replace('ё', 'е')).isEqualTo(plain.lowercase().replace('ё', 'е'))
            }
        }
    }
}
