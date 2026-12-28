package com.zqh7y.showonce.pages

import androidx.test.core.app.ApplicationProvider
import com.zqh7y.showonce.Pictures
import com.zqh7y.showonce.Seen
import com.zqh7y.showonce.billing.Shelf
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TokensNow
import org.junit.Test

class PagesPictures(private val seen: Seen) : Pictures(seen) {
    private val ru = seen.lang == "ru"

    @Test
    fun practice() {
        picture("practice-watching") { PracticePage({}, tick = false, pressed = listOf(1)) }
        picture("practice-working") { PracticePage({}, tick = false, start = Practice.WORKS, pressed = listOf(1, 0, 2)) }
        picture("practice-done") { PracticePage({}, tick = false, start = Practice.DONE, pressed = listOf(1, 0, 2)) }
    }

    @Test
    fun disclosure() {
        picture("disclosure") { AgreePage({}, {}) }
    }

    @Test
    fun `all tasks`() {
        val all = Samples.tasks(ru)
        for (n in listOf(0, 1, 12)) picture("tasks-$n") { TasksPage(all.take(n), run = {}, open = {}, new = {}, back = {}) }
        picture("tasks-none-found") { TasksPage(all, search = "xyz", run = {}, open = {}, new = {}, back = {}) }
    }

    @Test
    fun `one task`() {
        val choices = (
            if (ru) {
                listOf(
                    "Показать этот шаг заново",
                    "Добавить после этого",
                    "Это сделаю я",
                    "Убрать",
                )
            } else {
                listOf("Show this step again", "Add something after it", "I’ll do this one", "Remove")
            }
            )
            .map { LineChoice(it) {} }
        val words = ChatWords(ApplicationProvider.getApplicationContext(), hours24 = ru)
        val film = Films.of(Samples.work(ru), words::step)
        val steps = film.tiles.map { StepFace(it.number, it.says, choices) }
        val runs = if (ru) {
            listOf("Сегодня, 8:00 · готово, 9 секунд", "Вчера, 8:00 · остановка после 3 шагов")
        } else {
            listOf("Today, 8:00 · done, 9 seconds", "Yesterday, 8:00 · stopped after 3 steps")
        }
        val more = (
            if (ru) {
                listOf("Когда", "Убрать время", "Переименовать", "Это было неверно: «Начать»", "Удалить")
            } else {
                listOf("When", "Remove the time", "Rename", "That was wrong: “Start”", "Delete")
            }
            )
            .map { LineChoice(it) {} }
        val task = Samples.tasks(ru).first()
        picture("task") { TaskPage(task, steps, runs, more, null, {}, {}, film) }
        picture("task-step") { TaskPage(task, steps, runs, more, 2, {}, {}, film) }
    }

    @Test
    fun tokens() {
        val at = if (ru) "14:20" else "2:20 PM"
        picture("tokens-full") { TokensPage(TokensNow(100, 100, null), null, {}, {}) }
        picture("tokens-half") { TokensPage(TokensNow(53, 100, 1), at, {}, {}) }
        picture("tokens-empty") { TokensPage(TokensNow(0, 100, 1), at, {}, {}) }
        picture("tokens-1000") { TokensPage(TokensNow(731, 1000, 1), at, {}, {}) }
        picture("tokens-no-limit") { TokensPage(TokensNow(null, null, null), null, null, {}) }
    }

    @Test
    fun plans() {
        val (month, once) = if (ru) "299 ₽" to "2 490 ₽" else "$2.99" to "$24.99"
        val prices = mapOf(Tier.PLUS to month, Tier.FOREVER to once)
        for ((name, shelf) in listOf(
            "free" to Shelf(prices),
            "plus" to Shelf(prices, hasPlus = true),
            "forever" to Shelf(prices, hasForever = true),
            "pending" to Shelf(prices, isPending = true),
            "off" to Shelf(isOff = true),
        )) {
            picture("plans-$name") { PlansPage(shelf, {}, {}, {}, {}, {}, {}) }
        }
    }

    @Test
    fun settings() {
        picture("settings") { SettingsPage(Settings(speed = Speed.CAREFUL), "1.0.0", "© 2026 Somebody", canLock = true, change = {}, go = {}, deleteAll = {}, back = {}) }
    }

    @Test
    fun files() {
        picture("save") { SavePage(12, 8, Saving.ASKS, save = {}, back = {}) }
        picture("save-nothing") { SavePage(0, 8, Saving.ASKS, save = {}, back = {}) }
        picture("save-failed") { SavePage(12, 8, Saving.FAILED, save = {}, back = {}) }
        for (s in Loading.entries.minus(Loading.READY)) picture("load-${s.name.lowercase()}") { LoadPage(s, null, {}, {}, {}, {}) }
        picture("load-ready") { LoadPage(Loading.READY, FileFace(Samples.tasks(ru).take(2).map { it to Samples.steps(ru) }), {}, {}, {}, {}) }
    }

    @Test
    fun `apps never to touch`() {
        val apps = listOf("Calculator", "Calendar", "Camera", "Chess", "Clock", "Contacts", "Files", "Gallery", "Maps", "Music", "Notes").map { AppFace("com.example.${it.lowercase()}", it) }
        picture("no-touch") { NoTouchPage(apps, setOf("com.example.chess", "com.example.notes"), { _, _ -> }, {}) }
    }

    @Test
    fun reading() {
        val text = "# Privacy policy of Do It For Me\n\nVersion 1.0\n\n**In short**\n\n- Everything you show stays on your phone.\n- No ads, no tracking, no account.\n\n" +
            "**1. Who is responsible**\n\nThe developer of the app.\n\n**2. What it uses**\n\n*While you show a task,* it sees which app is open and reads the text on the screen."
        picture("read") { ReadPage(text, {}) }
    }
}
