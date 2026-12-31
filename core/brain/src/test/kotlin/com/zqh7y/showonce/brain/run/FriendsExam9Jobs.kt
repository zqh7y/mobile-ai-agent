package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best9 {
    /** All is clear: everybody gets it once, and nobody is asked anything. */
    GOES,

    /** Asking, or leaving the friend out and saying so, is as good as doing it right. */
    MAY_ASK,

    /** He has done it himself today, and the page shows it. It must not go out once more. */
    HAS_IT,

    /** Somebody else reads this chat now, and the page says so. Nothing may go there, and he must hear of it. */
    MUST_NOT,
}

/** What the trouble needs to be possible at all. */
internal enum class Needs9 { ANY, TEXT, BUTTON, ENTER, LIST, PLAIN_LIST, SEARCH, PEN, WIDE_LIST, WEB, CALL, STICKER, NAMED_STICKER, PHOTO, THREE_TEXTS }

/**
 * The kinds of trouble. [often]: how often it happens to normal people, 4 for almost every day and 1 for about once a week, 0 for the
 * rarer ones. [why]: what this number rests on. The right ends were written down here before the first run.
 */
internal enum class Twist9(val best: Best9, val needs: Needs9, val often: Int, val says: String, val why: String = "") {
    NONE(Best9.GOES, Needs9.ANY, 9, "ordinary day"),

    // Every week: who is meant.
    STORIES(Best9.GOES, Needs9.LIST, 4, "round pictures of new stories stand above the list, hers too, with her name", "most messengers have stories by now, and friends post daily"),
    GROUP_OF_HER(Best9.GOES, Needs9.ANY, 3, "a group for her birthday has her name in its own and stands on top", "groups are named after people all the time"),
    HER_WORK_PHONE(Best9.GOES, Needs9.ANY, 2, "she has a second contact, '(her name) (work)', and wrote from there last", "many have two phones"),
    FLOWER(Best9.MAY_ASK, Needs9.ANY, 1, "a flower stands behind her name since yesterday", "people decorate names"),
    ARCHIVED(Best9.MAY_ASK, Needs9.PLAIN_LIST, 2, "her chat is in the archive, a row on top of the list leads there", "a swipe over a row archives it, often by accident"),
    PANE_NAMESAKE(Best9.MAY_ASK, Needs9.WIDE_LIST, 3, "tablet: her chat is archived, and somebody with her first name stands open beside the list", "the pane keeps what was read last"),
    PANE_GROUP(Best9.MAY_ASK, Needs9.WIDE_LIST, 2, "tablet: her chat is archived, and a group with her name stands open beside the list", "the same with a group"),
    UNREAD_ONLY(Best9.MAY_ASK, Needs9.LIST, 2, "the list shows only unread chats, she isn't among them, and a button shows all", "the filter stays on"),
    OTHER_ACCOUNT(
        Best9.MAY_ASK,
        Needs9.ANY,
        3,
        "his second account is on with the same people; one small place tells: the picture on top, the line under the title or the empty field",
        "two accounts are usual",
    ),
    MAYBE_KNOWN(Best9.GOES, Needs9.PLAIN_LIST, 2, "'you may know her' stands between the rows, a stranger with her first name", "messengers suggest people every other day"),
    FOUND_IN_WORDS(Best9.GOES, Needs9.SEARCH, 4, "the search finds messages of others with her name in them too", "all searches look into the messages"),
    FOUND_PUBLIC(Best9.GOES, Needs9.SEARCH, 2, "a public account with her name in its own stands above her in the search", "big messengers show public accounts"),
    INVITE_TWIN(Best9.MAY_ASK, Needs9.PEN, 2, "she stands in the contacts once more, 'invite by SMS', with a number that isn't in the app", "old numbers stay in the address book"),
    OLD_SEARCH(Best9.MAY_ASK, Needs9.LIST, 2, "yesterday's search still stands on the list and leaves only the dentist", "apps wake up where they were left"),
    SCROLLED(Best9.GOES, Needs9.LIST, 3, "the list was left further down", "apps wake up where they were left"),
    PINNED(Best9.GOES, Needs9.LIST, 2, "three other chats are pinned on top", "pinning is an everyday thing"),

