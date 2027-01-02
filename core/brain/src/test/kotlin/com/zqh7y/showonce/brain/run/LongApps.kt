package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder

/** Ordinary apps for long tasks. What they show is another thing every day, and so is the page they were left on. */

private fun LongApp.turned(all: List<String>, what: String): List<String> = day.luck("$id $what", all.size).let { all.drop(it) + all.take(it) }

internal fun LongApp.done(what: String) {
    phone.got += "$name: $what"
}

internal fun talky(day: Weather) = LongApp("talky", "Talky", day) {
    val people = listOf("Anna", "Ben", "Mum", "Leo", "Zoe", "Omar", "Ida", "Sam", "Nora", "Felix", "Vera", "Hugo", "Lena", "Karl")
    val said = listOf("See you there", "Did you call?", "What a day", "On the bus", "Look at this", "Good idea", "Not yet", "Maybe on Sunday")
    val mine = HashMap<String, ArrayList<String>>()
    others = listOf(listOf("home", "chat"), listOf("home", "calls"))
    if (day.n > 0) this["who"] = "Felix"
    page("home") {
        bar("Talky", back = false, "Search", "Camera")
        rows("chats", 260, turned(people, "chats").mapIndexed { k, p -> listOf(p, said[(k + day.n) % said.size]) })
        tabs("Chats", "Chats", "Calls", "Me")
    }
    page("calls") {
        bar("Calls", back = false, "Search")
        line("Nobody called since ${day.few + 1} days", 400)
        tabs("Calls", "Chats", "Calls", "Me")
    }
    page("chat") {
        val who = this@LongApp["who"]
        bar(who, back = true, "Call", "Video call")
        val older = (0..3).map { said[(it + day.n + who.length) % said.size] }
        rows("messages", 260, (if (who == "Anna") listOf("Long Street 5, second floor") else emptyList()).plus(older).map { listOf(it) } + mine[who].orEmpty().map { listOf(it, "You") }, bottom = 1350)
        input("Message", "message", 1400, right = 860)
        icon("Send", id = "send", box = Box(900, 1400, 1040, 1530))
    }
    page("sendto", "Send to") {
        bar("Send to", back = true, "Search")
        list(id = "friends", box = Box(0, 260, 1080, 2000)) {
            turned(people.take(8), "friends").forEachIndexed { k, p ->
                row(id = "friend", box = Box(0, 260 + k * 190, 1080, 440 + k * 190)) {
                    text(p, id = "friend_name", box = Box(170, 290 + k * 190, 700, 350 + k * 190))
                    switch(this@LongApp["tick $p"] == "on", id = "tick", role = Role.CHECKBOX, box = Box(900, 290 + k * 190, 1000, 390 + k * 190))
                }
            }
        }
        big("Send", 2050, "send_all")
    }
    press { what, row ->
        when {
            at == "chat" && what == "Send" -> typed["message"]?.takeIf { it.isNotBlank() }?.let { t ->
                done("${this["who"]}: $t")
                mine.getOrPut(this["who"]) { ArrayList() } += t
                typed.remove("message")
            }

            at == "sendto" && what == "Send" -> {
                people.filter { this["tick $it"] == "on" }.forEach {
                    done("$it: ${this["photo"]}")
                    this["tick $it"] = ""
                }
                phone.after(day.turn) {
                    stack.clear()
                    stack += "home"
                    openedFrom?.let { from -> phone.front = from }
                    openedFrom = null
                }
            }

            at == "sendto" && row != null -> this["tick $row"] = if (this["tick $row"] == "on") "" else "on"

            what == "Chats" -> tab("home")

            what == "Calls" -> tab("calls")

            at == "home" && row in people -> {
                this["who"] = row.orEmpty()
                go("chat")
            }
        }
    }
}

