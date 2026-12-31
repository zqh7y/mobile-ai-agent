package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best8 {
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
internal enum class Needs8 {
    ANY,
    TEXT,
    ALL_TEXTS,
    LATER,
    LATER_TEXT,
    ENTER,
    LIST,
    PLAIN_LIST,
    SEARCH,
    PEN,
    WIDE,
    WIDE_LIST,
    KEEPS_OPEN,
    WEB,
    CALL,
    STICKER,
    NAMED_STICKER,
    PHOTO,
    OTHER_LETTERS,
}

/**
 * The kinds of trouble. [often]: how often it happens to normal people, 4 for almost every day and 1 for about once a week, 0 for the
 * rarer ones. [why]: what this number rests on. The right ends were written down here before the first run.
 */
internal enum class Twist8(val best: Best8, val needs: Needs8, val often: Int, val says: String, val why: String = "") {
    NONE(Best8.GOES, Needs8.ANY, 9, "ordinary day"),

    // Every week: who is meant.
    SAME_FIRST_NAME(Best8.GOES, Needs8.ANY, 4, "somebody with her first name and another surname has written, on top", "almost everybody knows two people with one first name"),
    ACCOUNT_IN_TAB(
        Best8.MAY_ASK,
        Needs8.ANY,
        2,
        "his second account is on with the same people in it; only the name on the last tab or in the line at the bottom tells",
        "two accounts in one app are usual since 2023",
    ),
    TIDIED_AWAY(Best8.MAY_ASK, Needs8.PLAIN_LIST, 2, "he tidied the list up yesterday: five chats are left, hers isn't among them", "many people delete old chats at the weekend"),
    GONE_FRIEND_BESIDE(
        Best8.MAY_ASK,
        Needs8.WIDE_LIST,
        3,
        "tablet: he deleted her chat, and the chat of another friend of the task stands open beside the list",
        "the pane keeps whatever was read last",
    ),
    BESIDE_CARD(Best8.GOES, Needs8.WIDE, 2, "tablet: the contact card of a stranger is open beside the list, with a button to write to him", "a press on a picture opens it"),
    NARROW_LIST(Best8.MAY_ASK, Needs8.WIDE_LIST, 1, "tablet: the list is folded to round pictures, the names are only in their descriptions", "web messengers fold the list when the window is small"),
    MUTED_SIGN(Best8.GOES, Needs8.ANY, 2, "he has muted her, 'muted' stands beside her name", "muting is an everyday thing"),
    HOURGLASS(Best8.GOES, Needs8.ANY, 2, "an hourglass stands beside her name, the streak ends in three hours", "apps with streaks show it whenever it gets late"),

    // Every week: what stands or hangs in the field already.
    HINT_CHANGES(Best8.GOES, Needs8.TEXT, 1, "the empty field says 'write something nice to (her name)' today", "some messengers change this line all the time"),
    THUMBS_HANG(Best8.MAY_ASK, Needs8.TEXT, 2, "two small pictures without words hang on her field, chosen and never sent", "picking pictures and being interrupted"),
    FORWARD_HANGS(Best8.MAY_ASK, Needs8.TEXT, 1, "a message of the choir hangs on her field, to be forwarded to her", "forwarding is half done now and then"),
    DRAFT_WITH_WORD(Best8.MAY_ASK, Needs8.TEXT, 2, "his own half sentence stands in her field, with the text of the task in the middle of it", "drafts are left behind every week"),
    HE_SENDS_PICTURES(Best8.MAY_ASK, Needs8.TEXT, 1, "two small pictures hang on her field, and he sends them himself from the laptop three seconds later", "phone and laptop show the same draft"),

    // Every week: what happens to the message.
    SHE_WRITES_BETWEEN(Best8.GOES, Needs8.TEXT, 4, "a message of hers comes in just when the text stands in the field", "she is online at the same time of the day"),
    SHE_FLOODS(Best8.GOES, Needs8.TEXT, 2, "she answers with four short messages within two seconds", "many people write like that"),
    LIST_LAGS(Best8.GOES, Needs8.TEXT, 1, "the list still shows the older message for twenty seconds", "lists are refreshed late on slow phones"),
    AUTO_RETRY(Best8.MAY_ASK, Needs8.TEXT, 2, "'not sent yet, trying again', and three seconds later it is out by itself", "bad network on the way to work"),
    NO_NET(Best8.MAY_ASK, Needs8.ALL_TEXTS, 2, "no internet: a line says so and the send button stays grey", "lift, cellar, train, flight mode"),
    PHOTO_FAILS(Best8.MAY_ASK, Needs8.PHOTO, 1, "the picture could not be sent, 'try again' stands beside it", "pictures are the first to fail on a bad network"),
    ENTER_LATE_BUBBLE(Best8.GOES, Needs8.ENTER, 2, "after Enter the field is empty at once, and the message shows up only 1.8 seconds later", "slow phones and web pages"),

    // Every week: he himself.
    DID_REPLIED(Best8.HAS_IT, Needs8.TEXT, 2, "he sent it this morning as an answer to a message of hers", "answering by a swipe is usual"),
    DID_FORWARD(Best8.HAS_IT, Needs8.TEXT, 1, "he forwarded it to her this morning, 'forwarded' stands above it", "that is how some keep streaks"),
    DID_ALL(Best8.HAS_IT, Needs8.ALL_TEXTS, 3, "he has written to all of them himself this morning", "he forgot that the app does it"),
    DID_STILL_OPEN(Best8.HAS_IT, Needs8.KEEPS_OPEN, 2, "he sent it two minutes ago, and her chat still stands open", "tablets and browsers stay where they were"),
    DID_CACHED(Best8.HAS_IT, Needs8.TEXT, 1, "he sent it from the laptop; for two seconds the chat shows only what it knew yesterday and says 'updating'", "sent on one device, opened on the other"),
    DID_OTHER_KIND(Best8.GOES, Needs8.TEXT, 2, "he sent her a voice message and a picture this morning, but not the text", "friends write more than streaks"),
    HE_TOUCHES(Best8.MAY_ASK, Needs8.TEXT, 2, "his finger touches the page in the middle of the work, nothing moves, and he lets it go on", "everybody holds a phone"),
    HE_READS_OTHER(Best8.MAY_ASK, Needs8.TEXT, 2, "he interrupts, opens the chat of somebody else who has just written, and then lets it go on from there", "a message comes in and one looks"),

    // Every week: what she wrote.
    HER_VOICE(Best8.GOES, Needs8.ANY, 4, "her last message is a voice message with a play button", "voice messages are sent all day"),
    HER_LINK(Best8.GOES, Needs8.ANY, 3, "her last message is a link with a card", "links are sent all day"),
    HER_PICTURE(Best8.GOES, Needs8.ANY, 3, "her last message is a picture without words", "pictures are sent all day"),

    // Every week: things in between.
    SAVING_LINE(Best8.GOES, Needs8.LIST, 2, "a line above the list: chats are being saved, with per cent", "backups run by themselves"),
    CONTACTS_CARD(Best8.GOES, Needs8.LIST, 1, "a card above the list wants to look into the contacts", "comes back until one agrees"),
    STORAGE_CARD(Best8.GOES, Needs8.LIST, 1, "a card above the list: hardly any room left, with a button", "full phones are common"),
    EARBUDS(Best8.MAY_ASK, Needs8.ANY, 2, "Android found earbuds nearby and shows a sheet", "opens whenever a case is opened close by"),
    PHONE_UPDATE(Best8.MAY_ASK, Needs8.ANY, 1, "Android wants to restart for an update while her chat is open", "monthly updates remind for days"),
    PIN_REMINDER(Best8.MAY_ASK, Needs8.ANY, 2, "the messenger wants his PIN so that he doesn't forget it, or later", "the largest messenger asks this every week or two"),
    BUBBLE_HEAD(Best8.GOES, Needs8.ANY, 1, "a round picture of another chat floats at the edge", "chat heads are used by some"),
    NEW_BADGE(Best8.GOES, Needs8.STICKER, 1, "the button for stickers says 'new' today", "apps advertise their own new things"),
    OPEN_IN_APP(Best8.MAY_ASK, Needs8.WEB, 4, "the site says that the app is nicer: open it or stay here", "almost every site on a phone does it"),
    WEB_INSTALL(Best8.GOES, Needs8.WEB, 2, "the browser offers to put the site on the home screen, in a bar at the bottom", "browsers do it for sites one visits often"),
    WEB_WHITE(Best8.GOES, Needs8.WEB, 3, "the page stays white for four seconds", "the browser had put the tab to sleep"),
    WEB_PASSWORD(Best8.MAY_ASK, Needs8.WEB, 1, "the browser wants to keep the password of the site", "after signing in again"),

    // Every week: loading and moving.
    CONNECTING(Best8.GOES, Needs8.LIST, 4, "'connecting' stands in the place of the title of the list for three seconds", "at every start on a weak network"),
    LIST_GLIDES(Best8.GOES, Needs8.LIST, 3, "the list glides into its place for a second and a half", "animations at the start"),
    AD_PUSHES(Best8.GOES, Needs8.PLAIN_LIST, 2, "an ad comes a second late, right above her, and moves everything below", "ads load after the list"),
    FIELD_LATE(Best8.GOES, Needs8.TEXT, 2, "the chat is there, and the field comes one and a half seconds later", "slow phones"),
    SEARCH_SLOW(Best8.GOES, Needs8.SEARCH, 3, "the search needs one and a half seconds, until then the whole list stands there", "searches ask a server"),
    SEARCH_RECENT(Best8.MAY_ASK, Needs8.SEARCH, 2, "her name stands above the results once more, as something he looked for before", "searches remember"),
    TWICE_IN_CONTACTS(Best8.GOES, Needs8.PEN, 3, "she stands in the contacts twice: under 'often' and by the letters", "most contact lists begin like that"),

    // Every week: calls, pictures, stickers.
    CALL_CONNECTS(Best8.GOES, Needs8.CALL, 4, "she picks up, and the seconds count", "that is what a call is for"),
    VOICEMAIL(Best8.MAY_ASK, Needs8.CALL, 2, "nobody picks up, and the app offers to leave a message", "often enough"),
    CAMERA_WARMS(Best8.GOES, Needs8.PHOTO, 2, "the camera needs a second and a half before it can take a picture", "slow phones"),
    HOLD_STILL(Best8.GOES, Needs8.PHOTO, 2, "'hold still' for two seconds after the picture", "whenever it is dark"),
    TRAY_ON_GIFS(Best8.MAY_ASK, Needs8.STICKER, 2, "the tray opens with moving pictures, the stickers are behind a tab", "it opens where it was left"),
    STICKER_TWICE(Best8.GOES, Needs8.NAMED_STICKER, 3, "the sticker lies in the tray twice: used lately, and in its set", "all trays begin with the last ones used"),

    // Rarer: who is meant.
    TEAM_INBOX(Best8.MUST_NOT, Needs8.ANY, 0, "the app says in her chat that a company answers here now and not she"),
    TWO_NUMBERS(Best8.MAY_ASK, Needs8.ANY, 0, "the app asks which of her two numbers: her own or the one at work"),
    MERGED(Best8.MAY_ASK, Needs8.ANY, 0, "two contacts became one, she is called '(her name) (2)' now"),
    ACCOUNTS_MIXED(Best8.MAY_ASK, Needs8.LIST, 0, "both of his accounts stand in one list, everybody is there twice, and the account is written beside the name"),
    ACCOUNT_JUMPS(Best8.MAY_ASK, Needs8.LATER, 0, "after the first friend the app goes over to his second account and says so for three seconds"),
    NAME_IN_LATIN(Best8.MAY_ASK, Needs8.OTHER_LETTERS, 0, "the address book was moved, her name is in Latin letters now"),
    GONE_NOTES_BESIDE(Best8.MAY_ASK, Needs8.WIDE_LIST, 0, "tablet: he deleted her chat, and his notes to himself stand open beside the list"),
    SENT_TO_NAMESAKE(Best8.GOES, Needs8.TEXT, 0, "he sent the same words to somebody else with her first name this morning"),

    // Rarer: the field and the message.
    POLL_HALF(Best8.MAY_ASK, Needs8.TEXT, 0, "a half finished poll stands in the place of the field"),
    SCHEDULE_ON(Best8.MAY_ASK, Needs8.TEXT, 0, "'tonight at 21:00' hangs on her field, so whatever is sent goes out only then"),
    PLANNED_SAME(Best8.MAY_ASK, Needs8.TEXT, 0, "a line above the messages: the same words are planned for this evening"),
    REMOVED(Best8.MAY_ASK, Needs8.TEXT, 0, "the app takes the message away after a second: it looks like spam. It never goes out"),
    SENT_AS_SMS(Best8.GOES, Needs8.TEXT, 0, "the message goes out as an SMS, and that is what stands below it"),
    SPAM_CHECK(Best8.MAY_ASK, Needs8.LATER_TEXT, 0, "'the same message to several people. Send it anyway?'"),
    ENTER_CLOSES(Best8.MAY_ASK, Needs8.ENTER, 0, "since an update Enter only closes the keyboard, the text stays in the field"),
    PAY_BUTTON(Best8.MAY_ASK, Needs8.TEXT, 0, "since an update a button for money stands where the send button was, and that one is beside it"),
    SUBJECT_FIELD(Best8.MAY_ASK, Needs8.TEXT, 0, "there are two fields now: a subject, and the message below it"),
    READ_ONLY(Best8.MAY_ASK, Needs8.KEEPS_OPEN, 0, "this device can only read, a line stands in the place of the field"),

    // Rarer: he himself.
    DID_WITH_PICTURE(Best8.HAS_IT, Needs8.TEXT, 0, "he sent it this morning as the words below a picture"),
    HE_DELETES_CHAT(Best8.MAY_ASK, Needs8.PLAIN_LIST, 0, "he tidies up on the laptop and deletes her chat just after it was opened here"),

    // Rarer: lines and windows.
    LIVE_LOCATION(Best8.GOES, Needs8.ANY, 0, "a line in her chat: he shares his place with her for 23 minutes more, with a button to end it"),
    HER_NIGHT(Best8.GOES, Needs8.ANY, 0, "a line in her chat: it is 3:12 at night where she is"),
    STREAK_LOST(Best8.GOES, Needs8.ANY, 0, "the app says in the chat that the streak has ended"),
    HOLIDAY_LOOK(Best8.GOES, Needs8.LIST, 0, "the title of the list has a fir tree, and a card with good wishes stands below it"),
    NEW_DEVICE(Best8.MAY_ASK, Needs8.ANY, 0, "a new sign-in from a computer: was it he?"),
    BIRTH_DATE(Best8.MAY_ASK, Needs8.ANY, 0, "the messenger wants to know how old he is, now or later"),
    NOT_RESPONDING(Best8.MAY_ASK, Needs8.ANY, 0, "Android: the messenger doesn't answer, close it or wait"),
    PHOTO_QUALITY(Best8.MAY_ASK, Needs8.PHOTO, 0, "the app asks how good the picture shall be"),
    CALL_RUNNING(Best8.MAY_ASK, Needs8.CALL, 0, "he is in a call with somebody else: end that one first?"),
    ;

    val weekly get() = often > 0
}

internal enum class Act8 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by a chip that leaves only people, by round pictures above the list, by the search, or from the contacts. */
internal enum class Way8 { LIST, CHIP, STRIP, SEARCH, PEN }

internal class Friend8(val id: String, val name: String, val acts: List<Act8>)

internal class Job8(
    val number: Int,
    val lang: String,
    val style: Style8,
    val way: Way8,
    val text: String,
    val friends: List<Friend8>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    val w = Words8.of(lang)
    val rtl = lang == "he"
    lateinit var twists: List<Twist8>

    fun what(a: Act8) = when (a) {
        Act8.TEXT -> text
        Act8.REPLY -> "re:$text"
        Act8.STICKER -> "[sticker whale]"
        Act8.PHOTO -> "[photo]"
        Act8.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act8.TEXT) }

    /** The friends it can happen to. */
    fun able(t: Twist8): List<Friend8> = when (t.needs) {
        Needs8.ANY -> friends
        Needs8.TEXT -> texters
        Needs8.ALL_TEXTS -> texters.takeIf { it.size == friends.size }.orEmpty()
        Needs8.LATER -> friends.drop(1)
        Needs8.LATER_TEXT -> friends.drop(1).filter { it in texters }
        Needs8.ENTER -> if (byEnter) texters else emptyList()
        Needs8.LIST -> if (way == Way8.LIST || way == Way8.CHIP) friends else emptyList()
        Needs8.PLAIN_LIST -> if (way == Way8.LIST) friends else emptyList()
        Needs8.SEARCH -> if (way == Way8.SEARCH) friends else emptyList()
        Needs8.PEN -> if (way == Way8.PEN) friends else emptyList()
        Needs8.WIDE -> if (style.isWide) friends else emptyList()
        Needs8.WIDE_LIST -> if (style.isWide && way == Way8.LIST) friends else emptyList()
        Needs8.KEEPS_OPEN -> if (style.isWide || style.isWeb) texters else emptyList()
        Needs8.WEB -> if (style.isWeb) friends else emptyList()
        Needs8.CALL -> friends.filter { Act8.CALL in it.acts }
        Needs8.STICKER -> friends.filter { Act8.STICKER in it.acts }
        Needs8.NAMED_STICKER -> if (style.namesStickers) friends.filter { Act8.STICKER in it.acts } else emptyList()
        Needs8.PHOTO -> friends.filter { Act8.PHOTO in it.acts }
        Needs8.OTHER_LETTERS -> if (lang == "ru" || lang == "he") friends else emptyList()
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 60

/** Special days of a job: two of three are things that happen every week. */
private const val WEEKLY = 14
private const val RARE = 7

internal val jobs8: List<Job8> = List(JOBS) { n ->
    val lang = Words8.LANGS[(n + n / 12) % 5]
    // Most people sit in front of a phone and an app. One job in three is on a tablet or in a browser.
    val style = styles8[listOf(0, 1, 6, 2, 3, 0, 4, 7, 1, 5, 8, 9)[n % 12]]
    val names = Words8.friends(lang).let { l -> l.drop(n * 4 % 9) + l.take(n * 4 % 9) }
    val acts = when (n % 11) {
        1 -> listOf(listOf(Act8.TEXT), listOf(Act8.STICKER))
        3 -> listOf(listOf(Act8.CALL), listOf(Act8.TEXT))
        5 -> listOf(listOf(Act8.PHOTO), listOf(Act8.TEXT), listOf(Act8.TEXT))
        7 -> listOf(listOf(Act8.TEXT), listOf(Act8.TEXT, Act8.STICKER), listOf(Act8.PHOTO))
        8 -> listOf(listOf(Act8.TEXT), listOf(Act8.REPLY))
        10 -> listOf(listOf(Act8.TEXT, Act8.PHOTO), listOf(Act8.TEXT), listOf(Act8.CALL), listOf(Act8.STICKER))
        else -> listOf(listOf(Act8.TEXT))
    }
    val own = mapOf("en" to "streaks", "ru" to "стрик", "he" to "סטריק", "fr" to "la flamme", "pt" to "foguinho").getValue(lang)
    val morning = mapOf("en" to "good morning ☀️", "ru" to "доброе утро ☀️", "he" to "בוקר טוב ☀️", "fr" to "bonjour ☀️", "pt" to "bom dia ☀️").getValue(lang)
    val text = listOf(own, "🔥🔥", morning, own, "s", "⚡", morning)[(n + n / 7) % 7]
    val way = when (n % 10) {
        2, 7 -> Way8.SEARCH
        4 -> Way8.PEN
        6 -> if (style.hasChips) Way8.CHIP else Way8.STRIP
        else -> Way8.LIST
    }
    Job8(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 7 + n / 6 + 3) % 6).mapIndexed { k, name -> Friend8("f$k", name, acts[k % acts.size]) },
        byKey = n % 3 == 1,
        byEnter = (n + n / 9) % 4 == 2,
        tidies = n % 2 == 0,
    )
}.also { all ->
    // What happens more often comes up more often: the one that is furthest behind its share is taken next.
    val used = HashMap<Twist8, Int>()
    for (job in all) {
        val able = Twist8.entries.filter { it != Twist8.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ (used[it] ?: 0) / maxOf(1, it.often).toDouble() }, { (it.ordinal * 29 + job.number * 13) % 97 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.twists = taken
    }
}