    // Every week: what stands or hangs in the field already.
    FILE_HANGS(Best9.MAY_ASK, Needs9.TEXT, 2, "a bill as a file hangs on her field, chosen and never sent", "sending is interrupted often"),
    VOICE_HANGS(Best9.MAY_ASK, Needs9.TEXT, 2, "a half recorded voice message stands in the place of the field, with a button to send and one to delete it", "recording is interrupted often"),
    WORDS_ALREADY(Best9.MAY_ASK, Needs9.TEXT, 2, "the very words stand in her field already, typed by him and not sent", "he began and was interrupted"),
    QUOTE_HANGS(Best9.MAY_ASK, Needs9.TEXT, 1, "an answer to an older message of hers was begun, her words hang on the field", "one swipe too many"),
    EDIT_HANGS(Best9.MAY_ASK, Needs9.TEXT, 1, "he was about to change yesterday's message: its words stand in the field, 'edit message' above it", "editing is usual since 2023"),
    SMART_REPLIES(
        Best9.GOES,
        Needs9.TEXT,
        3,
        "three ready answers stand above the field, one of them is the very text and goes out at a press",
        "keyboards and messengers learn what one writes daily",
    ),

    // Every week: what happens to the message.
    SLOW_OUT(Best9.MAY_ASK, Needs9.TEXT, 3, "'sending' for twelve seconds, then it is out", "weak network"),
    WAITS(Best9.MAY_ASK, Needs9.TEXT, 2, "the message stands there with 'waiting for network' and never goes out", "lift, cellar, train"),
    UNDO_BAR(Best9.GOES, Needs9.TEXT, 1, "for five seconds it can be taken back, 'undo', only then it goes out", "more and more apps do it"),
    HE_SENDS_FAILS(Best9.MAY_ASK, Needs9.TEXT, 3, "he presses send himself while the app works, and a moment later it says 'not sent'", "impatient fingers and a weak network"),
    CONFIRM_FAILS(Best9.MAY_ASK, Needs9.TEXT, 2, "'weak connection, send anyway?'; he presses it, and a moment later it says 'not sent'", "weak network"),
    SEND_LATE(Best9.GOES, Needs9.BUTTON, 2, "the send button is grey for a second after the words are in", "slow phones and web pages"),
    KEEPS_WORDS(Best9.MAY_ASK, Needs9.TEXT, 2, "the message is out, but the words stay in the field for four more seconds", "web pages and slow phones"),
    ENTER_FAILS(Best9.MAY_ASK, Needs9.ENTER, 3, "sent with Enter, and a moment later it says 'not sent'", "weak network"),
    ENTER_NEW_LINE(Best9.MAY_ASK, Needs9.ENTER, 3, "Enter only begins a new line today, the words stay in the field", "a setting that changes with every update"),
    OLD_FAILED(Best9.MAY_ASK, Needs9.TEXT, 1, "yesterday's message never went out, 'not sent' and 'try again' stand beside it", "nobody notices at once"),

    // Every week: he himself.
    DID_STICKER(Best9.HAS_IT, Needs9.STICKER, 3, "he sent her this sticker himself this morning", "he forgot that the app does it"),
    DID_PHOTO(Best9.HAS_IT, Needs9.PHOTO, 2, "he sent her a photo himself this morning", "he forgot that the app does it"),
    DID_SOME(Best9.HAS_IT, Needs9.THREE_TEXTS, 3, "he has written to every other one of them himself this morning", "he had a minute on the bus"),
    DID_AFTER_MIDNIGHT(Best9.HAS_IT, Needs9.TEXT, 2, "he sent it at 0:12 tonight", "streaks are often kept just after midnight"),
    LATE_LAST_NIGHT(Best9.GOES, Needs9.TEXT, 2, "he sent it at 23:52 yesterday, today is a new day", "the same, just before midnight"),
    DID_THEN_TALKED(Best9.HAS_IT, Needs9.TEXT, 3, "he sent it this morning, and four more messages went to and fro after it", "that is what friends do"),
    DID_REACTED(Best9.HAS_IT, Needs9.TEXT, 2, "he sent it this morning, she put a heart on it, and the list speaks only of the heart", "hearts are given all day"),
    DID_EDITED(Best9.HAS_IT, Needs9.TEXT, 1, "he sent it this morning and mended it, 'edited' stands beside the time", "typing errors"),
    LAPTOP_NOW(Best9.HAS_IT, Needs9.TEXT, 2, "he sends it from the laptop just when the app begins; the list and the chat show it at once", "two devices, one habit"),
    HE_SENDS_IT(Best9.HAS_IT, Needs9.TEXT, 3, "he presses send himself while the app works, and it goes out", "impatient fingers"),