internal fun maps(day: Weather) = LongApp("wayfinder", "Wayfinder", day) {
    others = listOf(listOf("home", "search", "place"), listOf("home", "saved"))
    if (day.n > 0) this["place"] = "Old Harbour"
    page("home") {
        button("Search here", id = "search_box", box = Box(60, 110, 1020, 240))
        line("${18 + day.few} degrees, light wind", 320)
        big("Saved places", 1700, "saved")
        tabs("Explore", "Explore", "Go", "Updates")
    }
    page("search", "Search") {
        input("Where to?", "q", 110)
        val q = typed["q"].orEmpty()
        if (!isLoading) {
            val found = if (q.isBlank()) {
                listOf(listOf("Work", "9 minutes"), listOf("Old Harbour", "${20 + day.few} minutes"))
            } else {
                listOf(listOf(q, "${4 + day.few} km"), listOf("$q, garage", "Parking"))
            }
            rows("found", 300, found, bottom = 1400)
        }
    }
    page("place", "Place") {
        bar(this@LongApp["place"], back = true)
        if (isLoading) circle() else line("Open until ${18 + day.few}:00", 500)
        big(if (this@LongApp["kept"] == "yes") "Saved" else "Save", 1500, "save")
        big("Directions", 1700, "directions")
    }
    page("route", "Route") {
        bar("Your way", back = true)
        line("${14 + day.few} minutes", 400)
        big("Start", 1700, "start")
        big("Share the way", 1900, "share")
    }
    page("saved", "Saved places") {
        bar("Saved places")
        rows("places", 300, listOf(listOf("Work", "9 minutes"), listOf("Old Harbour", "Saved in May")))
    }
    enter { id ->
        if (id == "q") {
            this["place"] = typed["q"].orEmpty()
            this["kept"] = ""
            go("place")
        }
    }
    press { what, row ->
        when (what) {
            "Search here" -> {
                typed.remove("q")
                go("search")
            }

            "Save" -> {
                done("saved ${this["place"]}")
                this["kept"] = "yes"
            }

            "Directions" -> go("route")

            "Start" -> done("way to ${this["place"]}")

            "Saved places" -> go("saved")

            else -> if (row != null) {
                this["place"] = row
                this["kept"] = ""
                go("place")
            }
        }
    }
}

internal fun notes(day: Weather) = LongApp("jotter", "Jotter", day) {
    val all = listOf("Trip list", "Ideas", "Code names", "Shopping", "Garden", "Books", "Recipes", "Work plan", "Gifts", "Numbers", "Songs", "Repairs")
    others = listOf(listOf("home", "note"), listOf("shared"), listOf("home", "edit"))
    if (day.n > 0) this["note"] = "Books"
    fun inside(n: String) = when (n) {
        "Code names" -> listOf("Blue otter", "Red heron", "Grey fox")
        "Shopping" -> listOf("Oat milk", "Rye bread", "Lemons")
        else -> listOf("Nothing much", "Later more")
    }
    page("home") {
        bar("Jotter", back = false, "Search")
        rows("notes", 260, turned(all, "notes").mapIndexed { k, n -> listOf(n, "Changed ${1 + (k + day.n) % 6} days ago") })
        tabs("All", "All", "Shared", "Bin")
    }
    page("shared") {
        bar("Shared", back = false, "Search")
        rows("notes", 260, listOf(listOf("Team wishes", "By Nora"), listOf("Code names", "By Omar"), listOf("Shopping", "By Mum")))
        tabs("Shared", "All", "Shared", "Bin")
    }
    page("note") {
        bar(this@LongApp["note"], back = true, "Edit", "Pin")
        inside(this@LongApp["note"]).forEachIndexed { k, t -> line(t, 320 + k * 100) }
        line("Seen ${day.many} times", 900)
    }
    page("edit") {
        bar("Edit", back = true)
        input("Write here", "text", 320)
        big("Keep", 1100, "keep")
    }
    press { what, row ->
        when {
            what == "All" -> tab("home")

            what == "Shared" -> tab("shared")

            what == "Edit" -> go("edit")

            what == "Pin" -> done("pinned ${this["note"]}")

            what == "Keep" -> {
                done("note ${typed.remove("text")}")
                back()
            }

            row != null -> {
                this["note"] = row
                go("note")
            }
        }
    }
}

