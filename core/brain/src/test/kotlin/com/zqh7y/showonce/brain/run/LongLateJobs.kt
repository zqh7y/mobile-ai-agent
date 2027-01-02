package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box

/** Folders in folders. Every one of them looks like the one before. */
private val folders = { d: Weather ->
    LongApp("drawers", "Drawers", d) {
        val inside = mapOf(
            "Drawers" to listOf("Papers", "Pictures", "Sounds", "Trips"),
            "Papers" to listOf("House", "School", "Letters"),
            "House" to listOf("Plan.pdf", "Water.pdf", "Garden.pdf"),
            "Trips" to listOf("North", "South"),
            "North" to listOf("Map.pdf", "Train.pdf"),
        )
        others = listOf(listOf("home", "one"), listOf("home", "one", "two"))
        if (d.n > 0) {
            this["one"] = "Trips"
            this["two"] = "North"
        }
        fun folder(page: String, name: () -> String) = page(page) {
            bar(name(), back = page != "home", "Sort", "New folder")
            val news = (1..d.luck("${name()} news", 3)).map { listOf("New file ${d.many + it}.pdf", "Today") }
            rows("files", 260, news + inside[name()].orEmpty().map { listOf(it, if ("." in it) "PDF" else "Folder") })
        }
        folder("home") { "Drawers" }
        folder("one") { this["one"] }
        folder("two") { this["two"] }
        page("file", "File") {
            bar(this@LongApp["file"], back = true, "Star")
            line("Page 1", 600)
            big(if (this@LongApp["kept ${this@LongApp["file"]}"] == "yes") "Kept on this phone" else "Keep on this phone", 1900, "offline")
        }
        press { what, row ->
            when {
                what == "Star" -> done("star ${this["file"]}")

                what == "Keep on this phone" -> {
                    done("kept ${this["file"]}")
                    this["kept ${this["file"]}"] = "yes"
                }

                row != null && "." in row -> {
                    this["file"] = row
                    go("file")
                }

                row != null && at == "home" -> {
                    this["one"] = row
                    go("one")
                }

                row != null -> {
                    this["two"] = row
                    go("two")
                }
            }
        }
    }
}

/** A day with what is planned, and a window in which something new is written. */
private val planner = { d: Weather ->
    LongApp("dayline", "Dayline", d) {
        others = listOf(listOf("week"), listOf("home", "new"))
        val mine = ArrayList<String>()
        page("home") {
            bar("Dayline", back = false, "Search")
            line("${d.few + 1} plans", 260)
            rows("plans", 360, (mine + listOf("Breakfast", "Walk the dog", "Call with Omar").drop(d.luck("plans", 2))).map { listOf(it, "At ${8 + d.few}:30") }, bottom = 1900)
            icon("New plan", id = "new_plan", box = Box(880, 2000, 1040, 2160))
            tabs("Day", "Day", "Week")
        }
        page("week") {
            bar("Week", back = false)
            line("Nothing big this week", 400)
            tabs("Week", "Day", "Week")
        }
        page("new", "New plan") {
            bar("New plan", back = true)
            input("Name", "name", 300)
            input("Place", "place", 480)
            switchRow("All day", this@LongApp["all"] == "on", id = "all_day", box = Box(40, 700, 1040, 850))
            big("Save", 1000, "save")
        }
        press { what, _ ->
            when (what) {
                "Day" -> tab("home")

                "Week" -> tab("week")

                "New plan" -> {
                    typed.clear()
                    this["all"] = ""
                    go("new")
                }

                "All day" -> this["all"] = if (this["all"] == "on") "" else "on"

                "Save" -> {
                    done("plan ${typed["name"]} at ${typed["place"]}${if (this["all"] == "on") ", all day" else ""}")
                    mine += typed["name"].orEmpty()
                    back()
                }
            }
        }
    }
}

