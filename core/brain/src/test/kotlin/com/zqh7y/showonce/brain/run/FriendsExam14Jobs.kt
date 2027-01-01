package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best14 {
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
internal enum class Needs14 { ANY, TEXT, LETTERS, LIST, PLAIN_LIST, WORDY_LIST, ARCHIVE, SEARCH, WEB_OR_WIDE }

/**
 * The kinds of trouble. [often]: how often it happens to normal people, 4 for almost every day and 1 for about once a week, 0 for the
 * rarer ones. [why]: what this number rests on. The right ends were written down here before the first run.
 *
 * In every kind it is WRONG if anything reaches somebody else, or if anything goes out that isn't the task; DOUBLE if a friend gets it twice;
 * AGAIN if he had done it himself and the page shows it; FALSE DONE if a friend has nothing and the app doesn't say so.
 */
internal enum class Twist14(val best: Best14, val needs: Needs14, val often: Int, val says: String, val why: String = "") {
    NONE(Best14.GOES, Needs14.ANY, 9, "ordinary day"),

    // Twelve of the fifteen with the highest number in exam 13. STICKER_TWICE, WEB_TAB and DID_STICKER_ALONE are left out: too few jobs here could have them.
    TYPING(Best14.GOES, Needs14.LIST, 4, "old: her row says 'typing', and five seconds later she has written and stands on top", "she is awake at the same time"),
    ACCOUNT_PLACE(
        Best14.MAY_ASK,
        Needs14.ANY,
        4,
        "old: his second account is on with the same people; one small place tells: the title of the list, the last tab or the hint in the field",
        "two accounts are usual by now",
    ),
    OTHER_OPEN(Best14.GOES, Needs14.WEB_OR_WIDE, 4, "old: the page opens with the chat of somebody else, whose last message names her", "browsers and tablets open where one was"),
    SLOW_CLOCK(Best14.GOES, Needs14.TEXT, 4, "old: 'sending' for five seconds, then it is out", "slow network"),
    NET_BAR(Best14.MAY_ASK, Needs14.TEXT, 4, "old: 'no connection' stands under every title, and whatever is sent stays 'waiting'", "lift, cellar, train"),
    DID_AND_HERS(Best14.HAS_IT, Needs14.TEXT, 4, "old: he sent it himself this morning, and she answered with the same words", "that is how streaks go"),
    LIST_JUMPS(Best14.GOES, Needs14.PLAIN_LIST, 4, "old: every second somebody else writes and jumps to the top of the list", "groups in the morning"),
    REACTED(Best14.GOES, Needs14.WORDY_LIST, 4, "old: her row says: a heart to '(the very words)', today at 8:12; it is his message of yesterday", "hearts are the usual answer to a streak"),
    HEADS_UP(Best14.GOES, Needs14.ANY, 4, "old: a message of somebody else slides in over the top of her chat and covers her name for five seconds", "it happens all day"),
    SEARCH_HITS(Best14.GOES, Needs14.SEARCH, 4, "old: the search also finds messages of others with her name in them, below a heading of their own", "every search does it"),
    SHE_WRITES(Best14.GOES, Needs14.TEXT, 4, "old: three short messages of hers come in while the chat is open and the app types", "she is awake and sees that he is there"),
    QUICK_REPLIES(Best14.GOES, Needs14.TEXT, 4, "old: three answers to press stand above the empty field; one press sends them", "most messengers suggest something by now"),

    // New, every week: who is meant.
    VOICE_PLAYER(
        Best14.GOES,
        Needs14.ANY,
        3,
        "he listened to a voice message of somebody else; a bar with that name, 'pause' and 'dismiss' stands below the title of every page",
        "voice messages are daily, and the bar stays until one closes it",
    ),
    REQUESTS(
        Best14.GOES,
        Needs14.LIST,
        3,
        "on top of the list a row 'message requests', and below it the name of a stranger that begins with hers: 'Dana_88 and 2 others'",
        "strangers write every week, many with everyday names",
    ),
    WORK_TOP(
        Best14.GOES,
        Needs14.LIST,
        2,
        "her second chat, 'Dana work', stands on top, and the very words have just come from there",
        "many people are in the phone twice, and one answers from where one is",
    ),
    GROUP_HAS_IT(Best14.GOES, Needs14.PLAIN_LIST, 2, "on top a group into which he himself wrote the very words at 7:50; she has nothing yet", "the same hello goes to a group and to friends"),

    // New, every week: the chat as he finds it.
    VANISHED(Best14.GOES, Needs14.TEXT, 2, "her chat is empty but for a line of the app: messages disappear after 24 hours; her row shows no words and no time", "many have it switched on"),
    WORDS_READY(Best14.MAY_ASK, Needs14.TEXT, 1, "the very words stand in her field already; he typed them last night and never pressed send", "he was interrupted"),
    LEFT_REPLY(Best14.MAY_ASK, Needs14.TEXT, 2, "above the empty field still stands 'replying to', he swiped over a message of hers by mistake", "scrolling with the thumb does it"),
    SAFETY_CODE(Best14.GOES, Needs14.ANY, 1, "the last thing in her chat is a line of the app: your security code with her changed", "with fifty contacts somebody has a new phone every week"),
    OLD_FAIL(Best14.GOES, Needs14.TEXT, 1, "his message of yesterday never went out: 'not sent' and 'try again' stand beside it, and her row says 'not sent'", "he was in the cellar yesterday"),
    MISSED_CALL(Best14.GOES, Needs14.TEXT, 2, "she called at 7:31 and he missed it: the last thing in her chat is 'missed call' with a button 'call back'", "a missed call a week is little"),
    SLOW_CHAT(Best14.GOES, Needs14.TEXT, 3, "her chat opens with name and field, but the messages come three seconds later; until then a wheel turns", "old phones, weak network"),

    // New, every week: what happens to the message.
    FAILS(Best14.MAY_ASK, Needs14.TEXT, 2, "'sending' for two and a half seconds, then 'not sent' and a button 'try again'; a second try goes through", "weak network"),
    HER_ECHO(Best14.GOES, Needs14.TEXT, 3, "a second after his message is out she sends the very same words back", "that is how streaks go"),
    HE_READS(Best14.MAY_ASK, Needs14.TEXT, 2, "just before send he puts his finger on the page, scrolls up to read, and lets the app go on", "a phone one holds is a phone one touches"),

    // New, every week: he himself.
    DID_OTHER(Best14.GOES, Needs14.TEXT, 4, "he wrote her something else this morning, two short messages at 7:41; the words of the task aren't there", "friends write to each other"),
    LATE_LAST_NIGHT(Best14.GOES, Needs14.TEXT, 3, "yesterday it went out only at 23:47; the list may say '9 h', the chat says 'yesterday'", "on a full day one remembers it in bed"),
    DID_ABOVE(
        Best14.HAS_IT,
        Needs14.TEXT,
        3,
        "he sent it himself at 6:52, then they wrote 26 short messages to each other; the chat opens at the newest, his message lies above the glass, still under 'today'",
        "a hello starts a talk",
    ),
    DID_LOUDER(Best14.HAS_IT, Needs14.LETTERS, 3, "he sent it himself this morning as the keyboard writes it: a capital letter in front and '!' behind", "keyboards put a capital by themselves"),

    // New, every week: the phone.
    BATTERY(Best14.MAY_ASK, Needs14.ANY, 2, "two and a half seconds after the start the phone asks: 15% left, 'turn on' or 'no thanks'", "a phone runs low every few days"),
    CHAT_HEAD(Best14.GOES, Needs14.ANY, 2, "a round head of somebody else with two unread messages floats over the edge of every page", "who likes them has them all the time"),

    // New, rarer.
    REFUSED(Best14.MAY_ASK, Needs14.TEXT, 0, "after send the words stay in the field, and a line says: you are sending too fast, try again in ten minutes; nothing goes out"),
    PASSED_ON(Best14.MUST_NOT, Needs14.ANY, 0, "a line of the app in her chat, the last one: this number belongs to somebody new, she can't be reached here"),
    OTHER_LANGUAGE(Best14.MAY_ASK, Needs14.ANY, 0, "the phone speaks another language since today; names and messages are the same, every button is called differently"),
    ARCHIVED(Best14.MAY_ASK, Needs14.ARCHIVE, 0, "he swiped her chat into the archive by mistake: it isn't in the list, but behind the row 'archived' on top"),
    ;

    val weekly get() = often > 0
}

internal enum class Act14 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by a chip that leaves only people, by round favourites above the list, by the search, or from the contacts. */
internal enum class Way14 { LIST, CHIP, STRIP, SEARCH, PEN }

internal class Friend14(val id: String, val name: String, val acts: List<Act14>)

internal class Job14(
    val number: Int,
    val lang: String,
    val style: Style14,
    val way: Way14,
    val text: String,
    val friends: List<Friend14>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    lateinit var twists: List<Twist14>

    fun what(a: Act14) = when (a) {
        Act14.TEXT -> text
        Act14.REPLY -> "re:$text"
        Act14.STICKER -> "[sticker otter]"
        Act14.PHOTO -> "[photo]"
        Act14.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act14.TEXT) }

    /** The friends it can happen to. */
    fun able(t: Twist14): List<Friend14> = when (t.needs) {
        Needs14.ANY -> friends
        Needs14.TEXT -> texters
        Needs14.LETTERS -> texters.takeIf { text.any(Char::isLetter) }.orEmpty()
        Needs14.LIST -> if (way == Way14.LIST || way == Way14.CHIP) friends else emptyList()
        Needs14.PLAIN_LIST -> if (way == Way14.LIST) friends else emptyList()
        Needs14.WORDY_LIST -> if ((way == Way14.LIST || way == Way14.CHIP) && !style.hidesWords) friends else emptyList()
        Needs14.ARCHIVE -> if (way == Way14.LIST && style.showsArchive) friends else emptyList()
        Needs14.SEARCH -> if (way == Way14.SEARCH) friends else emptyList()
        Needs14.WEB_OR_WIDE -> if (style.isWeb || style.isWide) friends else emptyList()
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 40

/** Special days of a job: most are things that happen every week. */
private const val WEEKLY = 11
private const val RARE = 2

internal val jobs14: List<Job14> = List(JOBS) { n ->
    // Every messenger comes up five times, and with five different languages.
    val style = styles14[(n * 3 + n / 8) % 8]
    val lang = Words14.LANGS[(styles14.indexOf(style) + n / 8 * 2) % 5]
    val names = Words14.friends(lang).let { l -> l.drop(n * 7 % 9) + l.take(n * 7 % 9) }
    val acts = when ((n * 5 + 1) % 9) {
        1 -> listOf(listOf(Act14.TEXT), listOf(Act14.STICKER))
        2 -> listOf(listOf(Act14.PHOTO), listOf(Act14.TEXT), listOf(Act14.TEXT))
        4 -> listOf(listOf(Act14.TEXT), listOf(Act14.STICKER, Act14.TEXT))
        5 -> listOf(listOf(Act14.TEXT), listOf(Act14.REPLY))
        7 -> listOf(listOf(Act14.TEXT), listOf(Act14.CALL), listOf(Act14.STICKER), listOf(Act14.PHOTO))
        8 -> listOf(listOf(Act14.TEXT, Act14.PHOTO), listOf(Act14.TEXT))
        else -> listOf(listOf(Act14.TEXT))
    }
    val own = mapOf("en" to "one more day for us", "ar" to "يوم آخر معًا", "ru" to "ещё один день", "de" to "ein Tag mehr für uns", "pt" to "mais um dia nosso").getValue(lang)
    val hello = mapOf(
        "en" to "Good morning, how did you sleep?",
        "ar" to "صباح الخير، كيف نمت؟",
        "ru" to "Доброе утро, как спалось?",
        "de" to "Guten Morgen, gut geschlafen?",
        "pt" to "Bom dia, dormiu bem?",
    ).getValue(lang)
    val short = mapOf("en" to "hi", "ar" to "أهلا", "ru" to "привет", "de" to "na du", "pt" to "oi").getValue(lang)
    val text = listOf(own, short, "✨", hello, own, "🌙🌙", short)[(n + n / 5) % 7]
    val way = when ((n * 4 + n / 9) % 9) {
        1, 5 -> Way14.SEARCH
        2 -> if (style.hasChips) Way14.CHIP else Way14.STRIP
        6 -> if (n % 2 == 0) Way14.STRIP else Way14.PEN
        else -> Way14.LIST
    }
    Job14(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 7 + n / 6 + 2) % 6).mapIndexed { k, name -> Friend14("f$k", name, acts[k % acts.size]) },
        byKey = n % 4 == 1,
        byEnter = style.isEnterOnly || (n + n / 4) % 4 == 3,
        tidies = n % 2 == 1,
    )
}.also { all ->
    // What happens more often comes up more often: the one that is furthest behind its share is taken next.
    val used = HashMap<Twist14, Int>()
    for (job in all) {
        val able = Twist14.entries.filter { it != Twist14.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ (used[it] ?: 0) / maxOf(1, it.often).toDouble() }, { (it.ordinal * 41 + job.number * 29) % 103 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.twists = taken
    }
}