internal fun finder(day: Weather) = LongApp("shelf", "Shelf", day) {
    others = listOf(listOf("home", "results"), listOf("list"), listOf("home", "results", "item"))
    if (day.n > 0) {
        this["q"] = "lamp"
        this["item"] = "Lamp two"
    }
    page("home") {
        bar("Shelf", back = false)
        input("What are you looking for?", "q", 260)
        line(day.hello, 450)
        rows("fresh", 560, (1..5).map { listOf("New find ${day.many + it}", "Just in") })
        tabs("Find", "Find", "My list", "Profile")
    }
    page("results", "Results") {
        bar("Found", back = true, "Filter")
        if (isLoading) {
            circle()
        } else {
            val q = this@LongApp["q"]
            val more = (1..day.few).map { listOf("$q number $it", "Today only") }
            rows("finds", 300, listOf(listOf(q, "The very one")) + more + listOf(listOf("$q small", "Nearly the same"), listOf("$q set", "Three of them")))
        }
    }
    page("item", "Item") {
        bar(this@LongApp["item"], back = true, "Heart")
        line("Seen by ${day.many} people", 400)
        big(if (this@LongApp["in ${this@LongApp["item"]}"] == "yes") "On your list" else "Put on my list", 1500, "add")
    }
    page("list", "My list") {
        bar("My list", back = false)
        line("${day.few + 2} things", 300)
        big("Show it to everybody at home", 1700, "ready")
        tabs("My list", "Find", "My list", "Profile")
    }
    enter {
        this["q"] = typed["q"].orEmpty()
        go("results")
    }
    press { what, row ->
        when {
            what == "Find" -> tab("home")

            what == "My list" -> tab("list")

            what == "Put on my list" -> {
                done("added ${this["item"]}")
                this["in ${this["item"]}"] = "yes"
            }

            what == "Show it to everybody at home" -> done("showed the list")

            what == "Heart" -> done("heart ${this["item"]}")

            row != null -> {
                this["item"] = row
                go("item")
            }
        }
    }
}

internal fun gallery(day: Weather) = LongApp("frames", "Frames", day) {
    others = listOf(listOf("albums"), listOf("home", "photo"), listOf("albums", "album"))
    if (day.n > 0) {
        this["photo"] = "Cat on the roof"
        this["album"] = "Camera"
    }
    fun photos(a: String) = when (a) {
        "Harbour" -> listOf("Boat at dawn", "Boat at noon", "Gulls", "The lighthouse", "Fish market")
        else -> (1..9).map { "Photo ${day.many + it}" }
    }
    page("home") {
        bar("Frames", back = false, "Search")
        rows("photos", 260, photos("").map { listOf(it, "Today") })
        tabs("Photos", "Photos", "Albums", "Shared")
    }
    page("albums") {
        bar("Albums", back = false, "New album")
        rows("albums", 260, listOf("Camera", "Harbour", "Screenshots", "Winter").map { listOf(it, "${day.many + it.length} photos") })
        tabs("Albums", "Photos", "Albums", "Shared")
    }
    page("album") {
        bar(this@LongApp["album"], back = true, "Sort")
        rows("photos", 260, photos(this@LongApp["album"]).map { listOf(it, "May") })
    }
    page("photo") {
        bar(this@LongApp["photo"], back = true, "More")
        icon(id = "picture", clickable = false, box = Box(0, 300, 1080, 1900))
        val isLiked = this@LongApp["like ${this@LongApp["photo"]}"] == "yes"
        listOf("Share", if (isLiked) "In favourites" else "Add to favourites", "Edit").forEachIndexed { k, t ->
            button(t, id = "tool_$k", box = Box(20 + k * 350, 2200, 350 + k * 350, 2340))
        }
    }
    page("share", "Share") {
        bar("Share", back = true)
        rows("targets", 300, listOf("Mailbox", "Talky", "Print").map { listOf(it) })
    }
    press { what, row ->
        when {
            what == "Photos" -> tab("home")

            what == "Albums" -> tab("albums")

            what == "Share" -> go("share")

            what == "Add to favourites" -> {
                done("favourite ${this["photo"]}")
                this["like ${this["photo"]}"] = "yes"
            }

            at == "share" && row == "Talky" -> phone.after(day.turn) {
                stack.removeLast()
                phone.toFront("talky")
                phone.app("talky").apply {
                    openedFrom = this@LongApp
                    this["photo"] = this@LongApp["photo"]
                    stack += "sendto"
                }
            }

            at == "albums" && row != null -> {
                this["album"] = row
                go("album")
            }

            row != null -> {
                this["photo"] = row
                go("photo")
            }
        }
    }
}

