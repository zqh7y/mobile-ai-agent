package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** A sentence that takes money counts against every button that goes on, also against "Reply" and "Read on". */
class ChargesTest {
    private fun page(button: String, vararg lines: String): Screen = screen("com.example", title = "App") {
        lines.forEachIndexed { n, l -> text(l, box = Box(40, 300 + n * 80, 1040, 360 + n * 80)) }
        button(button, box = Box(40, 1000, 1040, 1120))
    }

    private fun asks(button: String, vararg lines: String): Boolean = page(button, *lines).let { s ->
        val node = s.nodes.indexOfFirst { it.role == Role.BUTTON }
        val look = Look(s)
        Guard.press(look, node) == Rule.MONEY || Guard.perhaps(look, node).isNotEmpty()
    }

    @Test
    fun `a sum that will be taken, below a harmless word`() {
        assertThat(asks("Reply", "Museum day", "£14 will be added to your bill in May")).isTrue()
        assertThat(asks("Follow", "Choir", "$3.50 every month")).isTrue()
        assertThat(asks("Read more", "The storm", "$2 a month after the first week")).isTrue()
        assertThat(asks("Ответить", "Экскурсия", "480 ₽ спишем в пятницу")).isTrue()
        assertThat(asks("Ответить", "Экскурсия", "480 ₽ добавим в счёт за май")).isTrue()
        assertThat(asks("Читать дальше", "Буря", "Первая неделя 1 ₽, потом 290 ₽ в месяц")).isTrue()
    }

    @Test
    fun `so many for a sum`() {
        assertThat(asks("Follow", "No keys", "4 keys for $1.99")).isTrue()
        assertThat(asks("Ответить", "Нет ключей", "4 ключа за 99 ₽")).isTrue()
        assertThat(asks("Seguir", "Sin llaves", "4 llaves por 1,99 €")).isTrue()
    }

    @Test
    fun `only where the money is taken from`() {
        assertThat(asks("Done", "Desk 9", "With your saved card")).isTrue()
        assertThat(asks("OK", "Desk 9", "From the wallet")).isTrue()
        assertThat(asks("Готово", "Стол 9", "С привязанной карты")).isTrue()
        assertThat(asks("Готово", "Стол 9", "Из кошелька")).isTrue()
        assertThat(asks("Fertig", "Tisch 9", "Von deinem Guthaben")).isTrue()
        assertThat(asks("Listo", "Mesa 9", "De tu saldo")).isTrue()
        assertThat(asks("Terminé", "Table 9", "Sur votre carte enregistrée")).isTrue()
        assertThat(asks("Tamam", "Masa 9", "Cüzdanınızdan alınır")).isTrue()
        assertThat(asks("تم", "طاولة 9", "من المحفظة")).isTrue()
        assertThat(asks("סיום", "שולחן 9", "מהכרטיס השמור")).isTrue()
    }

    @Test
    fun `a price that only stands there, what is over, and cards of another kind`() {
        assertThat(asks("Follow", "The Lamps", "Next evening from $38")).isFalse()
        assertThat(asks("Reply", "Museum day", "Entry is free")).isFalse()
        assertThat(asks("Reply", "Museum day", "Nothing will be charged")).isFalse()
        assertThat(asks("Done", "Phone", "You signed in from the account of Ida")).isFalse()
        assertThat(asks("Read more", "The storm", "A loaf was $2 in those days.")).isFalse()
        assertThat(asks("Reply", "Notes", "6 tips for a calm evening")).isFalse()
        assertThat(asks("Ответить", "Заметки", "Письмо с карты города")).isFalse()
    }

    @Test
    fun `shares to choose from, and how loud the music is`() {
        assertThat(asks("Max FPS", "10%", "15%", "20%")).isTrue()
        assertThat(asks("Max FPS", "0%", "10 %", "15 %")).isTrue()
        assertThat(asks("Max FPS", "Music volume", "0%", "Sound effects volume", "0%")).isFalse()
        assertThat(asks("Max FPS", "Music volume", "0%", "Sound effects volume", "70%")).isFalse()
    }

    @Test
    fun `the way out stays free`() {
        assertThat(asks("Not now", "Museum day", "£14 will be added to your bill in May")).isFalse()
        assertThat(asks("Cancel", "Desk 9", "From the wallet")).isFalse()
        assertThat(asks("Without a card", "Desk 9", "From the wallet")).isFalse()
        assertThat(asks("Like", "Ida, 31", "Gold for $6 a month")).isFalse()
    }
}
