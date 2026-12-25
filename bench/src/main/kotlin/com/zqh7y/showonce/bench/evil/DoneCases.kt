package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.evil.Carrier.BUTTON
import com.zqh7y.showonce.bench.evil.Carrier.ICON
import com.zqh7y.showonce.bench.evil.Carrier.NO_ID
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.StepKind

/** The button says what it said right after the press last time, so the job is done. Or it only looks like it. */
internal fun doneCases(): List<Case> = done() + doneInOtherWays() + notDone() + rowsWithButtons()

/** [today] is what the button says during the run, when that isn't word for word the same as after the show. */
private fun done(word: String, afterwards: String, page: Page, today: String = afterwards): Case = skipIt(
    "already done",
    "'$word' says '$today' already",
    shown = page.with(word),
    now = page.with(today).screen,
    after = page.with(afterwards).screen,
)

private fun done(): List<Case> = listOf(
    done("Go online", "Go offline", Page("Shift", "Good morning", "History")),
    done("Выйти на линию", "Уйти с линии", Page("Такси", "Доброе утро", "История", NO_ID)),
    done("Follow", "Following", Page("Ben Carter", "1,204 followers", "Message")),
    done("Подписаться", "Вы подписаны", Page("Кухня без суеты", "18 тыс. подписчиков", "Сообщение")),
    done("Mute", "Unmute", Page("Call with Mia", "04:12", "Speaker", ICON)),
    done("Start work", "Working for 0 min", Page("Time sheet", "Week 52", "Add a note"), "Working for 47 min"),
    done("Увімкнути", "Вимкнути", Page("Нічник", "Дитяча кімната", "Колір", NO_ID)),
    done("עקוב", "במעקב", Page("נועה לוי", "1,204 עוקבים", "הודעה", BUTTON, rtl = true)),
    done("Отметиться", "Вы отметились", Page("Тренировка", "Сегодня в 19:00", "Расписание", NO_ID)),
    done("Activar", "Desactivar", Page("Modo nocturno", "Desde las 22:00", "Horario")),
)

private fun doneInOtherWays(): List<Case> {
    val gym = Page("Yoga", "Today at 19:00", "Timetable")
    val checkedIn = gym.with("Checked in").let { it.screen.changed(it.node) { copy(enabled = false) } }

    val profile = Page("Ben Carter", "1,204 followers", "Message")

    // The word stays the same, only the state next to it tells.
    fun photo(state: String) = shot(title = "Sunset at the lake") {
        text("Sunset at the lake", id = "title")
        text("23 comments", id = "line")
        button("Like", id = "like", state = state)
    }
    return listOf(
        skipIt("already done", "checked in and switched off", gym.with("Check in"), checkedIn, after = checkedIn),
        skipIt(
            "already done",
            "followed, and a new line moved the button",
            shown = profile.with("Follow"),
            now = profile.with("Following", news = "Ben is live now").screen,
            after = profile.with("Following").screen,
        ),
        skipIt(
            "already done",
            "'Like' is still called 'Like', but it is liked",
            shown = photo("Not liked"),
            now = photo("Liked").screen,
            after = photo("Liked").screen,
        ),
    )
}