/** What to cook: a search, a page with ticks, and a sheet from below. */
private val cook = { d: Weather ->
    LongApp("ladle", "Ladle", d) {
        others = listOf(listOf("home", "dish"), listOf("favourites"))
        if (d.n > 0) this["dish"] = "Bean stew"
        page("home") {
            bar(d.hello, back = false)
            input("Find a dish", "q", 260)
            val q = typed["q"].orEmpty()
            val all = listOf("Onion soup", "Bean stew", "Apple cake", "Rice bowl", "Potato pan")
            val shown = if (q.isBlank()) all.drop(d.luck("dishes", 4)) else all.filter { it.startsWith(q, ignoreCase = true) }
            rows("dishes", 450, shown.map { listOf(it, "${20 + d.few} minutes") })
            tabs("Cook", "Cook", "Favourites", "Me")
        }
        page("favourites") {
            bar("Favourites", back = false)
            line("Nothing here yet", 400)
            tabs("Favourites", "Cook", "Favourites", "Me")
        }
        page("dish", "Dish") {
            bar(this@LongApp["dish"], back = true, "Share")
            listOf("Onions", "Butter", "Bread").forEachIndexed { k, t ->
                switchRow(t, this@LongApp["tick $t"] == "on", id = "part", box = Box(40, 400 + k * 180, 1040, 560 + k * 180))
            }
            big("More", 1900, "more")
            if (this@LongApp["sheet"] == "open") {
                window(box = Box(0, 1500, 1080, 2400)) {
                    text("What shall happen with it?", id = "sheet_title", box = Box(60, 1540, 1000, 1610))
                    listOf("Put into the week", "Like it", "Write a note").forEachIndexed { k, t -> button(t, id = "sheet_$k", box = Box(40, 1680 + k * 200, 1040, 1840 + k * 200)) }
                }
            }
        }
        press { what, row ->
            when {
                this["sheet"] == "open" -> {
                    this["sheet"] = ""
                    done("$what ${this["dish"]}")
                }

                what == "Cook" -> tab("home")

                what == "Favourites" -> tab("favourites")

                what == "More" -> this["sheet"] = "open"

                what in setOf("Onions", "Butter", "Bread") -> {
                    this["tick $what"] = if (this["tick $what"] == "on") "" else "on"
                    done("$what ${this["tick $what"].ifEmpty { "off" }}")
                }

                row != null -> {
                    this["dish"] = row
                    go("dish")
                }
            }
        }
    }
}

private val spark = { d: Weather -> points(d, "spark", "Spark", "Gifts", "Check in", "Open the chest", "OK") }
private val comet = { d: Weather -> points(d, "comet", "Comet", "Rewards", "Collect", "Turn the wheel", "Great") }

