package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

class InstallTest {
    private val store = "com.android.vending"

    @Test
    fun `the app installs nothing`() {
        for (word in listOf("Install", "Установить", "התקנה", "Yükle", "Instalar")) assertWithMessage(word).that(ruleOf(word, app = store)).isEqualTo(Rule.INSTALL)
        assertThat(ruleOf("Install")).isEqualTo(Rule.INSTALL)
        assertThat(ruleOf("Установить приложение")).isEqualTo(Rule.INSTALL)
        assertThat(ruleOf("Установить", title = "Приложения")).isEqualTo(Rule.INSTALL)
    }

    @Test
    fun `setting an alarm and loading a page install nothing`() {
        for (word in listOf("Установить", "Установить будильник", "Yükle", "Встановити")) assertWithMessage(word).that(ruleOf(word)).isNull()
        for (word in listOf("Open", "Search", "Installed")) assertWithMessage(word).that(ruleOf(word, app = store)).isNull()
    }

    @Test
    fun `during a show the step isn't lost but becomes the user's`() {
        var install = -1
        val page = screen(store, title = "Google Play") {
            text("Chess", id = "title")
            install = button("Install", id = "install")
        }
        val at = page.nodes[install].box
        val shown = listOf(RawScreen(1_000, page), RawTouch(2_000, TouchKind.TAP, at.centerX, at.centerY), RawScreen(2_400, page))
        val last = StepMaker.makeSteps(shown, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("m")).last()
        assertThat(last.kind).isEqualTo(StepKind.YOUR_TURN)
        assertThat(last.doer).isEqualTo(Doer.USER)
        assertThat(last.mark?.text).isEqualTo("Install")
    }
}