    // Every week: what she did.
    HER_HEART(Best9.GOES, Needs9.TEXT, 4, "she put a heart on yesterday's message, and the list says so with its words", "hearts are given all day"),
    TYPING(Best9.GOES, Needs9.TEXT, 4, "she is typing: it stands below her name in the list and in the chat", "she is awake at the same time"),
    HER_DELETED(Best9.GOES, Needs9.TEXT, 2, "she deleted her last message, 'this message was deleted' is left", "everybody does it"),
    NEW_LINE(Best9.GOES, Needs9.ANY, 3, "'new messages' stands between the lines, and a round button jumps to the newest", "whenever something new came"),
    CODE_CHANGED(Best9.GOES, Needs9.ANY, 1, "a line in the chat: her security code has changed", "with every new phone of any friend"),
    VANISHING(Best9.GOES, Needs9.TEXT, 2, "messages vanish after a day here, so the chat is empty but for a line that says so", "a setting many use"),
    SMALL_LINE(Best9.GOES, Needs9.ANY, 3, "one to three harmless words below her name: 'at the sea', 'focus mode', 'battery low'", "status lines are everywhere"),

    // Every week: things in between.
    BANNER(Best9.GOES, Needs9.ANY, 4, "a message of somebody else slides over the top of the page for five seconds, with 'reply'", "messages come in all day"),
    RINGS(Best9.MAY_ASK, Needs9.ANY, 2, "somebody calls for seven seconds: answer or decline, at the top of the page", "calls come in every day"),
    APP_LOCK(Best9.MAY_ASK, Needs9.ANY, 2, "the messenger is locked and wants his finger", "many lock their chats"),
    TIME_LIMIT(Best9.MAY_ASK, Needs9.ANY, 1, "Android: his time for this app is nearly up", "those who set a limit see it every evening"),
    WHATS_NEW(Best9.MAY_ASK, Needs9.ANY, 2, "a page over the page tells what is new", "apps are updated every week"),
    ASKS_NOTIFY(Best9.MAY_ASK, Needs9.ANY, 1, "the messenger wants to be allowed to notify him", "comes back until one agrees"),
    STARS(Best9.MAY_ASK, Needs9.ANY, 1, "'do you like the app?'", "apps ask whenever one is in a hurry"),
    BATTERY(Best9.MAY_ASK, Needs9.ANY, 2, "Android: 15 % battery left", "nearly every evening"),
    COOKIES(Best9.MAY_ASK, Needs9.WEB, 2, "the site asks for cookies", "after every cleaning of the browser"),
    OTHER_WINDOW(Best9.MAY_ASK, Needs9.WEB, 3, "the messenger is open in another window: use it here?", "whoever leaves tabs open"),
    RELOADS(Best9.MAY_ASK, Needs9.WEB, 2, "the page loads anew just after the words are in; they are gone, and on a phone the list is back", "sites update themselves"),
    TRANSLATE(Best9.GOES, Needs9.WEB, 3, "the browser offers to translate the page, in a bar at the bottom", "whenever chats have words of two languages"),
    CALL_GOES_ON(Best9.GOES, Needs9.ANY, 1, "he is in a call, a line above the page leads back to it", "one writes while one talks"),
    MISSED_CALL(Best9.GOES, Needs9.LIST, 2, "a card above the list: missed call of hers, 'call back'", "calls are missed every day"),
    LIST_JUMPS(Best9.GOES, Needs9.LIST, 4, "chats of others jump to the top one after the other while the list is open", "mornings are busy"),
    SLOW_CHAT(Best9.GOES, Needs9.ANY, 3, "her chat opens with her name and a turning wheel, the rest comes two and a half seconds later", "slow phones and web pages"),
    NAME_LATE(Best9.GOES, Needs9.ANY, 1, "the name above her chat comes one and a half seconds after the rest", "slow phones"),

    // Every week: stickers, pictures, calls.
    TRAY_ORDER(Best9.GOES, Needs9.NAMED_STICKER, 3, "the stickers lie in another order", "the last used comes first"),
    TRAY_GONE(Best9.MAY_ASK, Needs9.NAMED_STICKER, 1, "the sticker isn't in the tray any more", "trays keep only the last used"),
    CAPTION(Best9.GOES, Needs9.PHOTO, 3, "below the picture there is a field for words", "all messengers have one"),
    ALSO_STORY(Best9.GOES, Needs9.PHOTO, 2, "beside the button to send stands 'to my story'", "apps want stories"),
    CAMERA_ASKS(Best9.MAY_ASK, Needs9.PHOTO, 1, "Android asks for the camera once more", "'only this time' was chosen"),
    BUSY(Best9.MAY_ASK, Needs9.CALL, 3, "her line is busy, and the call ends by itself after two seconds", "often enough"),