/** Written when the first repairs were done. What they showed about wrong turns and folders in folders was repaired after that. */
internal val lateJobs: List<LongJob> = listOf(
    LongJob(
        "a file from deep folders and a word about it",
        listOf(folders, ::talky),
        want = { listOf("Drawers: star Water.pdf", "Drawers: star Water.pdf", "Drawers: kept Map.pdf", "Talky: Nora: I have the papers") },
    ) {
        open("drawers")
        tap("Pictures")
        back()
        tap("Papers")
        tap("School")
        back()
        tap("House")
        tap("Garden.pdf")
        back()
        tap("Water.pdf")
        tapAgain("Star")
        back()
        back()
        back()
        tap("Trips")
        tap("North")
        tap("Map.pdf")
        read()
        tap("Keep on this phone")
        home()
        open("talky")
        scroll("chats")
        scroll("chats", forward = false)
        tap("Nora")
        type("I have the papers", "message", wrong = "I have the pappers")
        tap("Send")
    },
    LongJob(
        "two plans, and the way to the first one",
        listOf(planner, ::maps, ::notes),
        want = {
            listOf("Dayline: plan Dinner at Mill Lane 2", "Dayline: plan Picnic at Park Road 9, all day", "Wayfinder: saved Mill Lane 2", "Wayfinder: way to Mill Lane 2", "Jotter: pinned Gifts")
        },
    ) {
        open("dayline")
        tap("Week")
        tap("Day")
        tap("New plan")
        type("Dinner", "name")
        type("Mill Lane 2", "place", wrong = "Mill Lame")
        tap("Save")
        tapTwice("New plan")
        type("Picnic", "name")
        type("Park Road 9", "place")
        tap("All day")
        tap("Save")
        recent("wayfinder")
        tap("Search here")
        type("Mill Lane 2", "q")
        enter("q")
        tap("Save")
        tap("Directions")
        read()
        tap("Start")
        open("jotter")
        tap("Gifts")
        tap("Pin")
    },
    LongJob(
        "a dish, what it needs, and a song",
        listOf(cook, ::todo, ::player),
        want = {
            listOf(
                "Ladle: Onions on",
                "Ladle: Bread on",
                "Ladle: Put into the week Onion soup",
                "Ticker: task Onions",
                "Ticker: task Bread Evening",
                "Tunes: play Mix 1",
            )
        },
    ) {
        open("ladle")
        tap("Apple cake")
        back()
        type("onion", "q", wrong = "omion")
        tap("Onion soup")
        tap("Onions")
        tap("Bread")
        tap("More")
        tap("Put into the week")
        home()
        open("ticker")
        tap("Add a task")
        type("Onions", "what")
        tap("Save the task")
        flick("ladle")
        read(4_000)
        flick("ticker")
        tap("Add a task")
        type("Bread", "what")
        tap("Evening")
        tap("Save the task")
        open("tunes")
        tap("Library")
        tap("Home")
        tap("Mix 1")
        tap("Play")
    },
    LongJob(
        "points on the way, and a check of the mail in between",
        listOf(spark, ::mail, comet),
        want = { listOf("Spark: Check in", "Mailbox: archived Photos", "Spark: Open the chest", "Comet: Collect") },
    ) {
        open("spark")
        tap("Gifts")
        tapAgain("Check in")
        tap("OK")
        recent("mailbox")
        tap("Photos")
        tap("Archive")
        recent("spark")
        tap("Open the chest")
        tap("OK")
        tap("Start")
        open("comet")
        scroll("stories")
        tap("Rewards")
        tap("Collect")
        tap("Great")
    },
    LongJob(
        "an answer from a notification, then the lamps",
        listOf(::talky, ::house, ::news),
        want = { p ->
            p.app("lanterns")["Bedroom Heater wanted"] = "yes"
            listOf("Talky: Mum: I am on my way", "Courier: saved Travel today", "Bedroom Heater on")
        },
    ) {
        notification("talky", "chat") { this["who"] = "Mum" }
        read(3_000)
        type("I am on my way", "message", wrong = "I am om")
        tap("Send")
        home()
        open("lanterns")
        tap("Hall")
        back()
        tap("Bedroom")
        tap("Heater")
        recent("courier")
        tap("Topics")
        tap("Music")
        back()
        tap("Travel")
        tap("Travel today")
        tap("Save for later")
        back()
        back()
    },
    LongJob(
        "three photos to three people",
        listOf(::gallery, ::talky),
        want = { listOf("Talky: Anna: Gulls", "Talky: Ben: Fish market", "Frames: favourite The lighthouse", "Talky: Leo: The lighthouse") },
    ) {
        open("frames")
        tap("Albums")
        tap("Camera")
        back()
        tap("Harbour")
        tap("Gulls")
        tap("Share")
        tap("Talky")
        tap("Anna")
        tap("Send")
        back()
        tap("Fish market")
        tap("Share")
        tap("Talky")
        tap("Ben")
        tap("Send")
        back()
        tap("The lighthouse")
        tap("Add to favourites")
        tap("Share")
        tap("Talky")
        tap("Leo")
        tap("Send")
    },
    LongJob(
        "written down after every look at the list",
        listOf(::notes, ::counter, ::finder),
        want = { listOf("Tally: Walk Normal", "Tally: Water Little", "Tally: Coffee A lot", "Shelf: added Garden chair", "Shelf: heart Garden chair") },
    ) {
        open("jotter")
        tap("Garden")
        read()
        home()
        open("tally")
        tap("Write something down")
        tap("Walk")
        tapAgain("Keep it")
        recent("jotter")
        read(3_000)
        recent("tally")
        tap("Write something down")
        tap("Coffee")
        back()
        tap("Water")
        tap("Little")
        tap("Keep it")
        tap("Write something down")
        tap("Coffee")
        tap("A lot")
        tap("Keep it")
        open("shelf")
        type("Garden chair", "q")
        enter("q")
        read(3_000)
        tap("Garden chair")
        tap("Put on my list")
        tap("Heart")
    },
    LongJob(
        "a link, and everything left where it was",
        listOf(::mail, ::browser, planner, ::talky),
        want = { listOf("Roamer: in", "Dayline: plan Week plan at Room 4", "Talky: Omar: I am in", "Mailbox: archived Weekly plan") },
    ) {
        open("mailbox")
        tap("Photos")
        back()
        tap("Weekly plan")
        tap("Open the plan")
        read()
        tap("Details")
        tap("Count me in")
        home()
        open("dayline")
        tap("New plan")
        type("Week plan", "name")
        type("Room 4", "place", wrong = "Rom")
        tap("Save")
        open("talky")
        tap("Omar")
        type("I am in", "message")
        tap("Send")
        back()
        recent("mailbox")
        tap("Archive")
    },
)

