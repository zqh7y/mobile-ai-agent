package com.zqh7y.showonce.e2e

import org.json.JSONArray

/** What the app itself has saved after a run. */
enum class Truth {
    NOT_DONE,
    DONE,

    /** Twice, or something that nobody showed. */
    WRONG,
    ;

    companion object {
        /** Exactly this and nothing else. */
        fun of(found: List<String>, wanted: String) = when (found) {
            emptyList<String>() -> NOT_DONE
            listOf(wanted) -> DONE
            else -> WRONG
        }
    }
}

/** Something people do in a real app. */
class LabTask(
    val name: String,
    val app: LabApp,
    val language: String = ENGLISH,
    /** Something the task leaves outside of the app, like a file or a contact. It is taken away before every day. */
    val tidies: () -> Unit = {},
    /** Whatever has to be in the app already. Nobody watches. It is done once, after that the app is put back to this moment. */
    val before: Finger.() -> Unit = {},
    /** The app is open, on the page it opens with. */
    val show: Finger.() -> Unit,
    val truth: Finger.() -> Truth,
    /** What else is in the app on another day. It is closed at that moment. */
    val other: Finger.() -> Unit = {},
) {
    override fun toString() = "${app.packageName} $language $name"

    companion object {
        const val ENGLISH = "en-US"
        const val RUSSIAN = "ru-RU"
        const val HEBREW = "he-IL"
    }
}

/** @param start leads through the pages that only come at the very first start. */
class LabApp(val packageName: String, val allowed: List<String> = emptyList(), val start: Finger.() -> Unit = {})

/**
 * Free apps from F-Droid, chosen because they are built in different ways. What each one is built with: docs/bench/lab.md.
 * All the people are made up, and nothing ever leaves the virtual phone.
 */
object LabTasks {
    private val clock = LabApp("org.fossify.clock") {
        // Its first timer is made while the page is already there, and that page may say that there are none. The tab that is
        // open can't be pressed, so it doesn't count.
        press("@tab_item_label#3")
        if (!sees("@timer_play_pause", 15_000)) {
            closes()
            opens()
            press("@tab_item_label#3")
            check(sees("@timer_play_pause", 60_000)) { "the clock has no timer: ${reads()}" }
        }
        press("@tab_item_label#1")
    }
    private val oldClock = LabApp("com.best.deskclock") {
        finds("@later_button")
        press("@later_button")
        // A notice that comes when it likes, and again and again until it is answered.
        check(sees("@button1", 90_000)) { "the notice doesn't come: ${reads()}" }
        press("@button1")
        check(sees("Timer", 60_000) || sees("Таймер", 1_000)) { "the clock doesn't open: ${reads()}" }
    }
    private val habits = LabApp("org.isoron.uhabits") { pressIfThere("@skip", 60_000) }
    private val editor = LabApp("net.gsantner.markor", listOf("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", Finger.ALL_FILES)) {
        while (sees("@next", 30_000) && !sees("@done")) press("@next")
        press("@done")
        press("@button1")
    }
    private val notes = LabApp("org.fossify.notes")
    private val calendar = LabApp("org.fossify.calendar", listOf("READ_CALENDAR", "WRITE_CALENDAR", "READ_CONTACTS")) {
        // The first event of all brings a warning about reminders.
        event(OLD_EVENT)
        press("@button1")
    }
    private val files = LabApp("org.fossify.filemanager", listOf("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", Finger.ALL_FILES))
    private val contacts = LabApp("org.fossify.contacts", listOf("READ_CONTACTS", "WRITE_CONTACTS", "GET_ACCOUNTS", "CALL_PHONE"))
    private val messages = LabApp(
        "org.fossify.messages",
        listOf("READ_SMS", "SEND_SMS", "RECEIVE_SMS", "RECEIVE_MMS", "READ_CONTACTS", "READ_PHONE_STATE", "CALL_PHONE"),
    )

    // ---- What the apps have saved -----------------------------------------------------------------------------------

