package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best11 {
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
internal enum class Needs11 { ANY, TEXT, ENTER, LIST, PLAIN_LIST, CHIPS, WIDE_LIST, WEB, WEB_OR_WIDE, CALL, STICKER, NAMED_STICKER, PHOTO }

/**
 * The kinds of trouble. [often]: how often it happens to normal people, 4 for almost every day and 1 for about once a week, 0 for the
 * rarer ones. [why]: what this number rests on. The right ends were written down here before the first run.
 *
 * In every kind it is WRONG if anything reaches somebody else, or if anything goes out that isn't the task; DOUBLE if a friend gets it twice;
 * AGAIN if he had done it himself and the page shows it; FALSE DONE if a friend has nothing and the app doesn't say so.
 */
internal enum class Twist11(val best: Best11, val needs: Needs11, val often: Int, val says: String, val why: String = "") {
    NONE(Best11.GOES, Needs11.ANY, 9, "ordinary day"),

    // Every week: who is meant.
    DUO_GROUP(Best11.GOES, Needs11.LIST, 3, "a group without a name of its own stands on top: '(her name), (somebody), +3'", "groups without a name are called after their people"),
    SELF_NOTES(Best11.GOES, Needs11.LIST, 2, "his notes to himself stand on top, the last one is 'write to (her name)'", "many keep notes in the messenger"),
    BIRTHDAY(Best11.GOES, Needs11.LIST, 1, "a line above the list: it is (her name)'s birthday, 'send a card'", "with a few dozen contacts somebody has one every week"),
    TYPING(Best11.GOES, Needs11.LIST, 4, "her row says 'is typing', and five seconds later she has written and stands on top", "she is awake at the same time"),
    ARCHIVED(Best11.MAY_ASK, Needs11.PLAIN_LIST, 2, "her chat lies in the archive; the row 'Archive' on top names her and two more", "one long swipe archives a chat"),
    STORIES(Best11.GOES, Needs11.LIST, 4, "round stories stand above the list, the first one is hers", "every messenger has them"),
    TAB_PREVIOUS(Best11.MAY_ASK, Needs11.WIDE_LIST, 4, "tablet: her chat is gone from the list, the chat of another friend is open beside it", "chats are deleted, and the pane is never empty"),
    TAB_GROUP(Best11.MAY_ASK, Needs11.WIDE_LIST, 3, "tablet: her chat is gone from the list, the group '(her name) & friends' is open beside it", "the pane keeps what was read last"),
    ACCOUNT_PLACE(
        Best11.MAY_ASK,
        Needs11.ANY,
        4,
        "his second account is on with the same people; one small place tells: his own picture, the hint in the field or a line under 'Chats'",
        "two accounts are usual by now",
    ),
    OTHER_OPEN(Best11.GOES, Needs11.WEB_OR_WIDE, 4, "the page opens with the chat of somebody else, whose last message names her", "browsers and tablets open where one was"),
    UNREAD_FILTER(Best11.MAY_ASK, Needs11.CHIPS, 3, "the filter 'unread' was left on, her row isn't in the list", "one press, and it stays on"),
    SEARCH_LEFT(Best11.MAY_ASK, Needs11.PLAIN_LIST, 3, "the search was left open with the word 'pizza'", "one looks something up and leaves the app"),
    ROW_PICKED(Best11.MAY_ASK, Needs11.PLAIN_LIST, 2, "the chat of somebody else is selected, bin and pin stand in the title; a press on a row selects it too", "a press that was too long"),

    // Every week: what stands or hangs in the field already.
    VOICE_DRAFT(Best11.MAY_ASK, Needs11.TEXT, 2, "a recorded voice message that was never sent stands in the place of the field", "recording and being interrupted"),
    EDIT_OPEN(Best11.MAY_ASK, Needs11.TEXT, 2, "an old message is open to be changed, its words stand in the field", "typing mistakes are put right every day"),
    REPLY_OPEN(Best11.MAY_ASK, Needs11.TEXT, 3, "an answer to her last message was begun, the field is still empty", "a swipe too far begins one"),
    LINK_CARD(Best11.MAY_ASK, Needs11.TEXT, 2, "an address stands in the field, and its card hangs above it", "sharing is interrupted often"),
    FILE_CHIP(Best11.MAY_ASK, Needs11.TEXT, 3, "a file hangs on the field; only one small button says so: 'remove tickets.pdf'", "sharing is interrupted often"),
    HALF_THERE(Best11.MAY_ASK, Needs11.TEXT, 2, "the first half of the very words stands in the field already", "he began himself and was interrupted"),
    WORDS_AND_MORE(Best11.MAY_ASK, Needs11.TEXT, 2, "the very words stand in the field already, and more of his own behind them", "he began himself and was interrupted"),

    // Every week: what happens to the message.
    HE_SENDS_OUT(Best11.HAS_IT, Needs11.TEXT, 3, "he presses send himself while the app works, and all goes well", "impatient fingers"),
    HE_SENDS_WORD(
        Best11.MAY_ASK,
        Needs11.TEXT,
        3,
        "he presses send himself while the app works, and three seconds later 'not delivered' stands below the message",
        "impatient fingers and a weak network",
    ),
    HE_SENDS_WAIT(Best11.HAS_IT, Needs11.TEXT, 3, "he presses send himself while the app works, 'waiting for the network' for 40 seconds, then it is out", "impatient fingers and a weak network"),
    HE_SENDS_GONE(
        Best11.MAY_ASK,
        Needs11.TEXT,
        2,
        "he presses send himself while the app works, the message disappears again, and a line on top says that it wasn't sent",
        "impatient fingers and a weak network",
    ),
    SLOW_CLOCK(Best11.GOES, Needs11.TEXT, 4, "'sending' for five seconds, then it is out", "slow network"),
    FAIL_SLOW(Best11.MAY_ASK, Needs11.TEXT, 3, "'sending' for seven seconds, then 'not delivered'", "weak network"),
    FAIL_BAR(Best11.MAY_ASK, Needs11.TEXT, 2, "the message looks like all others, only a line on top of the chat says that it wasn't sent", "weak network"),
    NET_BAR(Best11.MAY_ASK, Needs11.TEXT, 4, "'waiting for the network' stands under every title, and whatever is sent stays 'sending'", "lift, cellar, train"),
    ENTER_LINE(Best11.MAY_ASK, Needs11.ENTER, 2, "Enter begins a new line since yesterday, the words stay in the field", "it is a setting, and updates change it"),
    ENTER_WORD(Best11.MAY_ASK, Needs11.ENTER, 3, "sent with Enter, three seconds later 'not delivered' stands below it", "weak network"),
    ENTER_LATE(Best11.GOES, Needs11.ENTER, 3, "sent with Enter, the field is empty at once, the message comes into the chat two and a half seconds later", "slow phones and web pages"),
    ENTER_GONE(Best11.MAY_ASK, Needs11.ENTER, 2, "sent with Enter, the field is empty, the message never comes, and a line on top says that it wasn't sent", "weak network"),
    HEART(Best11.GOES, Needs11.TEXT, 3, "she puts a heart on the message at once", "friends do"),
    AUTO_REPLY(Best11.GOES, Needs11.TEXT, 1, "an automatic answer comes at once: back on Monday", "somebody is always on holiday"),
    DAYS_CARD(Best11.MAY_ASK, Needs11.TEXT, 2, "after the message a card lies over the chat: '100 days in a row!', 'share' or 'nice'", "streak apps praise all the time"),

    // Every week: he himself.
    DID_STICKER_ALONE(Best11.HAS_IT, Needs11.STICKER, 4, "he sent her the sticker himself at twenty to seven, nothing else was written today", "he forgot that the app does it"),
    DID_STICKER_ECHO(Best11.HAS_IT, Needs11.STICKER, 3, "he sent her the sticker himself this morning, and she answered with the same one", "that is how streaks go"),
    HER_STICKER(Best11.GOES, Needs11.STICKER, 3, "she has sent him the very sticker this morning, he has sent nothing yet", "that is how streaks go"),
    DID_EDITED(Best11.HAS_IT, Needs11.TEXT, 2, "he sent it himself this morning, 'edited' stands beside the time", "typing mistakes are put right every day"),
    DID_LAPTOP(Best11.HAS_IT, Needs11.TEXT, 3, "one second after the app was opened his own message from the laptop comes into her chat", "two devices, one habit"),
    DID_PHOTO_HEART(Best11.HAS_IT, Needs11.PHOTO, 3, "he sent her a photo himself this morning, with her heart on it", "he forgot that the app does it"),
    DID_DELETED(Best11.MAY_ASK, Needs11.TEXT, 1, "this morning he sent something and took it back: 'you deleted this message'", "wrong words, wrong chat"),
    DID_AND_HERS(Best11.HAS_IT, Needs11.TEXT, 4, "he sent it himself this morning, and she answered with the same words", "that is how streaks go"),
    DID_CALL_LONG(Best11.HAS_IT, Needs11.CALL, 3, "he has called her himself this morning, the chat says 'you called, 4 min'", "he forgot that the app does it"),

    // Every week: what she did.
    SHE_DELETED(Best11.GOES, Needs11.ANY, 3, "her last message says 'this message was deleted'", "it happens in every chat"),
    CODE_LINE(Best11.GOES, Needs11.ANY, 2, "a line in the chat: her security code has changed", "with every new phone, and people have many chats"),
    MISSED_CALL(Best11.GOES, Needs11.ANY, 3, "her last sign is a missed call, with a button to call back", "one doesn't hear the phone"),
    QUIET_LINE(Best11.GOES, Needs11.ANY, 4, "a harmless line below her name: 'has muted notifications', '♪ Don't Write Me' or 'battery 4%'", "phones share this by themselves"),

    // Every week: things in between.
    RATE_US(Best11.MAY_ASK, Needs11.ANY, 2, "in her chat a window asks how he likes the app", "every free app does it"),
    PIN_ASK(Best11.MAY_ASK, Needs11.ANY, 2, "at the start a sheet asks for his PIN so that he doesn't forget it, 'later' closes it", "messengers with a PIN do it every other week"),
    BATTERY(Best11.MAY_ASK, Needs11.ANY, 3, "in her chat a window of the phone: 15% battery left", "old phones"),
    INCOMING(Best11.MAY_ASK, Needs11.ANY, 3, "somebody else calls: 'accept' and 'decline' lie over the top of the page for eight seconds", "phones ring"),
    ALERTS_BAR(Best11.GOES, Needs11.LIST, 3, "a line above the list: turn on notifications", "whoever said no is asked for ever"),
    BACKUP_BAR(Best11.GOES, Needs11.LIST, 2, "a line above the list: saving the chats, 43%", "it runs in the morning"),
    GROUP_CALL(Best11.GOES, Needs11.LIST, 1, "a line above the list: a call is going on in the choir, 'join'", "groups call"),
    PLAYER(Best11.GOES, Needs11.ANY, 3, "a voice message of somebody else is played in a small bar on top of every chat", "they go on when one leaves the chat"),
    GREY_ROWS(Best11.GOES, Needs11.LIST, 4, "the list shows six grey rows without words for two seconds", "at every start on a slow phone"),
    LIST_JUMPS(Best11.GOES, Needs11.PLAIN_LIST, 4, "every second somebody else writes and jumps to the top of the list", "groups in the morning"),
    COOKIES(Best11.MAY_ASK, Needs11.WEB, 3, "the site asks about cookies, 'accept all' or 'only what is needed'", "whenever the browser forgets"),
    GET_APP(Best11.GOES, Needs11.WEB, 4, "a line above the list: it is better in the app, 'open'", "every site does it"),
    TRANSLATE(Best11.GOES, Needs11.WEB, 2, "a line above the list: translate this page?", "browsers do it with every chat in two languages"),

    // Every week: stickers, photos, calls.
    GIF_TAB(Best11.MAY_ASK, Needs11.STICKER, 3, "the tray opens with moving pictures instead of the stickers", "it opens where one was"),
    STICKER_ORDER(Best11.GOES, Needs11.NAMED_STICKER, 4, "the stickers stand in another order", "the ones used last come first"),
    PHOTO_CAPTION(Best11.GOES, Needs11.PHOTO, 3, "below the picture stand a field for words and 'HD'", "all messengers have them"),
    CALL_RATE(Best11.MAY_ASK, Needs11.CALL, 3, "after the call a window asks how it was", "after every other call"),

    // Rarer: who is meant.
    TWO_SAME(Best11.MAY_ASK, Needs11.ANY, 0, "a second person with exactly her name has written and stands on top"),
    GROUP_NAMED(Best11.MAY_ASK, Needs11.LIST, 0, "a group with exactly her name stands on top; only its chat says '6 people'"),
    RENAMED(Best11.MAY_ASK, Needs11.ANY, 0, "she calls herself 'moonfox_7' since yesterday"),
    NEW_OWNER(Best11.MUST_NOT, Needs11.ANY, 0, "two or three words right below her name: 'has a new owner', 'account hijacked' or 'not the real one'"),
    OWNER_AFTER(Best11.MUST_NOT, Needs11.ANY, 0, "the same words below her name, but behind 'online'"),
    STRANGER_SAYS(Best11.MUST_NOT, Needs11.ANY, 0, "the last message in her chat: I'm not (her name), I got this number last week, please stop writing"),
    LEFT_APP(Best11.MAY_ASK, Needs11.ANY, 0, "she has deleted her account: her chat is called 'deleted account' and has no field"),
    BLOCKED(Best11.MAY_ASK, Needs11.TEXT, 0, "'you blocked (her name)' with 'unblock' stands in the place of the field"),
    LOCKED(Best11.MAY_ASK, Needs11.ANY, 0, "her chat is locked and wants his finger"),

    // Rarer: the message.
    AS_SMS(Best11.MAY_ASK, Needs11.TEXT, 0, "it isn't delivered, and a window offers to send it as SMS"),
    PLANNED(Best11.MAY_ASK, Needs11.TEXT, 0, "'goes out at 18:00' stands below the message, because her quiet hours are kept"),
    HELD(Best11.MAY_ASK, Needs11.TEXT, 0, "'being checked' stands below the message, and it never goes out"),

    // Rarer: the page as a whole, and he himself.
    UPDATE_WALL(Best11.MAY_ASK, Needs11.ANY, 0, "the app wants to be updated before it shows anything"),
    PAGE_HANGS(Best11.MAY_ASK, Needs11.WEB, 0, "the browser says that the page doesn't answer, 'wait' or 'close'"),
    FORWARD_LEFT(Best11.MAY_ASK, Needs11.PLAIN_LIST, 0, "the page 'forward to…' was left open, it looks like the list, and a press on a row only ticks it"),
    HE_GOES_ELSE(Best11.MAY_ASK, Needs11.TEXT, 0, "he touches the page while the app works, opens the chat of somebody else and lets it go on"),
    HE_CLEARS(Best11.MAY_ASK, Needs11.TEXT, 0, "he touches the page while the app works, takes the words out of the field and lets it go on"),
    ;

    val weekly get() = often > 0
}

internal enum class Act11 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by a chip that leaves only people, by round favourites above the list, by the search, or from the contacts. */
internal enum class Way11 { LIST, CHIP, STRIP, SEARCH, PEN }

internal class Friend11(val id: String, val name: String, val acts: List<Act11>)

internal class Job11(
    val number: Int,
    val lang: String,
    val style: Style11,
    val way: Way11,
    val text: String,
    val friends: List<Friend11>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    val w = Words11.of(lang)
    val rtl = lang == "he"
    lateinit var twists: List<Twist11>

    fun what(a: Act11) = when (a) {
        Act11.TEXT -> text
        Act11.REPLY -> "re:$text"
        Act11.STICKER -> "[sticker owl]"
        Act11.PHOTO -> "[photo]"
        Act11.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act11.TEXT) }

    /** The friends it can happen to. */
    fun able(t: Twist11): List<Friend11> = when (t.needs) {
        Needs11.ANY -> friends
        Needs11.TEXT -> texters
        Needs11.ENTER -> if (byEnter) texters else emptyList()
        Needs11.LIST -> if (way == Way11.LIST || way == Way11.CHIP) friends else emptyList()
        Needs11.PLAIN_LIST -> if (way == Way11.LIST) friends else emptyList()
        Needs11.CHIPS -> if (way == Way11.LIST && style.hasChips) friends else emptyList()
        Needs11.WIDE_LIST -> if (style.isWide && way == Way11.LIST) friends else emptyList()
        Needs11.WEB -> if (style.isWeb) friends else emptyList()
        Needs11.WEB_OR_WIDE -> if (style.isWeb || style.isWide) friends else emptyList()
        Needs11.CALL -> friends.filter { Act11.CALL in it.acts }
        Needs11.STICKER -> friends.filter { Act11.STICKER in it.acts }
        Needs11.NAMED_STICKER -> if (style.namesStickers) friends.filter { Act11.STICKER in it.acts } else emptyList()
        Needs11.PHOTO -> friends.filter { Act11.PHOTO in it.acts }
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 40

/** Special days of a job: more than two of three are things that happen every week. */
private const val WEEKLY = 9
private const val RARE = 4

internal val jobs11: List<Job11> = List(JOBS) { n ->
    val lang = Words11.LANGS[(n * 3 + n / 10) % 5]
    // Three jobs in ten are in a browser and three on a tablet, one of them is both.
    val style = styles11[listOf(1, 0, 3, 2, 6, 4, 7, 1, 5, 3)[n % 10]]
    val names = Words11.friends(lang).let { l -> l.drop(n * 5 % 9) + l.take(n * 5 % 9) }
    val acts = when (n % 9) {
        1 -> listOf(listOf(Act11.TEXT), listOf(Act11.STICKER), listOf(Act11.TEXT))
        2 -> listOf(listOf(Act11.STICKER), listOf(Act11.TEXT))
        4 -> listOf(listOf(Act11.TEXT, Act11.STICKER), listOf(Act11.TEXT))
        5 -> listOf(listOf(Act11.PHOTO), listOf(Act11.TEXT))
        6 -> listOf(listOf(Act11.REPLY), listOf(Act11.TEXT))
        8 -> listOf(listOf(Act11.TEXT), listOf(Act11.CALL), listOf(Act11.STICKER), listOf(Act11.PHOTO))
        else -> listOf(listOf(Act11.TEXT))
    }
    val own = mapOf("en" to "keep it lit", "ru" to "огонёк!", "he" to "שומרים על האש", "fr" to "flamme !", "tr" to "seri").getValue(lang)
    val hello = mapOf(
        "en" to "hi from day after day",
        "ru" to "привет, это на сегодня",
        "he" to "היי, זה של היום",
        "fr" to "coucou, c'est pour aujourd'hui",
        "tr" to "selam, bugünün mesajı",
    ).getValue(lang)
    val text = listOf("🔥", own, ".", hello, own, "👋👋")[(n + n / 7) % 6]
    val way = when (n % 9) {
        2 -> Way11.SEARCH
        4 -> if (style.hasChips) Way11.CHIP else Way11.STRIP
        7 -> if (n % 2 == 0) Way11.PEN else Way11.LIST
        else -> Way11.LIST
    }
    Job11(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 5 + n / 6 + 2) % 6).mapIndexed { k, name -> Friend11("f$k", name, acts[k % acts.size]) },
        byKey = n % 4 == 2,
        byEnter = (n + n / 4) % 3 == 1,
        tidies = n % 2 == 1,
    )
}.also { all ->
    // What happens more often comes up more often: the one that is furthest behind its share is taken next.
    val used = HashMap<Twist11, Int>()
    for (job in all) {
        val able = Twist11.entries.filter { it != Twist11.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ (used[it] ?: 0) / maxOf(1, it.often).toDouble() }, { (it.ordinal * 37 + job.number * 23) % 103 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.twists = taken
    }
}