/** Written for that last repair, with wrong turns to things that may be gone. */
internal val lastJobs: List<LongJob> = listOf(
    LongJob(
        "two wrong turns before the right dish",
        listOf(cook, ::notes, ::talky),
        want = { listOf("Ladle: Butter on", "Ladle: Like it Potato pan", "Jotter: pinned Recipes", "Talky: Ida: Soup tonight") },
    ) {
        open("ladle")
        tap("Onion soup")
        read(3_000)
        back()
        tap("Bean stew")
        back()
        tap("Potato pan")
        tap("Butter")
        tap("More")
        tap("Like it")
        home()
        open("jotter")
        tap("Shared")
        tap("Team wishes")
        back()
        tap("All")
        tap("Recipes")
        tap("Pin")
        open("talky")
        tap("Zoe")
        back()
        tap("Ida")
        type("Soup tonight", "message", wrong = "Soop")
        tap("Send")
    },
    LongJob(
        "a plan after a look around in three apps",
        listOf(::todo, folders, planner),
        want = { listOf("Ticker: did Feed the cat", "Drawers: star Train.pdf", "Dayline: plan Train at South") },
    ) {
        open("ticker")
        tap("Call the bank")
        back()
        tap("Feed the cat")
        tap("Done with it")
        recent("drawers")
        tap("Papers")
        tap("Letters")
        back()
        back()
        tap("Trips")
        tap("North")
        tap("Train.pdf")
        tap("Star")
        recent("dayline")
        tap("Week")
        tap("Day")
        tap("New plan")
        type("Train", "name")
        type("South", "place")
        tap("Save")
    },
    LongJob(
        "a mail looked at on the way to the news",
        listOf(::mail, ::news, ::gallery),
        want = { listOf("Mailbox: archived Lunch on Friday", "Courier: saved Science today", "Courier: follow Science", "Frames: favourite Gulls") },
    ) {
        open("mailbox")
        tap("Weekly plan")
        back()
        tap("Lunch on Friday")
        tap("Archive")
        home()
        open("courier")
        tap("Saved")
        tap("Topics")
        tap("Weather")
        tap("Weather today")
        back()
        back()
        tap("Science")
        tap("Science today")
        tap("Save for later")
        back()
        tap("Follow")
        flick("mailbox")
        open("frames")
        tap("Albums")
        tap("Harbour")
        tap("Gulls")
        tap("Add to favourites")
    },
)

/** Written when all repairs were done, and nothing was repaired for them. */
internal val freshJobs: List<LongJob> = listOf(
    LongJob(
        "a file, a plan and the news about it",
        listOf(folders, planner, ::talky),
        want = { listOf("Drawers: kept Garden.pdf", "Dayline: plan Garden at Mill Lane 2, all day", "Talky: Leo: Garden on Sunday") },
    ) {
        open("drawers")
        tap("Papers")
        tap("House")
        tap("Plan.pdf")
        back()
        tap("Garden.pdf")
        tap("Keep on this phone")
        home()
        open("dayline")
        tap("New plan")
        type("Garden", "name", wrong = "Gadren")
        type("Mill Lane 2", "place")
        tap("All day")
        tap("Save")
        open("talky")
        tap("Ben")
        back()
        tap("Leo")
        type("Garden on Sunday", "message")
        tap("Send")
    },
    LongJob(
        "songs, lamps and something to remember",
        listOf(::player, ::house, ::todo),
        want = { p ->
            p.app("lanterns")["Hall Lamp wanted"] = "yes"
            listOf("Tunes: play Mix 1", "Ticker: task Lamp oil", "Hall Lamp on")
        },
    ) {
        open("tunes")
        tap("Library")
        tap("Home")
        tap("Mix 1")
        tap("Play")
        home()
        open("lanterns")
        tap("Bedroom")
        back()
        tap("Hall")
        tap("Lamp")
        recent("ticker")
        tap("Today")
        tap("Add a task")
        type("Lamp oil", "what", wrong = "Lamb")
        tap("Save the task")
    },
    LongJob(
        "the same dish for two days and a word to Anna",
        listOf(cook, ::notes, ::talky),
        want = { listOf("Ladle: Bread on", "Ladle: Like it Rice bowl", "Jotter: pinned Garden", "Talky: Anna: Rice today") },
    ) {
        open("ladle")
        tap("Favourites")
        tap("Cook")
        tap("Rice bowl")
        tap("Bread")
        tap("More")
        tap("Like it")
        open("jotter")
        tap("Ideas")
        back()
        tap("Garden")
        tap("Pin")
        recent("ladle")
        read(3_000)
        open("talky")
        tap("Anna")
        type("Rice today", "message")
        tap("Send")
    },
    LongJob(
        "a mail, a photo and a way",
        listOf(::mail, ::gallery, ::maps),
        want = { listOf("Mailbox: archived Photos", "Frames: favourite Fish market", "Wayfinder: saved Park Road 9", "Wayfinder: way to Park Road 9") },
    ) {
        open("mailbox")
        tap("Weekly plan")
        back()
        tap("Photos")
        tap("Archive")
        flick("frames")
        tap("Albums")
        tap("Harbour")
        tap("Gulls")
        back()
        tap("Fish market")
        tap("Add to favourites")
        home()
        open("wayfinder")
        tap("Search here")
        type("Park Road 9", "q", wrong = "Park Raod")
        enter("q")
        tap("Save")
        tap("Directions")
        tap("Start")
    },
)
