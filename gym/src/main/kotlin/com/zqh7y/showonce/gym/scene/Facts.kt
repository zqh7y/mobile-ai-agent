package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.GymRequest
import com.zqh7y.showonce.gym.Lang
import com.zqh7y.showonce.gym.page.Tongues
import java.time.LocalDate
import java.util.Locale
import kotlin.random.Random

/**
 * Numbers, prices and dates the way the pages show them. All of them come from here, because in a real app they are
 * different every day while the buttons stay the same.
 */
internal class Facts(
    private val request: GymRequest,
    private val ui: Lang,
    private val home: Lang,
    /** The day the phone says. */
    val phoneDay: LocalDate,
) {
    /** The day the gym pretends it is. */
    val today: LocalDate =
        if (Change.DATE_CHANGED in request.changes) phoneDay.plusDays(dice(7).nextLong(3, 40)) else phoneDay

    fun count(usual: Int): String {
        if (Change.COUNTERS_CHANGED !in request.changes) return usual.toString()
        // Also other lengths, "3" and "12" are not equally wide.
        return (usual + 1 + dice(usual).nextInt(maxOf(9, usual))).toString()
    }

    /** A price, in cents. Written the way people at home write it, whatever language the app speaks. */
    fun price(usual: Int): String {
        val cents = if (Change.PRICES_CHANGED in request.changes) usual + dice(usual).nextInt(1, 40) * 50 else usual
        val number = String.format(Locale.ROOT, "%d.%02d", cents / 100, cents % 100)
        return when (home) {
            Lang.EN -> "$$number"
            Lang.RU -> "${cents / 10} ₽"
            Lang.HE -> "₪$number"
        }
    }

    /** "25 December", some days from today. */
    fun day(away: Long = 0): String = day(today.plusDays(away))

    fun day(date: LocalDate): String {
        val month = MONTHS_OF_DAYS[date.monthValue - 1][ui]
        return if (ui == Lang.HE) "${date.dayOfMonth} ב$month" else "${date.dayOfMonth} $month"
    }

    fun month(date: LocalDate): String = "${MONTHS[date.monthValue - 1][ui]} ${date.year}"

    /** A time of day. It changes together with the date. */
    fun time(hour: Int, minute: Int): String {
        val dice = dice(hour * 60 + minute)
        val changed = Change.DATE_CHANGED in request.changes
        val (h, m) = if (changed) dice.nextInt(7, 23) to dice.nextInt(60) else hour to minute
        return String.format(Locale.ROOT, "%02d:%02d", h, m)
    }

    private fun dice(what: Int) = Random(request.seed * 31 + what)

    private companion object {
        val MONTHS = listOf(
            Tongues("January", "Январь", "ינואר"),
            Tongues("February", "Февраль", "פברואר"),
            Tongues("March", "Март", "מרץ"),
            Tongues("April", "Апрель", "אפריל"),
            Tongues("May", "Май", "מאי"),
            Tongues("June", "Июнь", "יוני"),
            Tongues("July", "Июль", "יולי"),
            Tongues("August", "Август", "אוגוסט"),
            Tongues("September", "Сентябрь", "ספטמבר"),
            Tongues("October", "Октябрь", "אוקטובר"),
            Tongues("November", "Ноябрь", "נובמבר"),
            Tongues("December", "Декабрь", "דצמבר"),
        )

        /** Russian uses another form when a day stands in front of the month. */
        val MONTHS_OF_DAYS = listOf(
            Tongues("January", "января", "ינואר"),
            Tongues("February", "февраля", "פברואר"),
            Tongues("March", "марта", "מרץ"),
            Tongues("April", "апреля", "אפריל"),
            Tongues("May", "мая", "מאי"),
            Tongues("June", "июня", "יוני"),
            Tongues("July", "июля", "יולי"),
            Tongues("August", "августа", "אוגוסט"),
            Tongues("September", "сентября", "ספטמבר"),
            Tongues("October", "октября", "אוקטובר"),
            Tongues("November", "ноября", "נובמבר"),
            Tongues("December", "декабря", "דצמבר"),
        )
    }
}
