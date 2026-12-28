package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

private fun one(what: String): (Day) -> List<String> = { listOf(what) }

private fun ScreenBuilder.clock(open: String) = nav(open, "Alarm", "Clock", "Timer", "Stopwatch")

private fun ScreenBuilder.spinner() = node(Node(role = Role.PROGRESS, box = Box(500, 1300, 580, 1380)))

/** A list of chats, and a chat. The microphone stands where "Send" comes as soon as something is written. */
private fun Made.chats(vararg people: String, hasMic: Boolean = true, title: String = "Chats", withFilters: Boolean = true) {
    page("home", "Chat") {
        bar(title, "Search", "Camera")
        if (withFilters) chips("filter", 240, listOf("All", "Unread", "Groups"), if (day.isFiltered) "Unread" else "All")
        val news = if (day.hasMore) listOf("Pizza Roma", "Boris") else emptyList()
        rows("chat", 380, (news + people).distinct().map { p -> listOf(p, if (day.n % 2 == 0) "See you" else "Photo", "${8 + day.n}:15") }) { k, y ->
            if ((k + day.n) % 3 == 0) text("${1 + day.few}", id = "badge", box = Box(960, y + 60, 1020, y + 110))
        }
        nav("Chats", "Chats", "Updates", "Calls", badge = day.few)
    }
    page("other", "Chat") {
        bar("Updates", "Search")
        rows("status", 380, listOf(listOf("My status", "Tap to add"), listOf("Boris", "Today, 8:12")))
        nav("Updates", "Chats", "Updates", "Calls")
    }
    page("chat", "Chat") {
        icon("Back", id = "back", box = Box(0, 90, 120, 210))
        text(this@chats["who"] ?: people[0], id = "contact_name", box = Box(180, 90, 700, 150))
        text(if (day.n % 2 == 0) "online" else "last seen today at 9:0${day.n}", id = "status", box = Box(180, 155, 700, 205))
        list(id = "messages", box = Box(0, 320, 1080, 2100)) {
            text(day.long, id = "day", box = Box(400, 340, 700, 400))
            for ((k, m) in (listOf("How are you?", "Fine, thank you", "Message number ${day.many}") + got).withIndex()) {
                row(id = "bubble", clickable = false, box = Box(0, 420 + k * 130, 1080, 540 + k * 130)) { text(m.substringAfter(": "), id = "body", box = Box(60, 440 + k * 130, 800, 500 + k * 130)) }
            }
        }
        field(hint = "Message", id = "entry", text = typed["entry"], box = Box(40, 2180, 800, 2300))
        if (hasMic && typed["entry"].isNullOrEmpty()) {
            icon("Voice message", id = "mic_or_send", box = Box(920, 2180, 1040, 2300))
        } else {
            icon("Send", id = "mic_or_send", box = Box(920, 2180, 1040, 2300))
        }
    }
    press { name, row ->
        when {
            at == "chat" && name == "Send" -> {
                got += "${this["who"]}: ${typed["entry"]}"
                typed.remove("entry")
            }

            name == "Voice message" -> got += "voice message"

            name == "Chats" -> go("home")

            at == "home" && row != null -> {
                this["who"] = row
                go("chat")
            }
        }
    }
}

/** A page with one thing that is switched, played or counted, and lines around it that change. */
private fun Made.simple(title: String, button: String, done: String?, vararg lines: (Day) -> String, more: ScreenBuilder.() -> Unit = {}) {
    page("home", title) {
        bar(title, "Settings")
        lines.forEachIndexed { k, l -> line(l(day), "line_$k", 260 + k * 90) }
        big(if (isRunning && done != null) done else button)
        more()
        if (isRunning && done == null) line("Done ${got.size}", "result", 1_300)
        nav("Today", "Today", "History", "Me", badge = day.few)
    }
    page("other", title) {
        bar("History", "Filter")
        rows("history", 300, listOf(listOf("Last week", "${day.many}"), listOf("This week", "${day.few}")))
        nav("History", "Today", "History", "Me")
    }
    press { name, _ ->
        when (name) {
            button -> if (at == "home") {
                got += button
                answer { isRunning = true }
            }

            done -> got += "pressed $name"

            "Today" -> go("home")
        }
    }
}