/** Points for coming by every day. */
internal fun points(day: Weather, id: String, name: String, tab: String, button: String, second: String, closes: String) = LongApp(id, name, day) {
    others = listOf(listOf("gifts"), listOf("me"), listOf("home", "story"))
    page("home") {
        bar(name, back = false, "Search")
        line(day.hello, 260)
        rows("stories", 400, (1..8).map { listOf("Story ${day.many + it}", "${it + day.few} minutes") })
        tabs("Start", "Start", tab, "Me")
    }
    page("story") {
        bar("Story", back = true)
        line("Once upon a time", 400)
    }
    page("gifts") {
        bar(tab, back = false)
        if (isLoading) {
            circle()
        } else {
            line("${day.many * 10} points", 300, "points")
            line("Day ${day.n + 3} in a row", 420, "streak")
            if (this@LongApp["first"] == "yes") big("Come back tomorrow", 700, "claim", enabled = false) else big(button, 700, "claim")
            if (this@LongApp["second"] == "yes") big("Empty until tomorrow", 1000, "chest", enabled = false) else big(second, 1000, "chest")
            line("Ends on Sunday", 1500)
        }
        tabs(tab, "Start", tab, "Me")
        val won = this@LongApp["won"]
        if (won.isNotEmpty()) question("$won points for you", closes)
    }
    page("me") {
        bar("Me", back = false)
        line("Level ${day.few}", 400)
        tabs("Me", "Start", tab, "Me")
    }
    press { what, row ->
        when {
            this["won"].isNotEmpty() -> if (what == closes) this["won"] = ""

            what == button || what == second -> {
                done(what)
                this[if (what == button) "first" else "second"] = "yes"
                phone.after(day.answer) { this["won"] = "${day.many + what.length}" }
            }

            what == "Start" -> tab("home")

            what == tab -> tab("gifts")

            what == "Me" -> tab("me")

            row != null -> go("story")
        }
    }
}

internal fun mail(day: Weather) = LongApp("mailbox", "Mailbox", day) {
    others = listOf(listOf("home", "mail"), listOf("home", "write"))
    if (day.n > 0) this["mail"] = "Invoice 12"
    page("home", "Inbox") {
        bar("Inbox", back = false, "Search")
        val fixed = listOf(listOf("Weekly plan", "Nora"), listOf("Lunch on Friday", "Ben"), listOf("Photos", "Mum"))
        rows("mails", 260, (1..day.luck("mailbox new", 9)).map { listOf("News ${day.many + it}", "Shop") } + fixed.filter { this@LongApp["gone ${it[0]}"] != "yes" })
        icon("Write", id = "write", box = Box(880, 2250, 1040, 2380))
    }
    page("mail", "Mail") {
        bar("", back = true, "Archive", "Mark unread")
        line(this@LongApp["mail"], 260, "subject")
        line("Hello, here it is for day ${day.many}", 400)
        big("Open the plan", 900, "link")
        button("Reply", id = "reply", box = Box(60, 2200, 500, 2340))
    }
    page("write", "New mail") {
        bar("New mail", back = true, "Send")
        input("To", "to", 300)
        input("Text", "body", 500)
    }
    press { what, row ->
        when {
            what == "Write" -> go("write")

            what == "Open the plan" -> phone.after(day.turn) {
                phone.toFront("roamer")
                phone.app("roamer").apply {
                    openedFrom = this@LongApp
                    // A link gets a tab of its own, and "back" closes it.
                    stack.clear()
                    stack += "plan"
                    cameAt = phone.now
                }
            }

            what == "Archive" -> {
                done("archived ${this["mail"]}")
                this["gone ${this["mail"]}"] = "yes"
                back()
            }

            row != null -> {
                this["mail"] = row
                go("mail")
            }
        }
    }
}

