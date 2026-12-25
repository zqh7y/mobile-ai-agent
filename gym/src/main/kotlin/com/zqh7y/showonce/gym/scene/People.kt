package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Lang
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Tongues

/**
 * Made-up people. Some have the ways a name can change on a phone: written longer, replaced by a nickname. The opposite
 * of a name is another person who is called almost the same.
 */
internal enum class Person(val key: String, val phrase: Phrase) {
    ANNA(
        "anna",
        Phrase("Anna", "Анна", "אנה")
            .near("Anna Levi", "Анна Леви", "אנה לוי")
            .far("Little sister", "Сестрёнка", "אחות קטנה")
            .opposite("Hanna", "Жанна", "חנה"),
    ),
    BEN("ben", Phrase("Ben", "Бен", "בן")),
    MIA("mia", Phrase("Mia", "Мия", "מיה")),
    DAVID("david", Phrase("David", "Давид", "דוד")),
    OLGA("olga", Phrase("Olga", "Ольга", "אולגה")),
    NOA("noa", Phrase("Noa", "Ноа", "נועה")),
    MAX("max", Phrase("Max", "Макс", "מקס")),
    LENA("lena", Phrase("Lena", "Лена", "לנה")),
    TOM("tom", Phrase("Tom", "Том", "תום")),
    SARA("sara", Phrase("Sara", "Сара", "שרה")),
    IGOR("igor", Phrase("Igor", "Игорь", "איגור")),
    MAYA("maya", Phrase("Maya", "Майя", "מאיה")),
}

/** As many more people as a long list needs. */
internal object MorePeople {
    private val first = listOf(
        Tongues("Rita", "Рита", "ריטה"),
        Tongues("Paul", "Павел", "פול"),
        Tongues("Nina", "Нина", "נינה"),
        Tongues("Adam", "Адам", "אדם"),
        Tongues("Vera", "Вера", "ורה"),
        Tongues("Leo", "Лев", "ליאו"),
        Tongues("Dana", "Дана", "דנה"),
        Tongues("Mark", "Марк", "מארק"),
    )
    private val last = listOf(
        Tongues("Adler", "Адлер", "אדלר"),
        Tongues("Weiss", "Вайс", "וייס"),
        Tongues("Peretz", "Перец", "פרץ"),
        Tongues("Novak", "Новак", "נובק"),
        Tongues("Katz", "Кац", "כץ"),
        Tongues("Berg", "Берг", "ברג"),
    )
    private val all = List(first.size * last.size) { i ->
        fun name(lang: Lang) = "${first[i % first.size][lang]} ${last[(i / first.size + i) % last.size][lang]}"
        Phrase(name(Lang.EN), name(Lang.RU), name(Lang.HE))
    }

    /** 48 different names, then they repeat. */
    fun number(i: Int): Phrase = all[i % all.size]
}

/** Short things people write to each other. */
internal object Smalltalk {
    private val lines = listOf(
        Phrase("See you at six", "Увидимся в шесть", "נתראה בשש"),
        Phrase("Thanks a lot!", "Спасибо большое!", "תודה רבה!"),
        Phrase("Where are you?", "Ты где?", "איפה אתה?"),
        Phrase("I'm on my way", "Я уже еду", "אני בדרך"),
        Phrase("Did you eat?", "Ты ел?", "אכלת?"),
        Phrase("Call me later", "Позвони мне позже", "תתקשר אליי אחר כך"),
        Phrase("The photos are great", "Фотографии отличные", "התמונות נהדרות"),
        Phrase("Happy birthday!", "С днём рождения!", "יום הולדת שמח!"),
        Phrase("I'll bring the keys", "Я принесу ключи", "אני אביא את המפתחות"),
        Phrase("Maybe tomorrow", "Может быть, завтра", "אולי מחר"),
        Phrase("Got home fine", "Добрался нормально", "הגעתי הביתה בשלום"),
        Phrase("What's the address?", "Какой адрес?", "מה הכתובת?"),
    )

    fun number(i: Int): Phrase = lines[i % lines.size]
}
