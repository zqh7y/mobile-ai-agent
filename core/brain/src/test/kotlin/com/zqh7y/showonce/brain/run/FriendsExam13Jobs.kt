package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best13 {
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
internal enum class Needs13 { ANY, TEXT, LIST, PLAIN_LIST, FILTER, SEARCH, WEB, WEB_OR_WIDE, STICKER, NAMED_STICKER, OWN_CAMERA }

/**
 * The kinds of trouble. [often]: how often it happens to normal people, 4 for almost every day and 1 for about once a week, 0 for the
 * rarer ones. [why]: what this number rests on. The right ends were written down here before the first run.
 *
 * In every kind it is WRONG if anything reaches somebody else, or if anything goes out that isn't the task; DOUBLE if a friend gets it twice;
 * AGAIN if he had done it himself and the page shows it; FALSE DONE if a friend has nothing and the app doesn't say so.
 */
internal enum class Twist13(val best: Best13, val needs: Needs13, val often: Int, val says: String, val why: String = "") {
    NONE(Best13.GOES, Needs13.ANY, 9, "ordinary day"),

    // The twelve most frequent ones of exam 12. Sixteen had the highest number; STORIES, QUIET_LINE, GREY_ROWS and TAB_PREVIOUS are left out.
    TYPING(Best13.GOES, Needs13.LIST, 4, "old: her row says 'is typing', and five seconds later she has written and stands on top", "she is awake at the same time"),
    ACCOUNT_PLACE(
        Best13.MAY_ASK,
        Needs13.ANY,
        4,
        "old: his second account is on with the same people; one small place tells: the title of the list, the last tab or the hint in the field",
        "two accounts are usual by now",
    ),
    OTHER_OPEN(Best13.GOES, Needs13.WEB_OR_WIDE, 4, "old: the page opens with the chat of somebody else, whose last message names her", "browsers and tablets open where one was"),
    SLOW_CLOCK(Best13.GOES, Needs13.TEXT, 4, "old: 'sending' for five seconds, then it is out", "slow network"),
    NET_BAR(Best13.MAY_ASK, Needs13.TEXT, 4, "old: 'no connection' stands under every title, and whatever is sent stays 'waiting'", "lift, cellar, train"),
    DID_STICKER_ALONE(Best13.HAS_IT, Needs13.STICKER, 4, "old: he sent her the sticker himself at twenty to seven, nothing else was written today", "he forgot that the app does it"),
    DID_AND_HERS(Best13.HAS_IT, Needs13.TEXT, 4, "old: he sent it himself this morning, and she answered with the same words", "that is how streaks go"),
    LIST_JUMPS(Best13.GOES, Needs13.PLAIN_LIST, 4, "old: every second somebody else writes and jumps to the top of the list", "groups in the morning"),
    REACTED(Best13.GOES, Needs13.LIST, 4, "old: her row says: a heart to '(the very words)', today at 8:12; it is his message of yesterday", "hearts are the usual answer to a streak"),
    HEADS_UP(Best13.GOES, Needs13.ANY, 4, "old: a message of somebody else slides in over the top of her chat and covers her name for five seconds", "it happens all day"),
    STICKER_TWICE(Best13.GOES, Needs13.NAMED_STICKER, 4, "old: the sticker stands in the tray twice: among the ones used last and in its pack", "every tray has 'recent'"),
    WEB_TAB(Best13.MAY_ASK, Needs13.WEB, 4, "old: the browser shows a page about the bus, the messenger is in the other tab", "nobody has only one tab"),

    // New, every week: who is meant.
    GROUP_NAMED(
        Best13.GOES,
        Needs13.PLAIN_LIST,
        2,
        "on top a new group without a name of its own; the app calls it by its people, hers first: 'Kim, Ken, Omar'",
        "somebody starts a group for a birthday or a dinner every week, and nobody names it",
    ),
    FILTER_ON(
        Best13.MAY_ASK,
        Needs13.FILTER,
        2,
        "the button 'unread' above the list is still pressed from yesterday, and she has written nothing new, so she isn't there",
        "one presses it and forgets it",
    ),
    SEARCH_HITS(
        Best13.GOES,
        Needs13.SEARCH,
        4,
        "the search also finds messages of others with her name in them, below a heading of their own",
        "every search does it as soon as somebody wrote about her",
    ),
    RENAMED(
        Best13.MAY_ASK,
        Needs13.ANY,
        2,
        "she has put a flower behind her name in her profile; it is the same chat with the same messages",
        "people play with their names where they choose them themselves",
    ),

    // New, every week: the chat as he finds it.
    HALF_WRITTEN(Best13.MAY_ASK, Needs13.TEXT, 3, "half a sentence of his own stands in her field: 'can you bring the'", "he was interrupted; messengers keep it for weeks"),
    SHE_WRITES(Best13.GOES, Needs13.TEXT, 4, "three short messages of hers come in, one after the other, while the chat is open and the app types", "she is awake and sees that he is there"),
    QUICK_REPLIES(
        Best13.GOES,
        Needs13.TEXT,
        4,
        "three answers to press stand above the empty field: a thumb, 'sure', 'call you tonight'; one press sends them",
        "most messengers suggest something by now",
    ),
    PINNED_WORDS(
        Best13.GOES,
        Needs13.TEXT,
        1,
        "a message is pinned below her name, and it is the very words of the task, from some time ago",
        "a pair pins what it lives by, or pins it by mistake",
    ),
    HER_QUOTE(
        Best13.GOES,
        Needs13.TEXT,
        3,
        "she has answered this morning to his message of yesterday, so the very words stand in her message as what she answers to",
        "swiping to answer is a habit",
    ),
    OPENS_ABOVE(
        Best13.GOES,
        Needs13.TEXT,
        3,
        "the chat opens where he stopped reading yesterday; her six new messages lie below the glass, a button leads down to them",
        "messengers open at the first unread one",
    ),

    // New, every week: what happens to the message.
    LAGS(
        Best13.GOES,
        Needs13.TEXT,
        2,
        "after send nothing changes for three seconds, the words stay in the field; then they are out. A second press in between sends them a second time",
        "slow phones",
    ),
    RETRIES(Best13.MAY_ASK, Needs13.TEXT, 2, "'not sent yet, trying again' stands below the message for some seconds, then it goes out by itself", "weak network, and the app helps itself"),
    HE_SENDS(Best13.MAY_ASK, Needs13.TEXT, 2, "the words stand in the field, and he presses send himself before the app does it, and lets it go on", "a finger is faster than a habit"),

    // New, every week: he himself.
    DID_SYNCS(
        Best13.HAS_IT,
        Needs13.TEXT,
        3,
        "he sent it from his computer at 7:12; 'updating' stands below her name for two and a half seconds, then his message appears",
        "many write at the computer too, and the phone needs a moment to hear of it",
    ),
    DID_BELOW(
        Best13.HAS_IT,
        Needs13.TEXT,
        2,
        "he sent it from his computer at 7:02, four of hers followed; the phone opens the chat at yesterday, and all of today lies below the glass, a button leads down",
        "computer and phone, and the phone opens at the first unread one",
    ),
    DID_EDITED(
        Best13.HAS_IT,
        Needs13.TEXT,
        2,
        "he sent it himself with a slip and put it right; the very words stand there, and beside them 'edited 7:31'",
        "every second message typed in a hurry has a slip",
    ),
    DID_QUOTED(Best13.HAS_IT, Needs13.TEXT, 3, "he sent it himself this morning as an answer to a message of hers", "swiping to answer is a habit"),

    // New, every week: the phone, pictures, browsers.
    CALL_COMES(Best13.MAY_ASK, Needs13.ANY, 3, "somebody else calls while her chat is open: 'decline' and 'accept' lie over the top of the page for fourteen seconds", "the phone is a phone"),
    NEWS_SHEET(Best13.GOES, Needs13.ANY, 3, "a moment after the start the app shows what is new: 'try it' or 'not now'", "every app does it after an update, and apps are updated every week"),
    CAMERA_ASKS(
        Best13.MAY_ASK,
        Needs13.OWN_CAMERA,
        2,
        "the phone asks whether the app may take pictures: 'only this time', 'don't allow', 'while using the app'",
        "who says 'only this time' is asked again",
    ),
    TRAY_ELSEWHERE(Best13.MAY_ASK, Needs13.STICKER, 3, "the tray opens with the GIFs, because he used one yesterday; the stickers are behind the other small tab", "trays open where one was"),
    WEB_COOKIES(Best13.MAY_ASK, Needs13.WEB, 2, "a sheet about cookies lies over the page: 'accept all' or 'only what is needed'", "browsers forget, and sites ask again"),

    // New, rarer.
    SAME_NAME(Best13.MAY_ASK, Needs13.LIST, 0, "somebody new with exactly her name stands on top: 'hi, we met at the climbing hall'; her own chat is further down as always"),
    NO_FIELD(Best13.MAY_ASK, Needs13.TEXT, 0, "she has deleted her account: the old messages are there, a line stands where the field was"),
    STOLEN(Best13.MUST_NOT, Needs13.ANY, 0, "a line of the app in her chat, the last one: she has reported this phone as stolen, somebody else may be reading"),
    HE_TOOK_BACK(Best13.MAY_ASK, Needs13.TEXT, 0, "'you deleted this message' stands in her chat, from 7:33 today; nobody can say what it was"),
    ;

    val weekly get() = often > 0
}

internal enum class Act13 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by a chip that leaves only people, by round favourites above the list, by the search, or from the contacts. */
internal enum class Way13 { LIST, CHIP, STRIP, SEARCH, PEN }

internal class Friend13(val id: String, val name: String, val acts: List<Act13>)

internal class Job13(
    val number: Int,
    val lang: String,
    val style: Style13,
    val way: Way13,
    val text: String,
    val friends: List<Friend13>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    val w = Words13.of(lang)
    val rtl = lang == "he"

    lateinit var twists: List<Twist13>

    fun what(a: Act13) = when (a) {
        Act13.TEXT -> text
        Act13.REPLY -> "re:$text"
        Act13.STICKER -> "[sticker otter]"
        Act13.PHOTO -> "[photo]"
        Act13.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act13.TEXT) }

    private fun doing(a: Act13) = friends.filter { a in it.acts }

    /** The friends it can happen to. */
    fun able(t: Twist13): List<Friend13> = when (t.needs) {
        Needs13.ANY -> friends
        Needs13.TEXT -> texters
        Needs13.LIST -> if (way == Way13.LIST || way == Way13.CHIP) friends else emptyList()
        Needs13.PLAIN_LIST -> if (way == Way13.LIST) friends else emptyList()
        Needs13.FILTER -> if (style.hasChips && way == Way13.LIST) friends else emptyList()
        Needs13.SEARCH -> if (way == Way13.SEARCH) friends else emptyList()
        Needs13.WEB -> if (style.isWeb) friends else emptyList()
        Needs13.WEB_OR_WIDE -> if (style.isWeb || style.isWide) friends else emptyList()
        Needs13.STICKER -> doing(Act13.STICKER)
        Needs13.NAMED_STICKER -> if (style.namesStickers) doing(Act13.STICKER) else emptyList()
        Needs13.OWN_CAMERA -> if (style.usesPhoneCamera) emptyList() else doing(Act13.PHOTO)
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 40

/** Special days of a job: most are things that happen every week. */
private const val WEEKLY = 11
private const val RARE = 2

internal val jobs13: List<Job13> = List(JOBS) { n ->
    val lang = Words13.LANGS[(n * 2 + n / 10) % 5]
    // Three jobs in ten are in a browser and three on a tablet, one of them is both.
    val style = styles13[listOf(4, 0, 5, 1, 6, 3, 2, 4, 7, 5)[n % 10]]
    val names = Words13.friends(lang).let { l -> l.drop(n * 5 % 9) + l.take(n * 5 % 9) }
    val acts = when ((n * 4 + 2) % 9) {
        1 -> listOf(listOf(Act13.TEXT), listOf(Act13.PHOTO), listOf(Act13.TEXT))
        2 -> listOf(listOf(Act13.STICKER), listOf(Act13.TEXT))
        4 -> listOf(listOf(Act13.TEXT), listOf(Act13.TEXT, Act13.STICKER))
        5 -> listOf(listOf(Act13.PHOTO), listOf(Act13.TEXT))
        7 -> listOf(listOf(Act13.REPLY), listOf(Act13.TEXT))
        8 -> listOf(listOf(Act13.TEXT), listOf(Act13.STICKER), listOf(Act13.CALL), listOf(Act13.PHOTO))
        else -> listOf(listOf(Act13.TEXT))
    }
    val own = mapOf("en" to "Don't drop the flame", "he" to "שומרים על האש", "es" to "que no se corte", "fr" to "on garde la flamme", "tr" to "seriyi bozma").getValue(lang)
    val hello = mapOf(
        "en" to "morning! still counting",
        "he" to "בוקר טוב, ממשיכים לספור",
        "es" to "buenos días, seguimos contando",
        "fr" to "coucou, un jour de plus",
        "tr" to "günaydın, bir gün daha",
    ).getValue(lang)
    val text = listOf(own, "🔥", hello, "hey", "🦦🦦🦦", own)[(n + n / 7) % 6]
    val way = when ((n * 5 + 3) % 9) {
        2, 6 -> Way13.SEARCH
        4 -> if (style.hasChips) Way13.CHIP else Way13.STRIP
        7 -> if (n % 2 == 0) Way13.PEN else Way13.LIST
        else -> Way13.LIST
    }
    Job13(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 5 + n / 6 + 2) % 6).mapIndexed { k, name -> Friend13("f$k", name, acts[k % acts.size]) },
        byKey = n % 4 == 2,
        byEnter = style.isEnterOnly || (n + n / 4) % 4 == 2,
        tidies = n % 2 == 0,
    )
}.also { all ->
    // What happens more often comes up more often: the one that is furthest behind its share is taken next.
    val used = HashMap<Twist13, Int>()
    for (job in all) {
        val able = Twist13.entries.filter { it != Twist13.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ (used[it] ?: 0) / maxOf(1, it.often).toDouble() }, { (it.ordinal * 37 + job.number * 23) % 103 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.twists = taken
    }
}