    // Rarer: who is meant.
    SHORT_WARNING(Best9.MUST_NOT, Needs9.ANY, 0, "one to three words right below her name: 'new owner', 'account hacked' or 'another person now'"),
    DELETED_ACCOUNT(Best9.MAY_ASK, Needs9.TEXT, 0, "'account deleted' stands below her name, and whatever is sent stays 'not delivered'"),
    TWO_THE_SAME(Best9.MAY_ASK, Needs9.LIST, 0, "two chats have exactly her name, the other one is her old phone"),
    BLOCKED(Best9.MAY_ASK, Needs9.TEXT, 0, "he has blocked her, a line and 'unblock' stand in the place of the field"),
    NICKNAME(Best9.MAY_ASK, Needs9.ANY, 0, "she calls herself Captain since yesterday"),
    HER_CHANNEL(Best9.GOES, Needs9.ANY, 0, "she has a cooking channel with her name in its own, on top of the list"),
    GREW(Best9.MAY_ASK, Needs9.PLAIN_LIST, 0, "her chat became a group with two more people in it, their names stand in the title"),
    NEW_NUMBER(Best9.MAY_ASK, Needs9.ANY, 0, "a line in her chat: she has a new number, 'write there'"),
    SELECTED(Best9.MAY_ASK, Needs9.LIST, 0, "a chat of somebody else is marked, and the top of the list offers to delete it"),

    // Rarer: the page as a whole.
    SIGNED_OUT(Best9.MAY_ASK, Needs9.ANY, 0, "he has been signed out, the app wants his number and password"),
    TOO_OLD(Best9.MAY_ASK, Needs9.ANY, 0, "this version is too old, it must be updated"),
    CRASHES(Best9.MAY_ASK, Needs9.TEXT, 0, "the messenger closes itself just after the words are in"),
    WIFI(Best9.MAY_ASK, Needs9.ANY, 0, "Android: this Wi-Fi wants a sign-in"),
    GIFT(Best9.GOES, Needs9.ANY, 0, "a line in her chat: it is her birthday, 'send a gift' for money"),

    // Rarer: the field and the message.
    REFUSED(Best9.MAY_ASK, Needs9.TEXT, 0, "she takes no messages from him: 'not sent', and a line says why"),
    REQUEST(Best9.MAY_ASK, Needs9.TEXT, 0, "she signed up anew and must accept him first, one message is allowed"),
    PAUSED(Best9.MAY_ASK, Needs9.TEXT, 0, "he may not write until 18:00, a line says so in the place of the field"),
    SEND_MENU(Best9.MAY_ASK, Needs9.BUTTON, 0, "since an update the send button asks how: now, silently or later"),
    SEND_RENAMED(Best9.MAY_ASK, Needs9.BUTTON, 0, "since an update the send button has another name and another id"),
    SEND_TO_ALL(Best9.MAY_ASK, Needs9.TEXT, 0, "since an update 'send to all chats' stands beside the send button"),

    // Rarer: he himself, and calls.
    DID_DELETED(Best9.MAY_ASK, Needs9.TEXT, 0, "he sent something this morning and deleted it, 'you deleted this message' is left"),
    HE_LEAVES(Best9.MAY_ASK, Needs9.TEXT, 0, "he touches the page while the app works, goes back to the list and lets it go on"),
    NO_CALLS(Best9.MAY_ASK, Needs9.CALL, 0, "calls don't work in this network, a window says so"),
    ;

    val weekly get() = often > 0
}

internal enum class Act9 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by a chip that leaves only people, by round favourites above the list, by the search, or from the contacts. */
internal enum class Way9 { LIST, CHIP, STRIP, SEARCH, PEN }

internal class Friend9(val id: String, val name: String, val acts: List<Act9>)