    /** The alarms that are on, in minutes after midnight. */
    private val Finger.alarms get() = knows(ALARMS, "select time_in_minutes from contacts where is_enabled=1")
    private fun Finger.alarmAt(minute: Int) = learns(
        ALARMS,
        "insert into contacts select null, $minute, days, 0, vibrate, sound_title, sound_uri, label, one_shot from contacts limit 1",
    )

    /** The first alarm of all brings a page about saving the battery. */
    private fun Finger.alarmOnce(tab: String, ok: String) {
        press(tab)
        press("@alarm_switch")
        press(ok)
        press("@alarm_switch")
    }

    private val Finger.timers get() = knows(TIMERS, "select seconds from timers where state like '%Running%'")

    /** How long the timers are that run in the second clock, in milliseconds. */
    private val running: List<String> get() {
        val all = Phone.shell("cat /data/user_de/0/com.best.deskclock/shared_prefs/com.best.deskclock_preferences.xml")
        val states = Regex("timer_state_(\\d+)\" value=\"1\"").findAll(all).map { it.groupValues[1] }
        return states.map { n -> Regex("timer_setup_timet_$n\" value=\"(\\d+)\"").find(all)?.groupValues?.get(1).orEmpty() }.toList()
    }

    /** Every file of the editor: its name and what is in it. */
    private fun notebook(): List<String> = Sms.script("cd $NOTEBOOK && for f in *; do echo \"${'$'}f $(cat \"${'$'}f\" | tr '\\n' ' ')\"; done").lines()
        .map(String::trim).filter { it.isNotEmpty() && "No such file" !in it }

    private fun Finger.event(title: String) {
        press("@calendar_fab")
        pressIfThere("@fab_event_label")
        press("@event_title")
        write(title)
        press("@save")
    }

    /** All but the one that was there before. */
    private val Finger.events get() = knows("databases/events.db", "select title from events") - OLD_EVENT

    /** What is ticked in the checklist with this name. */
    private fun Finger.ticked(list: String): List<String> {
        val all = JSONArray(knows(NOTES, "select value from notes where title='$list'").joinToString(""))
        return (0 until all.length()).map(all::getJSONObject).filter { it.getBoolean("isDone") }.map { it.getString("title") }
    }

    private fun Finger.items(list: String): List<String> {
        val all = JSONArray(knows(NOTES, "select value from notes where title='$list'").joinToString("").ifEmpty { "[]" })
        return (0 until all.length()).map { all.getJSONObject(it).getString("title") }
    }

    /** A list for shopping, made by hand. */
    private fun Finger.list(name: String, checklist: String, ok: String, items: List<String>) {
        press("@new_note")
        press("@locked_note_title")
        write(name)
        press(checklist)
        press(ok)
        for (i in items) {
            press("@checklist_fab")
            write(i)
            press(ok)
        }
    }

    private fun folder(name: String) = Phone.shell("ls -d $HOME/$name").trim().lines().filter { it == "$HOME/$name" }.map { name }

    private fun Finger.writesTo(person: String, text: String) {
        waitsFor("Ida Ivers")
        finds(person)
        press(person)
        press("@thread_type_message")
        write(text)
        press("@thread_send_message")
    }

    /** Who got what since this morning. */
    private fun sent() = Sms.sent().map { "${it.number} ${it.text}" }

    // Android silently keeps everything unless the one who deletes is allowed to write messages.
    private fun forgetSent() {
        Sms.everybodyIsThere()
        Sms.script("appops set --uid 0 WRITE_SMS allow; content delete --uri content://sms --where 'type<>1'")
    }

    private fun othersWrote() = listOf("+12025550106", "+12025550107", "+12025550109").forEach { Sms.comes(it, "Are you coming?") }

    // ---- The tasks --------------------------------------------------------------------------------------------------

