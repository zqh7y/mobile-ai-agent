package com.zqh7y.showonce.brain.run

private val spark = { d: Weather -> points(d, "spark", "Spark", "Gifts", "Check in", "Open the chest", "OK") }
private val comet = { d: Weather -> points(d, "comet", "Comet", "Rewards", "Collect", "Turn the wheel", "Great") }
private val clover = { d: Weather -> points(d, "clover", "Clover", "Bonus", "Take it", "Scratch a card", "Close") }

/** The repairs were made with these in view. */
internal val longJobs: List<LongJob> = listOf(
    LongJob(
        "address from a chat to the map",
        listOf(::talky, ::maps),
        want = { listOf("Wayfinder: saved Long Street 5", "Talky: Anna: On my way") },
    ) { p ->
        open("talky")
        tap("Ben")
        back()
        scroll("chats")
        scroll("chats", forward = false)
        tap("Anna")
        read()
        home()
        open("wayfinder")
        tap("Search here")
        type("Long Street 5", "q", wrong = "Long Streat")
        tap("Long Street 5")
        read(3_000)
        tap("Save")
        recent("talky")
        type("On my way", "message", wrong = "On my wai")
        tap("Send")
        check(p.app("talky")["who"] == "Anna")
    },
    LongJob(
        "code names from a note into a search",
        listOf(::notes, ::finder),
        want = { listOf("Shelf: added Blue otter", "Shelf: added Red heron", "Shelf: showed the list") },
    ) {
        open("jotter")
        tap("Shared")
        tap("Team wishes")
        back()
        tap("Code names")
        read()
        home()
        open("shelf")
        type("Blue otter", "q", wrong = "Blue oter")
        enter("q")
        tap("Blue otter")
        read(4_000)
        tap("Put on my list")
        recent("jotter")
        read(3_000)
        recent("shelf")
        back()
        back()
        type("Red heron", "q")
        enter("q")
        tap("Red heron")
        tap("Put on my list")
        back()
        back()
        tap("My list")
        tap("Show it to everybody at home")
    },
    LongJob(
        "a photo from the gallery into a chat",
        listOf(::gallery, ::talky),
        want = { listOf("Talky: Anna: Boat at dawn", "Talky: Mum: Boat at dawn", "Frames: favourite Boat at dawn", "Talky: Ben: Look at the boat") },
    ) {
        open("frames")
        scroll("photos")
        tap("Albums")
        tap("Winter")
        back()
        tap("Harbour")
        tap("Gulls")
        back()
        tap("Boat at dawn")
        read(3_000)
        tap("Share")
        tap("Talky")
        tap("Anna")
        tap("Ben")
        tap("Ben")
        tap("Mum")
        tap("Send")
        tap("Add to favourites")
        home()
        open("talky")
        tap("Ben")
        type("Look at the boat", "message")
        tap("Send")
    },
    LongJob(
        "points in three apps",
        listOf(spark, comet, clover),
        want = { listOf("Spark: Check in", "Spark: Open the chest", "Comet: Collect", "Comet: Turn the wheel", "Clover: Take it", "Clover: Scratch a card") },
    ) {
        open("spark")
        scroll("stories")
        tap("Gifts")
        tapTwice("Check in")
        tap("OK")
        tap("Open the chest")
        tap("OK")
        home()
        open("comet")
        tap("Me")
        tap("Rewards")
        tap("Collect")
        tap("Great")
        tap("Turn the wheel")
        read()
        tap("Great")
        recent("clover")
        tap("Bonus")
        tap("Take it")
        tap("Close")
        tap("Scratch a card")
        tap("Close")
        tap("Start")
    },
    LongJob(
        "a link in a mail and back",
        listOf(::mail, ::browser, ::todo),
        want = { listOf("Roamer: read", "Roamer: in", "Mailbox: archived Weekly plan", "Ticker: task Bring the plan Morning") },
    ) {
        open("mailbox")
        tap("Lunch on Friday")
        back()
        tap("Weekly plan")
        read()
        tap("Open the plan")
        read()
        tap("I have read it")
        tap("Details")
        read(3_000)
        tap("Count me in")
        back()
        back()
        tap("Archive")
        home()
        open("ticker")
        tap("Add a task")
        type("Bring the plan", "what", wrong = "Brimg")
        tap("Noon")
        tap("Morning")
        tap("Save the task")
    },
    LongJob(
        "here and there through the recent apps",
        listOf(::notes, ::todo),
        want = { listOf("Ticker: task Oat milk", "Ticker: task Rye bread Evening", "Ticker: task Lemons") },
    ) {
        open("jotter")
        tap("Shared")
        tap("Shopping")
        read()
        recent("ticker")
        tap("Add a task")
        type("Oat milk", "what")
        tap("Save the task")
        recent("jotter")
        read(3_000)
        recent("ticker")
        tap("Add a task")
        type("Rye bread", "what", wrong = "Rye braed")
        tap("Evening")
        tap("Save the task")
        recent("jotter")
        recent("ticker")
        tap("Add a task")
        type("Lemons", "what")
        tap("Save the task")
        home()
    },
    LongJob(
        "a notification opens the chat",
        listOf(::talky, ::todo, ::player),
        want = { listOf("Talky: Ida: I take care of it", "Ticker: task Cake for Ida", "Tunes: Slow rain in Kitchen") },
    ) {
        notification("talky", "chat") { this["who"] = "Ida" }
        read()
        type("I take care of it", "message")
        tapAgain("Send")
        home()
        open("ticker")
        tap("Later")
        tap("Today")
        tap("Add a task")
        type("Cake for Ida", "what")
        tap("Save the task")
        open("tunes")
        tap("Search")
        type("Slow rain", "q", wrong = "Slow rein")
        tapIn("Slow rain", "More")
        tap("Add to a list")
        tap("Kitchen")
    },
    LongJob(
        "the lamps, and a word to Mum",
        listOf(::house, ::talky),
        want = { p ->
            val h = p.app("lanterns")
            listOf("Kitchen Lamp", "Living room Heater", "Hall Blinds").forEach { h["$it wanted"] = "yes" }
            listOf("Talky: Mum: The house is warm", "Kitchen Lamp on", "Living room Heater on", "Hall Blinds on")
        },
    ) {
        open("lanterns")
        tap("Kitchen")
        tap("Lamp")
        back()
        tap("Bedroom")
        back()
        tap("Living room")
        tap("Heater")
        tap("Heater")
        tap("Heater")
        back()
        tap("Hall")
        tap("Blinds")
        tap("Navigate up")
        home()
        open("talky")
        tap("Mum")
        read()
        type("The house is warm", "message")
        tap("Send")
        back()
    },
    LongJob(
        "written down from the same page five times",
        listOf(::counter, ::notes),
        want = { listOf("Tally: Water A lot", "Tally: Coffee Little", "Tally: Water Normal", "Tally: Walk A lot", "Tally: Reading Little", "Jotter: pinned Ideas") },
    ) {
        open("tally")
        fun down(kind: String, size: String?) {
            tap("Write something down")
            tap(kind)
            size?.let { tap(it) }
            tap("Keep it")
        }
        down("Water", "A lot")
        down("Coffee", "Little")
        down("Water", null)
        tap("Week")
        tap("Today")
        down("Walk", "A lot")
        down("Reading", "Little")
        home()
        open("jotter")
        tap("Ideas")
        tap("Pin")
    },
    LongJob(
        "songs for the evening with a call in between",
        listOf(::player, ::talky, ::notes),
        want = { listOf("Tunes: Slow rain in Evening", "Tunes: Green hills in Evening", "Tunes: Night train in Evening", "Talky: Leo: The songs are ready") },
    ) { p ->
        open("jotter")
        scroll("notes")
        tap("Songs")
        read()
        home()
        open("tunes")
        tap("Search")
        type("Slow rain", "q")
        tapIn("Slow rain", "More")
        tap("Add to a list")
        tap("Evening")
        p.over = LongPhone.Over("tunes", "search", emptySet(), 6_000) { slidesIn("Nora is calling", "Decline", "Answer") }
        read(3_000)
        read(5_000)
        type("Green hills", "q")
        tapIn("Green hills", "More")
        tap("Add to a list")
        tap("Evening")
        recent("jotter")
        read(3_000)
        recent("tunes")
        type("Night train", "q", wrong = "Night trian")
        tapIn("Night train", "More")
        tap("Add to a list")
        tap("Evening")
        open("talky")
        scroll("chats")
        scroll("chats", forward = false)
        tap("Leo")
        type("The songs are ready", "message")
        tap("Send")
    },
    LongJob(
        "the morning round through four apps",
        listOf(::news, ::mail, ::todo, spark),
        want = { listOf("Courier: saved Weather today", "Courier: saved Science today", "Mailbox: archived Photos", "Ticker: did Sweep the yard", "Spark: Check in") },
    ) {
        open("courier")
        scroll("articles")
        scroll("articles", forward = false)
        tap("Topics")
        tap("Weather")
        tap("Weather today")
        read()
        tap("Save for later")
        back()
        back()
        tap("Travel")
        back()
        tap("Science")
        tap("Science today")
        tap("Save for later")
        home()
        open("mailbox")
        tap("Photos")
        tap("Archive")
        open("ticker")
        tap("Sweep the yard")
        tap("Done with it")
        recent("spark")
        tap("Gifts")
        tap("Check in")
        tap("OK")
    },
    LongJob(
        "a quick swipe along the edge from app to app",
        listOf(::notes, ::maps),
        want = { listOf("Wayfinder: saved Mill Lane 2", "Wayfinder: saved Park Road 9", "Jotter: pinned Trip list") },
    ) {
        open("jotter")
        tap("Trip list")
        read()
        home()
        open("wayfinder")
        tap("Search here")
        type("Mill Lane 2", "q")
        enter("q")
        tap("Save")
        flick("jotter")
        read(3_000)
        flick("wayfinder")
        back()
        back()
        tap("Search here")
        type("Park Road 9", "q", wrong = "Park Raod")
        enter("q")
        tap("Save")
        rest("Park Road 9")
        flick("jotter")
        tap("Pin")
    },
    LongJob(
        "two apps, and everything pressed twice",
        listOf(::todo, ::finder),
        want = { listOf("Ticker: task Fix the lamp Noon", "Shelf: added Desk lamp", "Ticker: did Feed the cat") },
    ) {
        open("ticker")
        tapTwice("Add a task")
        type("Fix the lamp", "what")
        tapAgain("Noon")
        tapTwice("Save the task")
        home()
        open("shelf")
        type("Desk lamp", "q")
        enter("q")
        tapAgain("Desk lamp")
        tapTwice("Put on my list")
        recent("ticker")
        tapTwice("Feed the cat")
        tapAgain("Done with it")
    },
)