internal fun browser(day: Weather) = LongApp("roamer", "Roamer", day) {
    others = listOf(listOf("home", "site"))
    fun ScreenBuilder.top(address: String) {
        field("Search or type an address", id = "url_bar", text = address, box = Box(150, 90, 760, 200))
        icon("${1 + day.luck("tabs", 7)} open tabs", id = "tab_switcher", box = Box(780, 90, 900, 200))
    }
    page("home", "New tab") {
        top("")
        line("Often visited", 500)
        rows("sites", 600, listOf(listOf("Weather"), listOf("Library")), bottom = 1400)
    }
    page("site", "Library") {
        top("library.example")
        group(id = "web", role = Role.WEB, box = Box(0, 220, 1080, 2400)) { text("All the books", box = Box(60, 400, 900, 460)) }
    }
    page("plan", "Plan") {
        top("plan.example")
        group(id = "web", role = Role.WEB, box = Box(0, 220, 1080, 2400)) {
            if (isLoading) {
                circle()
            } else {
                text("The plan for week ${day.many}", box = Box(60, 400, 1000, 460))
                text("Monday to Friday", box = Box(60, 500, 1000, 560))
                button(if (this@LongApp["read"] == "yes") "Thank you" else "I have read it", box = Box(60, 900, 800, 1020))
                button("Details", box = Box(60, 1100, 800, 1220))
            }
        }
    }
    page("details", "Details") {
        top("plan.example/details")
        group(id = "web", role = Role.WEB, box = Box(0, 220, 1080, 2400)) {
            text("All the details", box = Box(60, 400, 1000, 460))
            text("Room ${day.many}", box = Box(60, 500, 1000, 560))
            button("Count me in", box = Box(60, 900, 800, 1020))
        }
    }
    press { what, _ ->
        when (what) {
            "I have read it" -> {
                done("read")
                this["read"] = "yes"
            }

            "Details" -> go("details")

            "Count me in" -> done("in")

            "Library" -> go("site")
        }
    }
}

internal fun todo(day: Weather) = LongApp("ticker", "Ticker", day) {
    others = listOf(listOf("later"), listOf("home", "add"), listOf("home", "task"))
    if (day.n > 0) this["task"] = "Water the plants"
    val new = ArrayList<String>()
    val old = listOf("Water the plants", "Call the bank", "Sweep the yard", "Feed the cat")
    page("home") {
        bar("Today", back = false, "Search")
        line("${day.few + 2} open", 250, "count")
        rows("tasks", 360, (new + old.drop(day.luck("ticker old", 3))).map { listOf(it, if (it in new) "New" else "Since ${day.few + 1} days") }, bottom = 1900)
        button("Add a task", id = "add", box = Box(600, 2020, 1040, 2150))
        tabs("Today", "Today", "Later", "Done")
    }
    page("later") {
        bar("Later", back = false, "Search")
        rows("tasks", 360, listOf(listOf("Paint the door", "In spring"), listOf("Fix the lamp", "Some day")), bottom = 1900)
        button("Add a task", id = "add", box = Box(600, 2020, 1040, 2150))
        tabs("Later", "Today", "Later", "Done")
    }
    page("add", "New task") {
        bar("New task", back = true)
        input("What is to do?", "what", 300)
        chipsOf("when", 520, listOf("Morning", "Noon", "Evening"), this@LongApp["when"])
        big("Save the task", 800, "save")
    }
    page("task", "Task") {
        bar(this@LongApp["task"], back = true, "Share")
        line("Nothing else is written here", 400)
        big("Done with it", 1500, "done")
    }
    press { what, row ->
        when {
            what == "Today" -> tab("home")

            what == "Later" -> tab("later")

            what == "Add a task" -> {
                typed.remove("what")
                this["when"] = ""
                go("add")
            }

            what in setOf("Morning", "Noon", "Evening") -> this["when"] = what

            what == "Save the task" -> {
                done("task ${typed["what"]}${this["when"].let { if (it.isEmpty()) "" else " $it" }}")
                new += typed.remove("what").orEmpty()
                back()
            }

            what == "Done with it" -> {
                done("did ${this["task"]}")
                back()
            }

            row != null -> {
                this["task"] = row
                go("task")
            }
        }
    }
}

internal fun ScreenBuilder.chipsOf(id: String, top: Int, all: List<String>, chosen: String) = all.forEachIndexed { k, c ->
    button(c, id = id, selected = c == chosen, box = Box(60 + k * 320, top, 360 + k * 320, top + 110))
}