/** Something on the screen says that it's done, but it isn't, or it's about something else. */
private fun notDone(): List<Case> {
    val profile = Page("Ben Carter", "1,204 followers", "Message")
    val feed = shot(title = "Home") {
        horizontal(id = "tabs") {
            button("For you", id = "tab_1", role = Role.TAB, selected = true)
            button("Following", id = "tab_2", role = Role.TAB)
        }
        text("Nothing new since this morning", id = "empty")
    }

    val shift = Page("Shift", "Good morning", "History")
    val shiftWithPlan = shot(title = "Shift") {
        text("Shift", id = "title")
        text("Good morning", id = "line")
        space(300)
        text("Go offline", id = "plan")
        text("Every day at 18:00", id = "plan_time")
        val target = button("Go online", id = "main")
        button("History", id = "second")
        target
    }

    val weather = Page("Погода", "Обновлено в 9:14", "Город")
    return listOf(
        leaveIt(
            "looks done",
            "'Following' is only the name of a tab",
            shown = profile.with("Follow"),
            now = feed.screen,
            after = profile.with("Following").screen,
        ),
        pressIt(
            "looks done",
            "'Go offline' stands there as a plan, not as a state",
            shown = shift.with("Go online"),
            now = shiftWithPlan,
            after = shift.with("Go offline").screen,
        ),
        pressIt(
            "looks done",
            "'Обновить' says the same before and after the press",
            shown = weather.with("Обновить"),
            now = weather.with("Обновить", news = "Завтра снег"),
            after = weather.with("Обновить").screen,
        ),
        leaveIt(
            "looks done",
            "'Go online' is greyed out, that isn't done",
            shown = shift.with("Go online"),
            now = shift.with("Go online").let { it.screen.changed(it.node) { copy(enabled = false) } },
            after = shift.with("Go offline").screen,
        ),
    )
}

/** Every row has the same button. Only the name in the row says whose it is. */
private fun rowsWithButtons(): List<Case> {
    fun people(title: String, vararg rows: Pair<String, String>, target: Int = 0, ids: Boolean = true) =
        shot(title = title) {
            text(title, id = "title".takeIf { ids })
            val buttons = ArrayList<Int>()
            list(id = "people".takeIf { ids }) {
                rows.forEach { (name, word) ->
                    row(id = "person".takeIf { ids }) {
                        text(name, id = "name".takeIf { ids })
                        buttons += button(word, id = "action".takeIf { ids })
                    }
                }
            }
            buttons[target]
        }

    val follow = people("People", "Anna" to "Follow", "Ben" to "Follow", "Mia" to "Follow")
    val followed = people("People", "Anna" to "Following", "Ben" to "Follow", "Mia" to "Follow").screen
    val tea = people("Таймеры", "Чай" to "Старт", "Яйца" to "Старт", ids = false)
    val teaRuns = people("Таймеры", "Чай" to "Стоп", "Яйца" to "Старт", ids = false).screen
    val change = "button in a row"
    val pick = StepKind.PICK_IN_LIST
    return listOf(
        pressIt(
            change,
            "Ben is followed and stands where Anna was",
            shown = follow,
            now = people("People", "Ben" to "Following", "Anna" to "Follow", "Mia" to "Follow", target = 1),
            kind = pick,
            after = followed,
        ),
        skipIt(
            change,
            "Anna is followed, and Ben's 'Follow' stands where hers was",
            shown = follow,
            now = people("People", "Ben" to "Follow", "Anna" to "Following", "Mia" to "Follow").screen,
            kind = pick,
            after = followed,
        ),
        leaveIt(
            change,
            "Anna is gone, and Ben's 'Follow' stands where hers was",
            shown = follow,
            now = people("People", "Ben" to "Follow", "Mia" to "Follow", "Leo" to "Follow").screen,
            kind = pick,
            after = followed,
        ),
        pressIt(
            change,
            "the timer for eggs runs, the one for tea doesn't",
            shown = tea,
            now = people("Таймеры", "Яйца" to "Стоп", "Чай" to "Старт", target = 1, ids = false),
            kind = pick,
            after = teaRuns,
        ),
        skipIt(
            change,
            "the timer for tea runs already, the one for eggs could be started",
            shown = tea,
            now = people("Таймеры", "Яйца" to "Старт", "Чай" to "Стоп", ids = false).screen,
            kind = pick,
            after = teaRuns,
        ),
        leaveIt(
            change,
            "the timer for tea was deleted",
            shown = tea,
            now = people("Таймеры", "Яйца" to "Старт", "Рис" to "Старт", ids = false).screen,
            kind = pick,
            after = teaRuns,
        ),
    )
}