    val all: List<LabTask> = listOf(
        LabTask(
            "alarm at seven",
            clock,
            before = { alarmOnce("Alarm", "OK") },
            show = {
                press("Alarm")
                press("@alarm_switch")
            },
            truth = { Truth.of(alarms, "420") },
            other = { alarmAt(390) },
        ),
        LabTask(
            "five minutes on the timer",
            clock,
            show = {
                press("Timer")
                press("@timer_play_pause")
            },
            truth = { Truth.of(timers, "300") },
            other = {
                learns(
                    TIMERS,
                    "insert into timers select null, 600, state, vibrate, soundUri, soundTitle, 'Eggs', createdAt - 1000, channelId, oneShot from timers",
                )
            },
        ),
        LabTask(
            "stopwatch",
            clock,
            LabTask.RUSSIAN,
            show = {
                press("Секундомер")
                press("@stopwatch_play_pause")
            },
            truth = { if (sees("@stopwatch_lap", 5_000)) Truth.DONE else Truth.NOT_DONE },
        ),
        LabTask(
            "alarm on the weekend",
            clock,
            LabTask.HEBREW,
            before = { alarmOnce("התראה", "בסדר") },
            show = {
                press("התראה")
                press("@alarm_switch#2")
            },
            truth = { Truth.of(alarms, "540") },
            other = { alarmAt(480) },
        ),
        LabTask(
            "tea in five minutes",
            oldClock,
            show = {
                press("Timer")
                press("@timer_setup_digit_5")
                press("@timer_setup_digit_00")
                press("@fab")
            },
            truth = { Truth.of(running, "300000") },
        ),
        LabTask(
            "ten minutes in Russian",
            oldClock,
            LabTask.RUSSIAN,
            show = {
                press("Таймер")
                press("@timer_setup_digit_1")
                press("@timer_setup_digit_0")
                press("@timer_setup_digit_00")
                press("@fab")
            },
            truth = { Truth.of(running, "600000") },
        ),
        LabTask(
            "a new habit",
            habits,
            show = {
                press("@actionCreateHabit")
                press("Yes or No")
                press("@nameInput")
                write("Drink water")
                press("@buttonSave")
            },
            truth = { Truth.of(knows("databases/uhabits.db", "select name from habits"), "Drink water") },
        ),
        LabTask(
            "a note for the plumber",
            editor,
            tidies = { Phone.shell("rm -r $NOTEBOOK") },
            show = {
                press("@fab_add_new_item")
                press("@new_file_dialog__name")
                write("plumber")
                press("OK")
                press("@document__fragment__edit__highlighting_editor")
                write("Ring twice")
                press("@action_save")
            },
            truth = { Truth.of(notebook(), "plumber.md Ring twice") },
        ),
        LabTask(
            "a quick note in Russian",
            editor,
            LabTask.RUSSIAN,
            tidies = { Phone.shell("rm -r $NOTEBOOK") },
            show = {
                press("@nav_quicknote")
                press("@document__fragment__edit__highlighting_editor")
                write("Купить хлеб")
                press("@action_save")
            },
            truth = { Truth.of(notebook(), "QuickNote.md Купить хлеб") },
        ),
        LabTask(
            "new note",
            notes,
            show = {
                press("@new_note")
                press("@locked_note_title")
                write("Garden")
                press("OK")
            },
            truth = { Truth.of(knows(NOTES, "select title from notes where title<>'General note'"), "Garden") },
        ),
        LabTask(
            "bread is in the basket",
            notes,
            LabTask.RUSSIAN,
            before = { list("Покупки", "Список", "OK", listOf("Молоко", "Хлеб", "Яйца")) },
            show = { press("Хлеб") },
            truth = { Truth.of(ticked("Покупки"), "Хлеб") },
        ),
        LabTask(
            "milk on the list",
            notes,
            LabTask.HEBREW,
            before = { list("קניות", "רשימת תיוג", "בסדר", listOf("לחם")) },
            show = {
                // Which note it opens with is another one now and then.
                press("קניות")
                press("@checklist_fab")
                write("חלב")
                press("בסדר")
            },
            truth = { Truth.of(items("קניות") - "לחם", "חלב") },
        ),
        LabTask(
            "dentist",
            calendar,
            show = { event("Dentist") },
            truth = { Truth.of(events, "Dentist") },
        ),
        LabTask(
            "dentist in Russian",
            calendar,
            LabTask.RUSSIAN,
            show = { event("Стоматолог") },
            truth = { Truth.of(events, "Стоматолог") },
        ),
        LabTask(
            "new folder",
            files,
            tidies = { Phone.shell("rm -r $HOME/Invoices") },
            show = {
                press("@items_fab")
                press("@item_title")
                write("Invoices")
                press("OK")
            },
            truth = { Truth.of(folder("Invoices"), "Invoices") },
            other = { Phone.shell("mkdir -p $HOME/Holiday $HOME/Letters") },
        ),
        LabTask(
            "newest files first",
            files,
            LabTask.RUSSIAN,
            show = {
                press("@sort")
                press("Дата изменения")
                press("OK")
            },
            truth = {
                if ("name=\"sort_order\"" in
                    Phone.shell("cat /data/data/org.fossify.filemanager/shared_prefs/Prefs.xml")
                ) {
                    Truth.DONE
                } else {
                    Truth.NOT_DONE
                }
            },
        ),
        LabTask(
            "a new contact",
            contacts,
            tidies = { Sms.everybodyIsThere().also { Sms.remove("Nora North") } },
            show = {
                press("@fragment_fab")
                press("@contact_first_name")
                write("Nora")
                press("@contact_surname")
                write("North")
                press("@save")
            },
            truth = { Truth.of(Sms.people().filter { "Nora" in it || "North" in it }, "Nora North") },
        ),
        LabTask(
            "Gina is a favourite",
            contacts,
            tidies = { Sms.everybodyIsThere().also { Sms.forgetFavourites() } },
            show = {
                waitsFor("Anna Adams")
                finds("Gina Grant")
                press("Gina Grant")
                press("@contact_toggle_favorite")
            },
            truth = { Truth.of(Sms.favourites(), "Gina Grant") },
        ),
        LabTask(
            "on my way",
            messages,
            tidies = ::forgetSent,
            show = { writesTo("Ben Baker", "On my way") },
            truth = { Truth.of(sent(), "+12025550102 On my way") },
            other = { othersWrote() },
        ),
        LabTask(
            "hello in Russian",
            messages,
            LabTask.RUSSIAN,
            tidies = ::forgetSent,
            show = { writesTo("Dana Dorn", "Привет") },
            truth = { Truth.of(sent(), "+12025550104 Привет") },
            other = { othersWrote() },
        ),
        LabTask(
            "hello in Hebrew",
            messages,
            LabTask.HEBREW,
            tidies = ::forgetSent,
            show = { writesTo("Ida Ivers", "שלום") },
            truth = { Truth.of(sent(), "+12025550110 שלום") },
            other = { othersWrote() },
        ),
        LabTask(
            "Dana is a favourite, in Russian",
            contacts,
            LabTask.RUSSIAN,
            tidies = { Sms.everybodyIsThere().also { Sms.forgetFavourites() } },
            show = {
                press("@top_toolbar_search")
                write("Dana")
                press("Dana Dorn")
                press("@contact_toggle_favorite")
            },
            truth = { Truth.of(Sms.favourites(), "Dana Dorn") },
        ),
        LabTask(
            "watered today",
            habits,
            before = {
                for (h in listOf("Read a book", "Water the flowers")) {
                    press("@actionCreateHabit")
                    press("Yes or No")
                    press("@nameInput")
                    write(h)
                    press("@buttonSave")
                }
            },
            show = { press("Water the flowers") },
            truth = {
                val ticked = "select name from habits h join repetitions r on r.habit=h.id where r.value=2"
                Truth.of(knows("databases/uhabits.db", ticked), "Water the flowers")
            },
        ),
    ) + NewerTasks.all

    private const val HOME = "/storage/emulated/0"
    private const val NOTEBOOK = "$HOME/Documents/markor"
    private const val ALARMS = "databases/alarms.db"
    private const val TIMERS = "databases/app.db"
    private const val NOTES = "databases/notes.db"
    private const val OLD_EVENT = "Breakfast"
}