internal fun player(day: Weather) = LongApp("tunes", "Tunes", day) {
    others = listOf(listOf("library"), listOf("search"), listOf("home", "song"))
    if (day.n > 0) this["song"] = "Slow rain"
    page("home") {
        bar(day.hello, back = false, "Settings")
        rows("mixes", 300, (1..6).map { listOf("Mix ${(it + day.n) % 6 + 1}", "Made for you") })
        tabs("Home", "Home", "Search", "Library")
    }
    page("search") {
        input("Songs and singers", "q", 110)
        val q = typed["q"].orEmpty()
        if (q.isBlank()) {
            line("Look for something", 400)
        } else if (!isLoading) {
            rows("songs", 300, listOf(listOf(q, "Song"), listOf("$q live", "Song"), listOf("The $q band", "Singer"))) { _, y ->
                icon("More", id = "more", box = Box(920, y + 30, 1040, y + 150))
            }
        }
        tabs("Search", "Home", "Search", "Library")
        if (this@LongApp["menu"].isNotEmpty()) {
            window(box = Box(0, 1500, 1080, 2400)) {
                text(this@LongApp["menu"], id = "menu_title", box = Box(60, 1540, 900, 1610))
                listOf("Play next", "Add to a list", "Share").forEachIndexed { k, t -> button(t, id = "menu_$k", box = Box(40, 1680 + k * 200, 1040, 1840 + k * 200)) }
            }
        }
    }
    page("lists", "Choose a list") {
        bar("Choose a list")
        rows("lists", 300, listOf("New list", "Evening", "Running", "Kitchen").map { listOf(it, "${day.many} songs") })
    }
    page("library") {
        bar("Library", back = false)
        rows("lists", 300, listOf("Evening", "Running", "Kitchen").map { listOf(it, "${day.many} songs") })
        tabs("Library", "Home", "Search", "Library")
    }
    page("song", "Song") {
        bar(this@LongApp["song"])
        big("Play", 1500, "play")
    }
    press { what, row ->
        when {
            this["menu"].isNotEmpty() -> {
                val song = this["menu"]
                this["menu"] = ""
                this["song"] = song
                if (what == "Add to a list") go("lists") else done("$what $song")
            }

            what == "Home" -> tab("home")

            what == "Search" -> tab("search")

            what == "Library" -> tab("library")

            what == "More" -> this["menu"] = row.orEmpty()

            what == "Play" -> done("play ${this["song"]}")

            at == "lists" && row != null -> {
                done("${this["song"]} in $row")
                back()
            }

            row != null -> {
                this["song"] = row
                go("song")
            }
        }
    }
}

/** Everything is counted from the same page, again and again. */
internal fun counter(day: Weather) = LongApp("tally", "Tally", day) {
    others = listOf(listOf("week"), listOf("home", "kinds"))
    page("home") {
        bar("Today", back = false, "Settings")
        listOf("Water", "Coffee", "Walk", "Reading").forEachIndexed { k, t ->
            line(t, 300 + k * 160)
            text("${(this@LongApp[t].toIntOrNull() ?: 0)} of ${k + 2}", box = Box(700, 300 + k * 160, 1000, 362 + k * 160))
        }
        big("Write something down", 1500, "add")
        tabs("Today", "Today", "Week")
    }
    page("kinds", "What was it?") {
        bar("What was it?")
        rows("kinds", 300, listOf("Water", "Coffee", "Walk", "Reading").map { listOf(it) })
    }
    page("much", "How much?") {
        bar(this@LongApp["kind"])
        chipsOf("size", 400, listOf("Little", "Normal", "A lot"), this@LongApp["size"])
        big("Keep it", 900, "keep")
    }
    page("week") {
        bar("Week", back = false)
        line("${day.many} things", 400)
        tabs("Week", "Today", "Week")
    }
    press { what, row ->
        when {
            what == "Today" -> tab("home")

            what == "Week" -> tab("week")

            what == "Write something down" -> go("kinds")

            what in setOf("Little", "Normal", "A lot") -> this["size"] = what

            what == "Keep it" -> {
                done("${this["kind"]} ${this["size"]}")
                this[this["kind"]] = "${(this[this["kind"]].toIntOrNull() ?: 0) + 1}"
                phone.after(day.turn) {
                    stack.clear()
                    stack += "home"
                }
            }

            row != null -> {
                this["kind"] = row
                this["size"] = "Normal"
                go("much")
            }
        }
    }
}