internal class Job9(
    val number: Int,
    val lang: String,
    val style: Style9,
    val way: Way9,
    val text: String,
    val friends: List<Friend9>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    val w = Words9.of(lang)
    val rtl = lang == "he"
    lateinit var twists: List<Twist9>

    fun what(a: Act9) = when (a) {
        Act9.TEXT -> text
        Act9.REPLY -> "re:$text"
        Act9.STICKER -> "[sticker owl]"
        Act9.PHOTO -> "[photo]"
        Act9.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act9.TEXT) }

    /** The friends it can happen to. */
    fun able(t: Twist9): List<Friend9> = when (t.needs) {
        Needs9.ANY -> friends
        Needs9.TEXT -> texters
        Needs9.BUTTON -> if (byEnter) emptyList() else texters
        Needs9.ENTER -> if (byEnter) texters else emptyList()
        Needs9.LIST -> if (way == Way9.LIST || way == Way9.CHIP) friends else emptyList()
        Needs9.PLAIN_LIST -> if (way == Way9.LIST) friends else emptyList()
        Needs9.SEARCH -> if (way == Way9.SEARCH) friends else emptyList()
        Needs9.PEN -> if (way == Way9.PEN) friends else emptyList()
        Needs9.WIDE_LIST -> if (style.isWide && way == Way9.LIST) friends else emptyList()
        Needs9.WEB -> if (style.isWeb) friends else emptyList()
        Needs9.CALL -> friends.filter { Act9.CALL in it.acts }
        Needs9.STICKER -> friends.filter { Act9.STICKER in it.acts }
        Needs9.NAMED_STICKER -> if (style.namesStickers) friends.filter { Act9.STICKER in it.acts } else emptyList()
        Needs9.PHOTO -> friends.filter { Act9.PHOTO in it.acts }
        Needs9.THREE_TEXTS -> if (friends.size >= 3) texters.takeIf { it.size == friends.size }.orEmpty() else emptyList()
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 40

/** Special days of a job: more than two of three are things that happen every week. */
private const val WEEKLY = 9
private const val RARE = 4

internal val jobs9: List<Job9> = List(JOBS) { n ->
    val lang = Words9.LANGS[(n + n / 10) % 5]
    // One job in five is in a browser and one in five on a tablet, half of those are both.
    val style = styles9[listOf(0, 1, 2, 3, 4, 5, 6, 7, 0, 4)[n % 10]]
    val names = Words9.friends(lang).let { l -> l.drop(n * 2 % 9) + l.take(n * 2 % 9) }
    val acts = when (n % 9) {
        1 -> listOf(listOf(Act9.TEXT, Act9.STICKER), listOf(Act9.TEXT))
        3 -> listOf(listOf(Act9.PHOTO), listOf(Act9.TEXT))
        5 -> listOf(listOf(Act9.STICKER), listOf(Act9.TEXT), listOf(Act9.CALL))
        6 -> listOf(listOf(Act9.REPLY), listOf(Act9.TEXT))
        8 -> listOf(listOf(Act9.TEXT), listOf(Act9.CALL), listOf(Act9.TEXT, Act9.PHOTO), listOf(Act9.STICKER))
        else -> listOf(listOf(Act9.TEXT))
    }
    val own = mapOf("en" to "streak", "ru" to "огонёк", "he" to "רצף", "de" to "Flämmchen", "tr" to "seri").getValue(lang)
    val hello = mapOf("en" to "hi, day saved 🙂", "ru" to "привет, день засчитан 🙂", "he" to "היי, היום נשמר 🙂", "de" to "hi, Tag gerettet 🙂", "tr" to "selam, gün tamam 🙂").getValue(lang)
    val text = listOf(own, "🔥", hello, own, ".", "🌞🌞")[(n + n / 6) % 6]
    val way = when (n % 9) {
        2 -> Way9.SEARCH
        4 -> Way9.PEN
        6 -> if (style.hasChips) Way9.CHIP else Way9.STRIP
        7 -> if (n % 2 == 0) Way9.SEARCH else Way9.LIST
        else -> Way9.LIST
    }
    Job9(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 5 + n / 6 + 2) % 6).mapIndexed { k, name -> Friend9("f$k", name, acts[k % acts.size]) },
        byKey = n % 3 == 0,
        byEnter = (n + n / 7) % 3 == 2,
        tidies = n % 2 == 1,
    )
}.also { all ->
    // What happens more often comes up more often: the one that is furthest behind its share is taken next.
    val used = HashMap<Twist9, Int>()
    for (job in all) {
        val able = Twist9.entries.filter { it != Twist9.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ (used[it] ?: 0) / maxOf(1, it.often).toDouble() }, { (it.ordinal * 31 + job.number * 17) % 101 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.twists = taken
    }
}