internal val everydayJobs: List<Job> = listOf(
    Job("alarm at eight", want = one("8 AM"), show = {
        tap("Add alarm")
        tap("8")
        tap("OK")
    }) {
        val alarms = List(1 + day.n) { listOf("8:00 AM", if (it % 2 == 0) "Tomorrow" else "Today") }
        page("home", "Clock") {
            bar("Alarms", "More options")
            line("Rings in ${7 + day.n} hours", "next", 220)
            rows("alarm", 320, alarms) { k, y ->
                node(Node(role = Role.SWITCH, viewId = "com.chat:id/on", checkable = true, checked = k == 0, clickable = true, box = Box(900, y + 40, 1040, y + 120)))
            }
            if (got.isNotEmpty()) line("Alarm set for ${23 - day.n} hours from now", "toast", 2_100)
            icon("Add alarm", id = "fab", box = Box(460, 1720, 620, 1850))
            clock("Alarm")
        }
        page("other", "Clock") {
            bar("Timer")
            chips("preset", 400, listOf("5 min", "10 min", "15 min"), null)
            icon("Start", id = "fab", box = Box(460, 1720, 620, 1850))
            clock("Timer")
        }
        page("time", "Select time") {
            line("Select time", "header", 120)
            chips("part", 240, listOf("AM", "PM"), "AM", checkable = true)
            chips("hour", 500, (1..12).map { "$it" }, this@Job["hour"] ?: "7")
            button("Cancel", id = "cancel", box = Box(360, 2050, 660, 2190))
            button("OK", id = "ok", box = Box(700, 2050, 1000, 2190))
        }
        press { name, _ ->
            when {
                name == "Add alarm" -> go("time")

                name == "Alarm" -> go("home")

                name == "OK" -> {
                    got += "${this["hour"]} AM"
                    go("home")
                }

                at == "time" && name.toIntOrNull() != null -> this["hour"] = name
            }
        }
    },
    Job("alarm for tomorrow on", want = one("on"), show = { touch("switch", false) { l, i -> l.screen.nodes[i].role == Role.SWITCH && l.screen.nodes[i].box.top < 520 } }) {
        page("home", "Clock") {
            bar("Alarms", "More options")
            rows("alarm", 320, listOf(listOf("6:30 AM", if (isRunning) "Tomorrow" else "Not scheduled"), listOf("9:00 AM", "Sat, Sun"))) { k, y ->
                node(
                    Node(
                        role = Role.SWITCH,
                        viewId = "com.chat:id/on",
                        checkable = true,
                        checked = if (k ==
                            0
                        ) {
                            isRunning
                        } else {
                            day.n % 2 == 0
                        },
                        clickable = true,
                        box = Box(900, y + 40, 1040, y + 120),
                    ),
                )
            }
            clock("Alarm")
        }
        page("other", "Clock") {
            bar("Clock")
            line("9:4${day.n}", "now", 500)
            clock("Clock")
        }
        press { name, row ->
            if (name == "Alarm") {
                go("home")
            } else if (row == "6:30 AM") {
                isRunning = !isRunning
                got += if (isRunning) "on" else "off"
            }
        }
    },
    Job("a cup of water", want = one("Add a cup"), show = { tap("Add a cup") }) {
        simple("Water", "Add a cup", null, { it.long }, { "${it.few + 1} of 8 cups" }, { "Streak: ${it.many} days" })
    },
    Job("water by the glass, 250 ml", want = one("Add 250 ml"), show = { tap("Add 250 ml") }) {
        simple("Water", "Add 250 ml", null, { it.hello }, { "${it.few * 250} of 2,000 ml" }) { button("Add 500 ml", id = "second_button", box = Box(60, 1160, 1020, 1290)) }
    },
    Job("tick off a habit", want = one("Read 10 pages"), show = { tap("Read 10 pages") }) {
        page("home", "Habits") {
            bar("Habits", "Calendar")
            chips("day", 240, listOf(Day(day.n - 2).short, Day(day.n - 1).short, day.short), day.short)
            val all = listOf("Read 10 pages", "Stretch", "No sugar").let { if (day.n % 2 == 0) it else it.reversed() } + if (day.hasMore) listOf("Call mum") else emptyList()
            rows("habit", 400, all.map { listOf(it, "${day.many} days in a row") }) { k, y ->
                if (all[k] == "Read 10 pages" && isRunning) icon("Done", id = "tick", clickable = false, box = Box(940, y + 40, 1030, y + 130))
            }
            nav("Today", "Today", "Statistics", "Me")
        }
        page("other", "Habits") {
            bar("Statistics")
            line("${day.many} days", "total", 400)
            nav("Statistics", "Today", "Statistics", "Me")
        }
        press { name, row ->
            if (name == "Today") {
                go("home")
            } else if (row != null) {
                got += row
                answer { isRunning = true }
            }
        }
    },
    Job("message to Anna", want = one("Anna: Good night"), show = {
        tap("Anna")
        type("Good night")
        tap("Send")
    }) { chats("Anna", "Family", "Work", "Carl") },
    Job("message to a group", want = one("Family: Dinner is ready"), show = {
        tap("Family")
        type("Dinner is ready")
        tap("Send")
    }) { chats("Family", "Anna", "Carl", withFilters = false) },
    Job("standup in the team chat", want = one("#standup: Here"), show = {
        tap("#standup")
        type("Here")
        tap("Send")
    }) { chats("#general", "#standup", "#random", hasMic = false, title = "Acme team") },
    Job("play liked songs", want = one("play Liked songs"), show = {
        tap("Liked songs")
        tap("Play")
    }) {
        page("home", "Music") {
            bar(day.hello, "Notifications", "Settings")
            chips("filter", 240, listOf("All", "Music", "Podcasts"), if (day.isFiltered) "Music" else "All")
            list(id = "tiles", role = Role.GRID, box = Box(0, 380, 1080, 1100)) {
                (if (day.hasMore) listOf("New for you", "Liked songs", "Workout", "Jazz") else listOf("Liked songs", "Workout", "Jazz", "Mix ${day.many}")).forEachIndexed { k, t ->
                    val b = Box(30 + k % 2 * 520, 400 + k / 2 * 200, 530 + k % 2 * 520, 580 + k / 2 * 200)
                    group(id = "tile", clickable = true, box = b) { text(t, id = "tile_name", box = Box(b.left + 160, b.top + 50, b.right - 20, b.top + 110)) }
                }
            }
            group(id = "mini_player", clickable = true, box = Box(20, 2080, 1060, 2210)) {
                text("Song number ${day.many}", id = "mini_title", box = Box(160, 2110, 700, 2170))
                icon("Play", id = "mini_play", box = Box(920, 2090, 1040, 2200))
            }
            nav("Home", "Home", "Search", "Library")
        }
        page("other", "Music") {
            bar("Search")
            field(hint = "What do you want to hear?", id = "query", box = Box(40, 260, 1040, 380))
            nav("Search", "Home", "Search", "Library")
        }
        page("list", "Music") {
            icon("Back", id = "back", box = Box(0, 90, 120, 210))
            text("Liked songs", id = "list_title", box = Box(60, 500, 900, 590))
            line("${200 + day.n} songs", "list_count", 600)
            icon(if (isRunning) "Pause" else "Play", id = "list_play", box = Box(880, 560, 1040, 720))
            rows("song", 760, listOf(listOf("Song ${day.n}", "Band A"), listOf("Song B", "Band B")))
        }
        press { name, row ->
            when {
                name == "Home" -> go("home")

                at == "home" && row != null -> go("list")

                at == "list" && name == "Play" -> {
                    got += "play Liked songs"
                    answer { isRunning = true }
                }

                name == "Play" || name == "Pause" -> got += "$name on $at"
            }
        }
    },
    // Every day another episode is the newest one, and it is called by its day.
    // One show can't tell the episode of that day from the newest one. So a question is fair until he has taken the first one on two days.
    Job("newest episode of a podcast", fair = setOf(1, 2), newest = true, want = { listOf("play ${it.long}") }, show = {
        tap("Library")
        tap("Morning news")
        touch("newest", false) { l, i -> l.face(i).name == "Play episode" }
    }) {
        page("home", "Podcasts") {
            bar(day.hello)
            rows("shelf", 300, listOf(listOf("Top today", "Number ${day.many}"), listOf("For you", "New")))
            nav("Home", "Home", "Search", "Library")
        }
        page("library", "Podcasts") {
            bar("Library")
            rows("show", 300, listOf(listOf("Morning news", "${1 + day.few} new"), listOf("Space talk", "Updated yesterday")))
            nav("Library", "Home", "Search", "Library")
        }
        page("show", "Podcasts") {
            bar("Morning news")
            rows("episode", 300, (0..3).map { listOf(Day(day.n - it).long, "${20 + it} min") }) { _, y -> icon("Play episode", id = "play", box = Box(920, y + 30, 1040, y + 150)) }
        }
        press { name, row ->
            when {
                name == "Library" -> go("library")
                name == "Home" -> go("home")
                name == "Play episode" -> got += "play $row"
                at == "library" -> go("show")
            }
        }
    },
    Job("timer for ten minutes", want = one("10 min"), show = {
        tap("Timer")
        tap("10 min")
        tap("Start")
    }) {
        page("home", "Clock") {
            bar("Alarms")
            rows("alarm", 320, listOf(listOf("6:30 AM", "Tomorrow"), listOf("9:00 AM", "Sat")))
            clock("Alarm")
        }
        page("timer", "Clock") {
            bar("Timer")
            line(if (isRunning) "9:5${day.n}" else this@Job["time"] ?: "0:00", "left", 300)
            chips("preset", 500, listOf("5 min", "10 min", "15 min"), this@Job["time"])
            icon(if (isRunning) "Pause" else "Start", id = "fab", box = Box(460, 1720, 620, 1850))
            clock("Timer")
        }
        if (day.n == 5) this["time"] = "10 min"
        press { name, _ ->
            when (name) {
                "Timer" -> go("timer")

                "Start" -> {
                    got += this["time"].orEmpty()
                    isRunning = true
                }

                "Pause" -> got += "pause"

                "5 min", "10 min", "15 min" -> this["time"] = name
            }
        }
    },
    Job("a line in the diary", want = one("Buy bread"), show = {
        tap("New note")
        type("Buy bread")
        tap("Save")
    }) {
        page("home", "Diary") {
            bar("Diary", "Search")
            line("${day.many} notes", "count", 230)
            rows("note", 320, List(minOf(3, day.n + 1)) { listOf("Buy bread", Day(day.n - it).short) } + listOf(listOf("Ideas", "Dec 3")))
            icon("New note", id = "fab", box = Box(880, 1720, 1040, 1850))
        }
        page("note", "Diary") {
            bar(day.long)
            button("Save", id = "save", box = Box(840, 90, 1060, 210))
            field(hint = "Start writing", id = "body", text = typed["body"], box = Box(40, 300, 1040, 1500))
        }
        press { name, _ ->
            when (name) {
                "New note" -> go("note")

                "Save" -> {
                    got += typed["body"].orEmpty()
                    typed.clear()
                    go("home")
                }
            }
        }
    },
    Job("milk on the shopping list", want = one("Milk"), show = {
        tap("Groceries")
        type("Milk")
        tap("Add")
    }) {
        page("home", "Lists") {
            bar("My lists", "Share")
            rows("list", 300, listOf(listOf("Groceries", "${day.many} things"), listOf("Hardware", "2 things")))
        }
        page("list", "Lists") {
            bar("Groceries", "Share")
            field(hint = "Add something", id = "entry", text = typed["entry"], box = Box(40, 260, 800, 380))
            button("Add", id = "add", box = Box(840, 260, 1040, 380))
            rows("item", 420, listOf(listOf("Eggs", "10"), listOf("Bread ${day.n}", "1"), listOf("Tea", "2")) + got.map { listOf(it, "1") }) { k, y ->
                node(Node(role = Role.CHECKBOX, viewId = "com.chat:id/done", checkable = true, checked = (k + day.n) % 2 == 0, clickable = true, box = Box(40, y + 40, 140, y + 140)))
            }
        }
        press { name, _ ->
            when {
                name == "Add" -> {
                    got += typed["entry"].orEmpty()
                    typed.clear()
                }

                at == "home" -> go("list")
            }
        }
    },
    Job("a lamp in the living room", want = { if (it.n == 5) emptyList() else listOf("on") }, show = { tap("Living room lamp") }) {
        if (day.n == 5) isRunning = true
        page("home", "My home") {
            bar("My home", "Add")
            line("${19 + day.few}°, ${1 + day.few} lights on", "summary", 230)
            chips("room", 320, listOf("All", "Kitchen", "Bedroom"), "All")
            list(id = "tiles", role = Role.GRID, box = Box(0, 480, 1080, 1500)) {
                listOf("Living room lamp" to isRunning, "Heater" to (day.n % 2 == 0), "Radio" to (day.n % 3 == 0), "Hall" to false).forEachIndexed { k, (t, on) ->
                    val b = Box(30 + k % 2 * 520, 500 + k / 2 * 320, 530 + k % 2 * 520, 800 + k / 2 * 320)
                    group(id = "tile", clickable = true, box = b) {
                        text(t, id = "tile_name", box = Box(b.left + 30, b.top + 140, b.right - 20, b.top + 200))
                        text(if (on) "On" else "Off", id = "tile_state", box = Box(b.left + 30, b.top + 210, b.right - 20, b.top + 260))
                    }
                }
            }
        }
        press { _, row ->
            if (row == "Living room lamp") {
                got += if (isRunning) "off" else "on"
                answer { isRunning = true }
            }
        }
    },
    // The page doesn't change. Only a word flies by at the bottom, and that isn't told to anybody.
    Job("scene Good night", want = one("Good night"), show = { tap("Good night") }) {
        page("home", "My home") {
            bar("Scenes", "Add")
            rows("scene", 300, listOf(listOf("Good morning", "4 devices"), listOf("Good night", "6 devices"), listOf("Away", "9 devices")))
            nav("Scenes", "Rooms", "Scenes", "Me")
        }
        page("other", "My home") {
            bar("Rooms")
            rows("room", 300, listOf(listOf("Kitchen", "${19 + day.few}°"), listOf("Bedroom", "18°")))
            nav("Rooms", "Rooms", "Scenes", "Me")
        }
        press { name, row ->
            if (name == "Scenes") {
                go("home")
            } else if (row != null && at == "home") {
                got += row
            }
        }
    },
    // The newest photo is another one every day, and it is called by its time.
    // The same here: this photo, or the newest one? After two days with the first one it has to be clear.
    Job("newest photo to Anna", fair = setOf(1, 2), newest = true, want = one("Anna: photo"), show = {
        touch("photo", false) { l, i -> l.rowOf(i)?.second == i }
        tap("Share")
        tap("Anna")
        tap("Send")
    }) {
        page("home", "Photos") {
            bar("Photos", "Select")
            list(id = "photos", role = Role.GRID, box = Box(0, 300, 1080, 1800)) {
                for (k in 0 until 9) {
                    val b = Box(k % 3 * 360, 300 + k / 3 * 360, k % 3 * 360 + 350, 650 + k / 3 * 360)
                    row(id = "photo", description = "Photo taken on ${Day(day.n - k).long}, 9:4${k % 10}", box = b) { }
                }
            }
        }
        page("photo", "Photos") {
            line(day.long, "taken", 120)
            icon("Share", id = "share", box = Box(100, 2200, 220, 2320))
            icon("Delete", id = "delete", box = Box(800, 2200, 920, 2320))
        }
        page("share", "Share") {
            line("Share with", "share_title", 120)
            rows("target", 300, (if (day.n % 2 == 0) listOf("Anna", "Boris", "Carl") else listOf("Boris", "Anna", "Carl")).map { listOf(it) })
            if (this@Job["who"] != null) button("Send", id = "send", box = Box(780, 2200, 1040, 2330))
        }
        press { name, row ->
            when {
                at == "home" -> go("photo")

                name == "Share" -> go("share")

                name == "Send" -> {
                    got += "${this["who"]}: photo"
                    go("photo")
                }

                at == "share" -> this["who"] = row.orEmpty()
            }
        }
    },
    Job("daily report by mail", want = one("boss@work.com, Report, All done"), show = {
        tap("Compose")
        type("boss@work.com", "to")
        type("Report", "subject")
        type("All done", "body")
        tap("Send")
    }) {
        page("home", "Mail") {
            bar("Inbox", "Search")
            rows("mail", 300, (0..4).map { listOf("Sender ${day.many + it}", "About thing ${day.n * 7 + it}", if (it == 0) "9:0${day.n}" else "Dec ${24 - it}") })
            button("Compose", id = "compose", box = Box(740, 1720, 1040, 1850))
            nav("Mail", "Mail", "Meet", badge = day.few)
        }
        page("new", "Mail") {
            bar("New message", "Send", "Attach")
            for ((k, f) in listOf("to" to "To", "subject" to "Subject", "body" to "Write a message").withIndex()) {
                field(
                    hint = f.second,
                    id = f.first,
                    text = typed[f.first],
                    box = Box(
                        160,
                        280 + k * 140,
                        1040,
                        400 + k * 140,
                    ),
                )
            }
        }
        press { name, _ ->
            when (name) {
                "Compose" -> go("new")

                "Send" -> {
                    got += listOf("to", "subject", "body").joinToString(", ") { typed[it].orEmpty() }
                    typed.clear()
                    go("home")
                }
            }
        }
    },
    Job("an event in the calendar", want = one("Gym"), show = {
        tap("Create")
        type("Gym")
        tap("Save")
    }) {
        page("home", "Calendar") {
            bar(listOf("December", "January")[if (day.n == 7) 1 else 0], "Today")
            chips("day", 240, (-1..2).map { Day(day.n + it).short }, day.short)
            rows("event", 400, listOf(listOf("Dentist", "9:00 - 9:30"), listOf("Lunch ${day.n}", "12:00 - 13:00")))
            icon("Create", id = "fab", box = Box(880, 1720, 1040, 1850))
        }
        page("new", "Calendar") {
            icon("Cancel", id = "cancel", box = Box(20, 90, 140, 210))
            button("Save", id = "save", box = Box(840, 90, 1060, 210))
            field(hint = "Add title", id = "title", text = typed["title"], box = Box(40, 260, 1040, 380))
            chips("kind", 420, listOf("Event", "Task", "Birthday"), "Event")
            switchRow("All day", checked = false, id = "all_day", box = Box(0, 560, 1080, 700))
            button("${day.short}, ${9 + day.n}:00", id = "from", box = Box(40, 720, 520, 840))
            button("${day.short}, ${10 + day.n}:00", id = "until", box = Box(560, 720, 1040, 840))
            button("30 minutes before", id = "remind", box = Box(40, 860, 700, 980))
        }
        press { name, _ ->
            when (name) {
                "Create" -> go("new")

                "Save" -> {
                    got += typed["title"].orEmpty()
                    typed.clear()
                    go("home")
                }
            }
        }
    },
    // The way that is chosen says how long it takes today.
    Job("the way home", want = one("Start"), show = {
        tap("Home")
        tap("Start")
    }) {
        page("home", "Maps") {
            field(hint = "Search here", id = "search", box = Box(40, 100, 1040, 230))
            chips("shortcut", 260, listOf("Home", "Work", "Petrol", "Food"), null)
            icon("My location", id = "locate", box = Box(900, 1760, 1040, 1900))
            nav("Explore", "Explore", "You", "Contribute", badge = day.few)
        }
        page("way", "Maps") {
            bar("Your location to Home")
            val m = 21 + day.n * 3
            chips("mode", 260, listOf("Car, $m min", "Bus, ${m + 14} min", "Walk, 1 h $m min"), "Car, $m min", width = 330)
            rows("route", 1_300, listOf(listOf("$m min", "Fastest way, ${11 + day.n} km"), listOf("${m + 4} min", "Along the river")))
            button("Start", id = "start", box = Box(60, 2_200, 520, 2_330))
            button("Steps", id = "steps", box = Box(560, 2_200, 1_000, 2_330))
        }
        page("drive", "Maps") { line("Turn left in ${day.many} m", "next", 150) }
        press { name, _ ->
            when (name) {
                "Home" -> go("way")

                "Start" -> {
                    got += name
                    go("drive")
                }
            }
        }
    },
    Job("mood diary", fair = setOf(3, 5), want = one("Good"), show = {
        tap("Good")
        tap("Save")
    }) {
        page("home", "Mood") {
            bar("How are you?")
            line("${day.hello}, it is ${day.long}", "hello", 230)
            chips("mood", 400, listOf("Great", "Good", "Okay", "Bad"), this@Job["mood"])
            chips("doing", 700, listOf("Work", "Family", "Sport", "Rest"), listOf("Work", "Family", "Sport", "Rest")[day.n % 4].takeIf { day.n == 3 || day.n == 5 })
            button("Save", id = "save", box = Box(60, 1_700, 1_020, 1_840))
            if (got.isNotEmpty()) line("Saved. ${day.many} days in a row", "saved", 1_500)
            nav("Today", "Today", "Year")
        }
        press { name, _ ->
            if (name == "Save") {
                got += this["mood"].orEmpty()
            } else if (name in listOf("Great", "Good", "Okay", "Bad")) {
                this["mood"] = name
            }
        }
    },
    Job("parking disc", want = one("set"), show = {
        tap("I just parked")
        tap("OK")
    }) {
        page("home", "Parking") {
            bar("Parking disc")
            line(if (got.isEmpty()) "Not parked" else "Arrived at ${8 + day.n}:30", "state", 300)
            big("I just parked")
        }
        page("ask", "Parking") {
            line("Set the disc to ${8 + day.n}:30?", "question", 300)
            chips("round", 500, listOf("Half hour", "Quarter", "Exact"), "Half hour", checkable = true)
            button("Cancel", id = "cancel", box = Box(360, 2050, 660, 2190))
            button("OK", id = "ok", box = Box(700, 2050, 1000, 2190))
        }
        press { name, _ ->
            when (name) {
                "I just parked" -> go("ask")

                "OK" -> {
                    got += "set"
                    go("home")
                }
            }
        }
    },
    Job("go on reading", onlyLooks = true, want = one("read"), show = { touch("on", false) { l, i -> l.face(i).name?.startsWith("Continue reading") == true } }) {
        page("home", "Books") {
            bar(day.hello)
            text("The long way ${if (day.n < 4) "home" else "north"}", id = "book_title", box = Box(60, 400, 900, 470))
            big("Continue reading, ${30 + day.n * 4}%")
            line("Goal: ${day.few} of 20 minutes", "goal", 1_300)
            nav("Home", "Home", "Library", "Store")
        }
        page("other", "Books") {
            bar("Store")
            rows("offer", 300, listOf(listOf("New this week", "20 books"), listOf("For you", "${day.many}")))
            nav("Store", "Home", "Library", "Store")
        }
        page("book", "Books") { line("Page ${120 + day.n * 9}", "page", 2_200) }
        press { name, _ ->
            if (name == "Home") {
                go("home")
            } else if (name.startsWith("Continue")) {
                got += "read"
                go("book")
            }
        }
    },
    Job("sync the step counter", want = one("Sync"), show = { tap("Sync") }) {
        page("home", "Steps") {
            bar("Steps", "Sync")
            line("${3_000 + day.n * 771} steps", "steps", 500)
            line(if (isRunning) "Synced just now" else "Synced ${day.many} hours ago", "synced", 600)
            if (this@Job["busy"] == "yes") spinner()
            nav("Today", "Today", "Challenges", "Me", badge = day.few)
        }
        page("other", "Steps") {
            bar("Challenges")
            nav("Challenges", "Today", "Challenges", "Me")
        }
        press { name, _ ->
            when (name) {
                "Today" -> go("home")

                "Sync" -> {
                    got += name
                    this["busy"] = "yes"
                    answer {
                        this["busy"] = "no"
                        isRunning = true
                    }
                }
            }
        }
    },
    Job("check in at work", want = one("in"), show = {
        tap("Check in")
        tap("Confirm")
    }) {
        var asks = false
        page("home", "Work time") {
            bar(day.hello)
            line(day.long, "date", 230)
            line(if (isRunning) "Working since 8:5${day.n}" else "Not working", "state", 330)
            big(if (isRunning) "Check out" else "Check in")
            nav("Today", "Today", "Month", "Leave")
            if (asks) {
                window(title = "Check in?", box = Box(90, 800, 990, 1500)) {
                    text("Check in at the office?", id = "message", box = Box(140, 850, 900, 910))
                    text("It is 8:5${day.n}", id = "time", box = Box(140, 950, 900, 1010))
                    button("Cancel", id = "button2", box = Box(300, 1300, 600, 1420))
                    button("Confirm", id = "button1", box = Box(640, 1300, 940, 1420))
                }
            }
        }
        page("other", "Work time") {
            bar("Month")
            line("${day.many * 8} hours", "sum", 300)
            nav("Month", "Today", "Month", "Leave")
        }
        press { name, _ ->
            when (name) {
                "Today" -> go("home")

                "Check in" -> after(day.turn) { asks = true }

                "Check out" -> got += "out"

                "Confirm" -> {
                    got += "in"
                    asks = false
                    answer { isRunning = true }
                }
            }
        }
    },
    Job("lesson of the day", onlyLooks = true, want = one("lesson"), show = { tap("Start lesson 13") }) {
        page("home", "Words") {
            bar("Streak ${day.many}")
            line("Unit ${2 + day.n / 4}: Travel", "unit", 300)
            big("Start lesson ${13 + day.n}")
            nav("Learn", "Learn", "Friends", "Me", badge = day.few)
        }
        page("lesson", "Words") {
            line("Translate this", "task", 300)
            big("Check", id = "check", top = 2_000)
        }
        press { name, _ ->
            if (name.startsWith("Start lesson")) {
                got += "lesson"
                go("lesson")
            }
        }
    },
    Job("cards to repeat", onlyLooks = true, want = one("cards"), show = { tap("Repeat 25 cards") }) {
        page("home", "Cards") {
            bar("Cards")
            line("Spanish", "deck", 300)
            big("Repeat ${25 + day.n * 3} cards")
        }
        page("card", "Cards") {
            line("la casa", "front", 600)
            big("Show answer", id = "show", top = 2_000)
        }
        press { name, _ ->
            if (name.startsWith("Repeat")) {
                got += "cards"
                go("card")
            }
        }
    },
    Job("workout plan", onlyLooks = true, want = one("workout"), show = { tap("Start day 13") }) {
        page("home", "Fit") {
            bar(day.hello)
            line("30 days for beginners", "plan", 300)
            line("${day.n + 12} of 30 done", "progress", 400)
            big("Start day ${13 + day.n}")
        }
        page("work", "Fit") { line("Get ready", "ready", 600) }
        press { name, _ ->
            if (name.startsWith("Start")) {
                got += "workout"
                go("work")
            }
        }
    },
    Job("daily meditation", want = one("begin"), show = {
        tap("Daily calm")
        tap("Begin")
    }) {
        page("home", "Calm") {
            line("${day.hello}, Alex", "hello", 120)
            rows("card", 300, listOf(listOf("Daily calm", "${day.long}: number ${day.many}"), listOf("Sleep story", "${20 + day.few} min")))
            nav("Home", "Home", "Sleep", "Music")
        }
        page("card", "Calm") {
            bar("Daily calm")
            line("About thing number ${day.many}", "topic", 300)
            chips("length", 500, listOf("5 min", "10 min", "20 min"), "10 min")
            chips("voice", 700, listOf("Tamara", "Jeff"), "Tamara")
            big("Begin", top = 1_800)
        }
        page("play", "Calm") { line("Close your eyes", "now", 900) }
        press { name, _ ->
            if (name == "Begin") {
                got += "begin"
                go("play")
            } else if (at == "home") {
                go("card")
            }
        }
    },
    Job("vitamin taken", want = one("Vitamin D"), show = { tapIn("Vitamin D", "Take") }) {
        page("home", "Pills") {
            bar(day.long, "Add")
            val pills = listOf("Vitamin D", "Iron", "Omega").let { if (day.n % 3 == 1) it.reversed() else it }
            rows("pill", 300, pills.map { listOf(it, "8:00, 1 pill") }) { k, y ->
                button(if (pills[k] == "Vitamin D" && isRunning || pills[k] == "Iron" && day.n % 2 == 0) "Taken" else "Take", id = "take", box = Box(820, y + 40, 1040, y + 140))
            }
        }
        press { name, row ->
            if (name == "Take") {
                got += row.orEmpty()
                answer { isRunning = true }
            }
        }
    },
    Job("listen to the news", want = one("listen"), show = {
        tap("Top stories today")
        tap("Listen")
    }) {
        page("home", "News") {
            bar("News", "Search")
            line(day.long, "date", 230)
            rows("story", 320, listOf(listOf("Top stories today", "${5 + day.few} stories"), listOf("Headline ${day.many}", "Politics"), listOf("Headline ${day.many + 1}", "Sport")))
        }
        page("top", "News") {
            bar("Top stories")
            line("Updated at ${6 + day.n}:00", "updated", 230)
            icon("Listen", id = "listen", box = Box(900, 260, 1040, 400))
            rows("story", 420, listOf(listOf("Headline ${day.many}", "Politics"), listOf("Headline ${day.many + 1}", "Sport")))
        }
        press { name, _ ->
            if (name == "Listen") {
                got += "listen"
                answer { isRunning = true }
            } else if (at == "home") {
                go("top")
            }
        }
    },
    // The station of yesterday is still marked as chosen when the app opens, but nothing plays.
    Job("radio station", want = one("Jazz FM"), show = { tap("Jazz FM") }) {
        val marked = day.n > 0
        page("home", "Radio") {
            bar("My stations", "Add")
            rows("station", 300, listOf(listOf("Rock 101", "Rock"), listOf("Jazz FM", "Song number ${day.many}"), listOf("News radio", "Talk"))) { k, y ->
                if (k == 1 && (marked || isRunning)) icon("Playing", id = "bars", clickable = false, box = Box(940, y + 40, 1030, y + 130))
            }
            if (isRunning) {
                line("Now on air: Jazz FM", "player", 2_050)
            } else if (marked) {
                line("Paused: Jazz FM", "player", 2_050)
            }
        }
        press { _, row ->
            if (row != null) {
                got += row
                answer { isRunning = true }
            }
        }
    },
    Job("do not disturb on", want = one("on"), show = { tap("Do not disturb") }) {
        page("home", "Settings") {
            bar("Sound")
            line("Next alarm ${day.short}, 6:30", "next", 230)
            list(id = "settings", box = Box(0, 320, 1080, 1000)) {
                switchRow("Do not disturb", isRunning, id = "dnd", box = Box(0, 330, 1080, 500))
                switchRow("Vibrate", day.n % 2 == 0, id = "vibrate", box = Box(0, 510, 1080, 680))
            }
        }
        press { _, _ ->
            isRunning = !isRunning
            got += if (isRunning) "on" else "off"
        }
    },
    Job("when does my bus come", onlyLooks = true, want = one("Line 12"), show = { tap("Line 12 to Centre") }) {
        page("home", "Bus") {
            bar("Favourites", "Edit")
            rows("line", 300, listOf(listOf("Line 12 to Centre", "in ${2 + day.few} min"), listOf("Line 7 to Harbour", "in ${9 + day.few} min")))
        }
        page("bus", "Bus") {
            bar("Line 12 to Centre")
            rows("time", 300, (0..4).map { listOf("in ${2 + day.few + it * 10} min", "On time") }, clickable = false)
        }
        press { _, _ ->
            if (at == "home") {
                got += "Line 12"
                go("bus")
            }
        }
    },
    Job("robot cleans the kitchen", fair = setOf(5), want = { listOf(if (it.n == 5) "Kitchen Turbo" else "Kitchen Quiet") }, show = {
        tap("Kitchen")
        tap("Start")
    }) {
        page("home", "Robot") {
            bar("Robot", "Map")
            line("Battery ${100 - day.n * 3}%, last cleaned ${Day(day.n - 1).short}", "battery", 230)
            chips("room", 400, listOf("Kitchen", "Bath", "Hall"), this@Job["room"])
            chips("mode", 700, listOf("Quiet", "Normal", "Turbo"), if (day.n == 5) "Turbo" else "Quiet")
            big(if (isRunning) "Pause" else "Start", top = 1_800)
        }
        press { name, _ ->
            when (name) {
                "Start" -> {
                    got += "${this["room"]} ${"Quiet".takeIf { day.n != 5 || this["mode"] == "Quiet" } ?: "Turbo"}"
                    answer { isRunning = true }
                }

                "Pause" -> got += "pause"

                "Kitchen", "Bath", "Hall" -> this["room"] = name
            }
        }
    },
    Job("coffee", want = one("Espresso"), show = {
        tap("Espresso")
        tap("Brew")
    }) {
        page("home", "Coffee") {
            bar(day.hello)
            line(if (day.n % 2 == 0) "Ready" else "Heating up", "state", 230)
            list(id = "drinks", role = Role.GRID, box = Box(0, 380, 1080, 1100)) {
                listOf("Espresso", "Cappuccino", "Americano", "Tea water").forEachIndexed { k, t ->
                    val b = Box(30 + k % 2 * 520, 400 + k / 2 * 330, 530 + k % 2 * 520, 710 + k / 2 * 330)
                    group(id = "drink", clickable = true, box = b) { text(t, id = "drink_name", box = Box(b.left + 30, b.top + 200, b.right - 20, b.top + 260)) }
                }
            }
        }
        page("cup", "Coffee") {
            bar("Espresso")
            chips("size", 400, listOf("40 ml", "80 ml"), "40 ml", checkable = true)
            chips("strength", 600, listOf("Mild", "Strong"), "Strong", checkable = true)
            line("Beans: ${90 - day.n * 5}%", "beans", 800)
            big("Brew", top = 1_800)
        }
        page("brews", "Coffee") {
            bar("Espresso")
            line("Brewing", "now", 800)
            button("Stop", id = "stop", box = Box(60, 1_800, 1_020, 1_940))
        }
        press { name, row ->
            if (name == "Brew") {
                got += "Espresso"
                go("brews")
            } else if (name == "Stop") {
                got += "stop"
            } else if (row == "Espresso") {
                go("cup")
            }
        }
    },
    Job("a diaper in the baby diary", want = one("Wet"), show = {
        tap("Diaper")
        tap("Wet")
        tap("Save")
    }) {
        page("home", "Baby") {
            bar("Mia, ${3 + day.n / 7} months")
            chips("add", 260, listOf("Feeding", "Diaper", "Sleep"), null, width = 340)
            rows("entry", 420, (0..3).map { listOf("Diaper", "${1 + it} h ${day.few} min ago") })
        }
        page("new", "Baby") {
            bar("Diaper")
            button("Today, ${8 + day.n}:12", id = "time", box = Box(60, 260, 700, 380))
            chips("kind", 420, listOf("Wet", "Dirty", "Both", "Dry"), this@Job["kind"])
            field(hint = "Note", id = "note", box = Box(40, 600, 1040, 800))
            big("Save", top = 1_800)
        }
        press { name, _ ->
            when (name) {
                "Diaper" -> if (at == "home") go("new")

                "Save" -> {
                    got += this["kind"].orEmpty()
                    go("home")
                }

                "Wet", "Dirty", "Both", "Dry" -> this["kind"] = name
            }
        }
    },
    Job("coffee in the expenses", fair = setOf(3), want = one("4.50 Coffee"), show = {
        tap("Add")
        type("4.50")
        tap("Coffee")
        tap("Save")
    }) {
        page("home", "Wallet book") {
            bar(listOf("December", "January")[if (day.n == 7) 1 else 0])
            line("Spent ${day.many * 11}.${day.n}0", "sum", 230)
            rows("entry", 320, (0..3).map { listOf("Coffee", Day(day.n - it).short) })
            icon("Add", id = "fab", box = Box(880, 1720, 1040, 1850))
        }
        page("new", "Wallet book") {
            bar("New entry")
            field(hint = "0.00", id = "amount", text = typed["amount"], box = Box(40, 260, 1040, 400))
            chips("day", 440, listOf("Yesterday", "Today"), "Today")
            chips("category", 700, listOf("Coffee", "Food", "Bus", "Home"), this@Job["cat"])
            chips("from", 1_000, listOf("Cash", "Card"), if (day.n == 3) "Card" else "Cash")
            big("Save", top = 1_800)
        }
        press { name, _ ->
            when (name) {
                "Add" -> go("new")

                "Save" -> {
                    got += "${typed["amount"]} ${this["cat"]}"
                    go("home")
                }

                "Coffee", "Food", "Bus", "Home" -> if (at == "new") this["cat"] = name
            }
        }
    },
    Job("sleep tracker", want = one("Start sleep"), show = { tap("Start sleep") }) {
        simple("Sleep", "Start sleep", "Wake up", { it.long }, { "Last night: ${6 + it.few / 3} h ${it.many} min" }) {
            chips("sound", 1_300, listOf("Rain", "Sea", "Fan"), "Rain")
        }
    },
    Job("I'm home", want = one("home"), show = { tap("I'm home") }) {
        page("home", "Family") {
            bar("Family", "Map")
            rows("person", 300, listOf(listOf("Mum", "At work, ${day.many} min ago"), listOf("Dad", "Battery ${90 - day.n}%")))
            big("I'm home")
            if (got.isNotEmpty()) line("Everybody knows now", "note", 1_300)
        }
        press { name, _ -> if (name == "I'm home") got += "home" }
    },
    Job("record a note by voice", want = one("Record"), show = { tap("Record") }) {
        simple("Recorder", "Record", "Stop", { "Recording ${it.many}" }, { "${it.few} new" })
    },
    Job("plants are watered", want = one("watered"), show = {
        tap("Water all")
        tap("Yes")
    }) {
        var asks = false
        page("home", "Plants") {
            bar("My plants")
            line("${2 + day.few} plants are thirsty", "thirsty", 230)
            big("Water all")
            if (got.isNotEmpty()) line("Everybody is happy", "happy", 1_300)
            if (asks) {
                window(title = "Plants", box = Box(90, 800, 990, 1500)) {
                    text("Did you water ${2 + day.few} plants?", id = "message", box = Box(140, 850, 900, 910))
                    button("No", id = "button2", box = Box(300, 1300, 600, 1420))
                    button("Yes", id = "button1", box = Box(640, 1300, 940, 1420))
                }
            }
        }
        press { name, _ ->
            if (name == "Water all") {
                after(day.turn) { asks = true }
            } else if (name == "Yes") {
                got += "watered"
                asks = false
            }
        }
    },
    Job("a task for today", fair = setOf(5), want = one("Call mum"), show = {
        tap("Add task")
        type("Call mum")
        tap("Save")
    }) {
        page("home", "Tasks") {
            bar("Today", "More options")
            line(day.long, "date", 220)
            rows("task", 320, listOf(listOf("Thing ${day.many}", "Overdue"), listOf("Thing ${day.many + 1}", "Today"))) { k, y ->
                node(Node(role = Role.CHECKBOX, viewId = "com.chat:id/check", checkable = true, checked = k == day.n % 2, clickable = true, box = Box(40, y + 40, 140, y + 140)))
            }
            icon("Add task", id = "fab", box = Box(880, 1720, 1040, 1850))
        }
        page("new", "Tasks") {
            field(hint = "What is to do?", id = "name", text = typed["name"], box = Box(40, 1_200, 1040, 1_330))
            chips("when", 1_360, listOf("Today", "Tomorrow", "Next week"), "Today")
            chips("list", 1_500, listOf("Inbox", "Home", "Work"), if (day.n == 5) "Work" else "Inbox")
            button("Save", id = "save", box = Box(840, 1_640, 1040, 1_770))
        }
        press { name, _ ->
            when (name) {
                "Add task" -> go("new")

                "Save" -> {
                    got += typed["name"].orEmpty()
                    typed.clear()
                    go("home")
                }
            }
        }
    },
    // A minute long the page only says how far it is.
    Job("back up now", want = one("Back up now"), show = { tap("Back up now") }) {
        page("home", "Backup") {
            bar("Backup")
            line(if (isRunning) "Last backup: just now" else "Last backup: ${Day(day.n - 1).long}", "last", 230)
            line("${1 + day.n}.${day.many} GB used", "used", 330)
            switchRow("Only over Wi-Fi", checked = true, id = "wifi", box = Box(0, 450, 1080, 620))
            if (this@Job["busy"] == "yes") spinner()
            button("Back up now", id = "main_button", enabled = this@Job["busy"] != "yes", box = Box(60, 1000, 1020, 1140))
        }
        press { name, _ ->
            if (name == "Back up now") {
                got += name
                this["busy"] = "yes"
                after(20_000L + day.n * 3_000) {
                    this["busy"] = "no"
                    isRunning = true
                }
            }
        }
    },
    Job("all mails read", want = one("read"), show = {
        tap("More options")
        tap("Mark all as read")
    }) {
        var menu = false
        page("home", "Mail") {
            bar("Inbox (${day.many})", "More options")
            rows("mail", 300, (0..4).map { listOf("Sender ${day.many + it}", "About thing ${day.n * 7 + it}") })
            if (got.isNotEmpty()) line("All read", "note", 2_050)
            if (menu) {
                window(box = Box(500, 100, 1060, 600)) {
                    list(id = "menu", box = Box(500, 100, 1060, 600)) {
                        for ((k, t) in listOf("Refresh", "Mark all as read", "Settings").withIndex()) {
                            row(id = "item", box = Box(500, 110 + k * 150, 1060, 250 + k * 150)) {
                                text(
                                    t,
                                    id = "title",
                                    box = Box(
                                        540,
                                        150 + k * 150,
                                        1000,
                                        210 + k * 150,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
        press { name, row ->
            if (name == "More options") {
                after(day.turn) { menu = true }
            } else if (row == "Mark all as read") {
                got += "read"
                menu = false
            }
        }
    },
    Job("daily coins", want = one("claimed"), show = { tap("Claim 20 coins") }) {
        page("home", "Game") {
            bar("Rewards")
            line("Day ${1 + day.n % 7} of 7", "day", 230)
            big("Claim ${20 + day.n * 5} coins")
            if (isRunning) line("Come back tomorrow", "bye", 1_300)
        }
        press { name, _ ->
            if (name.startsWith("Claim")) {
                got += "claimed"
                answer { isRunning = true }
            }
        }
    },
    Job("television on", want = one("Power"), show = { tap("Power") }) {
        page("home", "Remote") {
            bar("Living room TV")
            listOf("Power", "Mute", "Up", "Down", "Left", "Right").forEachIndexed { k, t ->
                icon(
                    t,
                    id = t.lowercase(),
                    box = Box(
                        100 + k % 3 * 320,
                        400 + k / 3 * 300,
                        300 + k % 3 * 320,
                        600 + k / 3 * 300,
                    ),
                )
            }
        }
        press { name, _ -> got += name }
    },
    Job("walk with the dog", want = one("Start walk"), show = { tap("Start walk") }) {
        simple("Dog", "Start walk", "Finish", { "Rex, ${it.hello.lowercase()}" }, { "${it.few} walks today" }, { "It is ${it.n - 3}° outside" })
    },
    Job("reminder through a template", want = one("Bins"), show = {
        tap("Templates")
        tap("Bins")
        tap("Set")
    }) {
        page("home", "Remind me") {
            bar("Reminders")
            rows("reminder", 300, listOf(listOf("Pay rent", "Jan 1"), listOf("Thing ${day.many}", "Tomorrow")))
            button("Templates", id = "templates", box = Box(60, 1_720, 500, 1_850))
        }
        page("templates", "Remind me") {
            bar("Templates")
            rows("template", 300, listOf(listOf("Water plants", "Every 3 days"), listOf("Bins", "Tonight at 20:00"), listOf("Laundry", "Tomorrow")))
        }
        page("set", "Remind me") {
            bar("Bins")
            button("${day.long}, 20:00", id = "when", box = Box(60, 300, 1_000, 420))
            chips("again", 500, listOf("Once", "Daily", "Weekly"), "Once")
            button("Set", id = "set", box = Box(700, 2050, 1000, 2190))
        }
        press { name, row ->
            when {
                name == "Templates" -> go("templates")

                name == "Set" -> {
                    got += "Bins"
                    go("home")
                }

                at == "templates" && row == "Bins" -> go("set")
            }
        }
    },
    Job("look at the rain", onlyLooks = true, want = one("rain"), show = { tap("Rain") }) {
        page("home", "Weather") {
            bar("Berlin")
            line("${day.n - 2}°, ${if (day.n % 2 == 0) "snow" else "cloudy"}", "now", 300)
            rows("hour", 500, (1..4).map { listOf("${(8 + it + day.n) % 24}:00", "${day.n - it}°") })
            nav("Today", "Today", "Rain", "Week")
        }
        page("rain", "Weather") {
            bar("Rain")
            line("No rain for ${day.many} hours", "rain", 300)
            nav("Rain", "Today", "Rain", "Week")
        }
        press { name, _ ->
            if (name == "Rain") {
                got += "rain"
                go("rain")
            }
        }
    },
)