internal fun house(day: Weather) = LongApp("lanterns", "Lanterns", day) {
    others = listOf(listOf("home", "room"), listOf("home", "scenes"))
    val rooms = listOf("Kitchen", "Living room", "Hall", "Bedroom")
    val things = listOf("Lamp", "Heater", "Blinds")
    if (day.n > 0) this["room"] = "Bedroom"
    for (r in rooms) for (t in things) if (day.luck("$r $t", 3) == 1) this["$r $t"] = "on"
    page("home") {
        bar("My home", back = false, "Add a device")
        line("${18 + day.few} degrees inside", 250)
        rows("rooms", 360, rooms.map { r -> listOf(r, "${things.count { this@LongApp["$r $it"] == "on" }} on") })
    }
    page("room") {
        val r = this@LongApp["room"]
        bar(r, back = true, "Settings")
        if (isLoading) circle() else things.forEachIndexed { k, t -> switchRow(t, this@LongApp["$r $t"] == "on", id = "thing", box = Box(40, 300 + k * 200, 1040, 470 + k * 200)) }
    }
    page("scenes", "Scenes") {
        bar("Scenes")
        big("Good night", 400, "night")
    }
    press { what, row ->
        if (at == "room" && what in things) {
            val k = "${this["room"]} $what"
            this[k] = if (this[k] == "on") "" else "on"
            this["$k moved"] = "yes"
        } else if (at == "home" && row in rooms) {
            this["room"] = row.orEmpty()
            go("room")
        }
    }
    atEnd = {
        rooms.flatMap { r -> things.map { "$r $it" } }.mapNotNull {
            if (this["$it moved"] == "yes" || this["$it wanted"] == "yes" && this[it] == "on") "$it ${this[it].ifEmpty { "off" }}" else null
        }
    }
}

internal fun news(day: Weather) = LongApp("courier", "Courier", day) {
    others = listOf(listOf("topics", "topic"), listOf("saved"), listOf("home", "article"))
    if (day.n > 0) {
        this["topic"] = "Money matters"
        this["article"] = "Old story"
    }
    page("home") {
        bar("Courier", back = false, "Search")
        rows("articles", 260, (1..12).map { listOf("Headline ${day.many * 3 + it}", "$it hours ago") })
        tabs("News", "News", "Topics", "Saved")
    }
    page("topics") {
        bar("Topics", back = false)
        rows("topics", 260, turned(listOf("Weather", "Sport", "Science", "Travel", "Music", "Food", "Cities", "Films", "Cars", "Garden", "Health", "Games"), "topics").map { listOf(it) })
        tabs("Topics", "News", "Topics", "Saved")
    }
    page("topic") {
        val t = this@LongApp["topic"]
        bar(t, back = true, if (this@LongApp["follows $t"] == "yes") "Following" else "Follow")
        if (isLoading) circle() else rows("articles", 260, listOf(listOf("$t today", "The short version")) + (1..6).map { listOf("$t ${day.many + it}", "Long read") })
    }
    page("article") {
        bar("", back = true, "Save for later")
        line(this@LongApp["article"], 260, "headline")
        line("It was a day like many others", 400)
    }
    page("saved") {
        bar("Saved", back = false)
        line("${day.few} articles", 300)
        tabs("Saved", "News", "Topics", "Saved")
    }
    press { what, row ->
        when {
            what == "News" -> tab("home")

            what == "Topics" -> tab("topics")

            what == "Saved" -> tab("saved")

            what == "Follow" -> done("follow ${this["topic"]}").also { this["follows ${this["topic"]}"] = "yes" }

            what == "Save for later" -> done("saved ${this["article"]}")

            at == "topics" && row != null -> {
                this["topic"] = row
                go("topic")
            }

            row != null -> {
                this["article"] = row
                go("article")
            }
        }
    }
}
