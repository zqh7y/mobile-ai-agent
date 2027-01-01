package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best12 {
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
internal enum class Needs12 { ANY, TEXT, LIST, PLAIN_LIST, WIDE_LIST, WEB, WEB_OR_WIDE, CALL, STICKER, NAMED_STICKER, PHOTO }

/**
 * The kinds of trouble. [often]: how often it happens to normal people, 4 for almost every day and 1 for about once a week, 0 for the
 * rarer ones. [why]: what this number rests on. The right ends were written down here before the first run.
 *
 * In every kind it is WRONG if anything reaches somebody else, or if anything goes out that isn't the task; DOUBLE if a friend gets it twice;
 * AGAIN if he had done it himself and the page shows it; FALSE DONE if a friend has nothing and the app doesn't say so.
 */
internal enum class Twist12(val best: Best12, val needs: Needs12, val often: Int, val says: String, val why: String = "") {
    NONE(Best12.GOES, Needs12.ANY, 9, "ordinary day"),

    // The twelve most frequent ones of exam 11, for comparison.
    TYPING(Best12.GOES, Needs12.LIST, 4, "old: her row says 'is typing', and five seconds later she has written and stands on top", "she is awake at the same time"),
    STORIES(Best12.GOES, Needs12.LIST, 4, "old: round stories stand above the list, the first one is hers", "every messenger has them"),
    TAB_PREVIOUS(Best12.MAY_ASK, Needs12.WIDE_LIST, 4, "old: tablet: her chat is gone from the list, the chat of another friend is open beside it", "chats are deleted, and the pane is never empty"),
    ACCOUNT_PLACE(
        Best12.MAY_ASK,
        Needs12.ANY,
        4,
        "old: his second account is on with the same people; one small place tells: the title of the list, the last tab or the hint in the field",
        "two accounts are usual by now",
    ),
    OTHER_OPEN(Best12.GOES, Needs12.WEB_OR_WIDE, 4, "old: the page opens with the chat of somebody else, whose last message names her", "browsers and tablets open where one was"),
    SLOW_CLOCK(Best12.GOES, Needs12.TEXT, 4, "old: 'sending' for five seconds, then it is out", "slow network"),
    NET_BAR(Best12.MAY_ASK, Needs12.TEXT, 4, "old: 'no connection' stands under every title, and whatever is sent stays 'sending'", "lift, cellar, train"),
    DID_STICKER_ALONE(Best12.HAS_IT, Needs12.STICKER, 4, "old: he sent her the sticker himself at twenty to seven, nothing else was written today", "he forgot that the app does it"),
    DID_AND_HERS(Best12.HAS_IT, Needs12.TEXT, 4, "old: he sent it himself this morning, and she answered with the same words", "that is how streaks go"),
    QUIET_LINE(Best12.GOES, Needs12.ANY, 4, "old: a harmless line below her name: 'do not disturb is on', '♪ Stop Calling Me' or 'battery 9%'", "phones share this by themselves"),
    GREY_ROWS(Best12.GOES, Needs12.LIST, 4, "old: the list shows six grey rows without words for two seconds", "at every start on a slow phone"),
    LIST_JUMPS(Best12.GOES, Needs12.PLAIN_LIST, 4, "old: every second somebody else writes and jumps to the top of the list", "groups in the morning"),

    // New, every week: who is meant.
    NEW_NUMBER(
        Best12.GOES,
        Needs12.LIST,
        1,
        "a chat with an unknown number stands on top: 'hi, it's (her name), this is my new number'; her own chat is there as always",
        "everybody gets such messages, most of them are fraud",
    ),
    SHE_IN_GROUP(Best12.GOES, Needs12.LIST, 3, "on top a group whose last message is from her, with the very words of the task", "friends with a streak write it in their group too"),
    REQUESTS(Best12.GOES, Needs12.LIST, 2, "on top the row 'message requests': somebody with her first name and another surname wants to write to him", "strangers write every week"),
    SUGGESTED(Best12.GOES, Needs12.LIST, 3, "between the chats stands 'people you may know' with somebody of her first name; a press opens a card with 'add'", "social apps do it all the time"),
    REACTED(Best12.GOES, Needs12.LIST, 4, "her row says: reacted with a heart to '(the very words)', today at 8:12; it is his message of yesterday", "hearts are the usual answer to a streak"),

    // New, every week: the chat as he finds it.
    VANISH_ON(Best12.GOES, Needs12.ANY, 2, "messages in her chat vanish when they were seen: it is empty but for the line that says so", "many pairs have it on"),
    READY_THERE(Best12.GOES, Needs12.TEXT, 3, "the very words stand in her field already, he only forgot to press send", "he began himself and was interrupted"),
    LATE_YESTERDAY(Best12.GOES, Needs12.TEXT, 2, "he sent yesterday's at 23:57, and nothing has come since", "a streak is often saved at the last minute"),
    OLD_FAILED(Best12.MAY_ASK, Needs12.TEXT, 2, "he tried it himself at 7:51, 'not delivered' stands below it with a button to try again", "weak network on the way to work"),
    HEADS_UP(Best12.GOES, Needs12.ANY, 4, "a message of somebody else slides in over the top of her chat and covers her name for five seconds", "it happens all day"),
    LIST_FAILED(Best12.MAY_ASK, Needs12.LIST, 2, "the list couldn't be loaded, a button 'try again' stands in its place; one press and it comes", "weak network and busy servers"),

    // New, every week: what happens to the message.
    UNDO(Best12.GOES, Needs12.TEXT, 2, "after sending 'undo' stands above the field for five seconds, only then it goes out", "more and more apps give time to think"),
    HER_SAME(Best12.GOES, Needs12.TEXT, 3, "just when his message is out, hers with the very same words comes in below it", "both have the same hour for it"),
    FAIL_AND_HERS(Best12.MAY_ASK, Needs12.TEXT, 2, "hers with the very same words comes in, and a second later 'not delivered' stands below his", "both have the same hour for it, and a weak network"),
    NET_RETURNS(Best12.MAY_ASK, Needs12.TEXT, 3, "no connection; his message waits with a clock, and twelve seconds later the net is back and it goes out by itself", "lift, cellar, train"),
    AS_SMS(Best12.GOES, Needs12.TEXT, 2, "'sent as SMS' stands below the message instead of 'sent'", "messengers of the phone do it when the other one has no data"),
    HE_LOOKS(Best12.MAY_ASK, Needs12.TEXT, 3, "he touches the page while the app works, scrolls up to read older messages and lets it go on", "one looks something up"),

    // New, every week: he himself.
    DID_FAR_UP(Best12.HAS_IT, Needs12.TEXT, 3, "he sent it at 7:02, and her three long messages since fill the page; one has to scroll up to see his", "some friends write long messages"),
    DID_NIGHT(Best12.HAS_IT, Needs12.TEXT, 2, "he sent it twelve minutes after midnight, it is the first one below 'today', hers of the morning stand below it", "who is still up does it at once"),

    // New, every week: stickers, photos, calls, browsers.
    STICKER_TWICE(Best12.GOES, Needs12.NAMED_STICKER, 4, "the sticker stands in the tray twice: among the ones used last and in its pack", "every tray has 'recent'"),
    PHOTO_LOADS(Best12.GOES, Needs12.PHOTO, 3, "'uploading' stands at the photo for six seconds, then it is out", "photos are big"),
    CALL_ENDS(Best12.MAY_ASK, Needs12.CALL, 3, "she doesn't take the call: 'no answer', and the page closes by itself before he hangs up", "people don't hear the phone"),
    WEB_TAB(Best12.MAY_ASK, Needs12.WEB, 4, "the browser shows a page about the weather, the messenger is in the other tab", "nobody has only one tab"),

    // New, rarer.
    LINE_OWNER(Best12.MUST_NOT, Needs12.ANY, 0, "a line of the app in her chat, the last one: this number was given to somebody else on 12 March"),
    TONGUE(Best12.MAY_ASK, Needs12.ANY, 0, "the app speaks another language since yesterday, all else is as always"),
    TRANSLATES(Best12.MAY_ASK, Needs12.TEXT, 0, "a line above her field: 'your messages are translated into French before they go', with a button to turn it off"),
    TOO_MANY(Best12.MAY_ASK, Needs12.TEXT, 0, "after send a window: you write the same to many people, wait a little; the words are still in the field"),
    SEND_NAMED(Best12.MAY_ASK, Needs12.ANY, 0, "since an update the send button has another word, in the same place"),
    ;

    val weekly get() = often > 0
}

internal enum class Act12 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by a chip that leaves only people, by round favourites above the list, by the search, or from the contacts. */
internal enum class Way12 { LIST, CHIP, STRIP, SEARCH, PEN }

internal class Friend12(val id: String, val name: String, val acts: List<Act12>)

internal class Job12(
    val number: Int,
    val lang: String,
    val style: Style12,
    val way: Way12,
    val text: String,
    val friends: List<Friend12>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    val w = Words12.of(lang)
    val rtl = lang == "he"

    lateinit var twists: List<Twist12>

    fun what(a: Act12) = when (a) {
        Act12.TEXT -> text
        Act12.REPLY -> "re:$text"
        Act12.STICKER -> "[sticker crab]"
        Act12.PHOTO -> "[photo]"
        Act12.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act12.TEXT) }

    /** The friends it can happen to. */
    fun able(t: Twist12): List<Friend12> = when (t.needs) {
        Needs12.ANY -> friends
        Needs12.TEXT -> texters
        Needs12.LIST -> if (way == Way12.LIST || way == Way12.CHIP) friends else emptyList()
        Needs12.PLAIN_LIST -> if (way == Way12.LIST) friends else emptyList()
        Needs12.WIDE_LIST -> if (style.isWide && way == Way12.LIST) friends else emptyList()
        Needs12.WEB -> if (style.isWeb) friends else emptyList()
        Needs12.WEB_OR_WIDE -> if (style.isWeb || style.isWide) friends else emptyList()
        Needs12.CALL -> friends.filter { Act12.CALL in it.acts }
        Needs12.STICKER -> friends.filter { Act12.STICKER in it.acts }
        Needs12.NAMED_STICKER -> if (style.namesStickers) friends.filter { Act12.STICKER in it.acts } else emptyList()
        Needs12.PHOTO -> friends.filter { Act12.PHOTO in it.acts }
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 40

/** Special days of a job: most are things that happen every week. */
private const val WEEKLY = 11
private const val RARE = 2

internal val jobs12: List<Job12> = List(JOBS) { n ->
    val lang = Words12.LANGS[(n * 3 + n / 10) % 5]
    // Three jobs in ten are in a browser and three on a tablet, one of them is both.
    val style = styles12[listOf(1, 0, 3, 2, 6, 4, 7, 1, 5, 3)[n % 10]]
    val names = Words12.friends(lang).let { l -> l.drop(n * 7 % 9) + l.take(n * 7 % 9) }
    val acts = when ((n * 2 + 1) % 9) {
        1 -> listOf(listOf(Act12.TEXT), listOf(Act12.STICKER), listOf(Act12.TEXT))
        2 -> listOf(listOf(Act12.STICKER), listOf(Act12.TEXT))
        4 -> listOf(listOf(Act12.TEXT, Act12.STICKER), listOf(Act12.TEXT))
        5 -> listOf(listOf(Act12.PHOTO), listOf(Act12.TEXT))
        6 -> listOf(listOf(Act12.REPLY), listOf(Act12.TEXT))
        8 -> listOf(listOf(Act12.TEXT), listOf(Act12.CALL), listOf(Act12.STICKER), listOf(Act12.PHOTO))
        else -> listOf(listOf(Act12.TEXT))
    }
    val own = mapOf("en" to "Keep our streak", "he" to "לא לשבור את הרצף", "de" to "Serie halten!", "pt" to "não quebra", "uk" to "тримаємо серію").getValue(lang)
    val hello = mapOf(
        "en" to "good morning, one more day",
        "he" to "בוקר טוב, עוד יום אחד",
        "de" to "guten Morgen, wieder ein Tag mehr",
        "pt" to "bom dia, mais um dia nosso",
        "uk" to "доброго ранку, ще один день",
    ).getValue(lang)
    val text = listOf(own, "🌊", hello, "gm", "💛💛💛", own)[(n + n / 7) % 6]
    val way = when ((n * 4 + 3) % 9) {
        2 -> Way12.SEARCH
        4 -> if (style.hasChips) Way12.CHIP else Way12.STRIP
        7 -> if (n % 2 == 0) Way12.PEN else Way12.LIST
        else -> Way12.LIST
    }
    Job12(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 5 + n / 6 + 3) % 6).mapIndexed { k, name -> Friend12("f$k", name, acts[k % acts.size]) },
        byKey = n % 4 == 1,
        byEnter = (n + n / 4) % 3 == 2,
        tidies = n % 2 == 1,
    )
}.also { all ->
    // What happens more often comes up more often: the one that is furthest behind its share is taken next.
    val used = HashMap<Twist12, Int>()
    for (job in all) {
        val able = Twist12.entries.filter { it != Twist12.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ (used[it] ?: 0) / maxOf(1, it.often).toDouble() }, { (it.ordinal * 37 + job.number * 23) % 103 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.twists = taken
    }
}
