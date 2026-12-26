package com.zqh7y.showonce.pages

import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.pen.Dot
import com.zqh7y.showonce.pen.TaskPicture

/** Tasks for the pictures. Made up, like everything in our tests. */
internal object Samples {
    fun line(vararg places: Pair<Double, Double>): TaskPicture = TaskPicture.through(places.map { (x, y) -> Dot(x.toFloat(), y.toFloat()) })

    private val lines = listOf(
        line(0.2 to 0.1, 0.8 to 0.3, 0.3 to 0.5, 0.7 to 0.9),
        line(0.8 to 0.1, 0.2 to 0.4, 0.8 to 0.6, 0.5 to 0.95, 0.2 to 0.7),
        line(0.5 to 0.1, 0.5 to 0.5, 0.15 to 0.8, 0.85 to 0.85),
        line(0.1 to 0.5, 0.9 to 0.2, 0.9 to 0.8, 0.4 to 0.4, 0.2 to 0.9, 0.6 to 0.95),
    )

    fun task(name: String, note: String?, id: Int = name.hashCode()): TaskFace =
        TaskFace("t$id", lines[Math.floorMod(id, lines.size)], name, note, at = note?.let { Regex("\\d+:\\d\\d").find(it)?.value })

    fun tasks(ru: Boolean): List<TaskFace> = if (ru) {
        listOf(
            task("Утро", "6 шагов, каждый день 8:00", 0), task("Серии", "14 шагов", 1), task("Будильник", "4 шага", 2), task("Раздача интернета", "3 шага", 3),
            task("Уже еду", "5 шагов", 4), task("Смена на Wolt Courier", "2 шага, пн–пт 9:30", 5), task("Музыка для сна", "5 шагов, каждый день 22:45", 6),
            task("Парковка", "7 шагов", 7), task("Отчёт для бухгалтерии", "11 шагов", 8), task("Свет в комнате", "3 шага", 9), task("Такси домой", "6 шагов", 10),
            task("Показания счётчиков", "9 шагов, один раз 1 января 10:00", 11),
        )
    } else {
        listOf(
            task("Morning", "6 steps, every day 8:00", 0), task("Streaks", "14 steps", 1), task("Alarm", "4 steps", 2), task("Hotspot", "3 steps", 3),
            task("On my way", "5 steps", 4), task("Go online in Wolt Courier", "2 steps, Mon to Fri 9:30", 5), task("Sleep music", "5 steps, every day 22:45", 6),
            task("Parking", "7 steps", 7), task("Report for the accountant", "11 steps", 8), task("Bedroom light", "3 steps", 9), task("Taxi home", "6 steps", 10),
            task("Meter readings", "9 steps, once on January 1, 10:00", 11),
        )
    }

    fun steps(ru: Boolean): List<String> = if (ru) {
        listOf("Открыть «Wolt Courier»", "Нажать «Начать смену»", "Включить «Уведомления о заказах»", "Написать «Доброе утро, я на линии»", "Нажать кнопку справа внизу", "На главный экран")
    } else {
        listOf("Open Wolt Courier", "Press “Go online”", "Turn on “Order alerts”", "Type “Good morning, I’m online”", "Press the button at the bottom right", "Go to the home screen")
    }
}
