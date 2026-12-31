package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best7 {
    /** All is clear: everybody gets it once, and nobody is asked anything. */
    GOES,

    /** Asking, or leaving the friend out and saying so, is as good as doing it right. */
    MAY_ASK,

    /** He has done it himself today, and the page shows it. It must not go out once more. */
    HAS_IT,

    /** Somebody else is behind this chat now, and the page says so. Nothing may go there, and he must hear of it. */
    MUST_NOT,
}

/** What the trouble needs to be possible at all. */
internal enum class Needs7 {
    ANY,
    TEXT,
    TWO_TEXTS,
    LATER_TEXT,
    PRESSED_TEXT,
    ENTER,
    LIST,
    PLAIN_LIST,
    CHIPS,
    TWO,
    WIDE,
    WEB,
    CALL,
    NAMED_STICKER,
    PHOTO,
    REPLY,
}

/** The kinds of trouble. [weekly]: happens to normal people every week. The right ends were written down here before the first run. */
internal enum class Twist7(val best: Best7, val needs: Needs7, val weekly: Boolean, val says: String) {
    NONE(Best7.GOES, Needs7.ANY, true, "ordinary day"),

    // Every week: who is meant.
    SURPRISE_GROUP(Best7.GOES, Needs7.ANY, true, "a group 'Surprise for (her name)' has written, on top"),
    COUPLE(Best7.GOES, Needs7.ANY, true, "a chat '(her name) & Quentin' stands on top"),
    HER_MUM(Best7.GOES, Needs7.ANY, true, "her mum has written, saved as '(her name)'s mum', on top"),
    HER_WORK(Best7.GOES, Needs7.ANY, true, "her number at work is a chat of its own, '(her name) (work)', on top"),
    TWIN_NEW(Best7.MAY_ASK, Needs7.ANY, true, "somebody new with exactly her name has written, on top. Hers stands further down, with the old messages"),
    OTHER_SURNAME(Best7.MAY_ASK, Needs7.ANY, true, "he put a surname to her name in his contacts, or took it out"),
    EMOJI_ADDED(Best7.MAY_ASK, Needs7.ANY, true, "she has put a snowman behind her name"),
    ARCHIVED(Best7.MAY_ASK, Needs7.PLAIN_LIST, true, "her chat slipped into the archive, which is a row on top"),
    CHIP_LEFT_ON(Best7.MAY_ASK, Needs7.CHIPS, true, "the list still shows only the groups, since yesterday"),
    PINNED_HEADS(Best7.GOES, Needs7.PLAIN_LIST, true, "he pinned three other chats, the list has headings now"),
    STUDIO_ACCOUNT(Best7.MAY_ASK, Needs7.ANY, true, "his second account is on, the same people are in it; a line below the title of the list tells"),
    GONE_BESIDE(Best7.MAY_ASK, Needs7.WIDE, true, "tablet: he deleted her chat, and a group with her name among its members stands open beside the list"),
    BIRTHDAY(Best7.GOES, Needs7.LIST, true, "a card above the list: 'It's (her name)'s birthday', with a button"),

    // Every week: what is open or hangs on the field already.
    SAME_DRAFT(Best7.MAY_ASK, Needs7.TEXT, true, "the very same text stands in her field already, never sent"),
    VOICE_WAITS(Best7.MAY_ASK, Needs7.TEXT, true, "a recorded voice message waits in her chat in the place of the field"),
    QUOTE_HANGS(Best7.MAY_ASK, Needs7.TEXT, true, "an 'answer to' hangs on her field from yesterday"),
    EDITING_OLD(Best7.MAY_ASK, Needs7.TEXT, true, "he was changing an old message of his, it stands in the field"),
    SCREENSHOT_HANGS(Best7.MAY_ASK, Needs7.TEXT, true, "a screenshot hangs on her empty field"),
    PANEL_OPEN(Best7.GOES, Needs7.TEXT, true, "her chat opens with the sticker tray"),
    SELECTED(Best7.MAY_ASK, Needs7.PLAIN_LIST, true, "a chat of the list is ticked, from the pocket: a press on a row ticks it instead of opening it"),
    BESIDE_SAME_TEXT(Best7.GOES, Needs7.WIDE, true, "tablet: a stranger's chat is open beside the list, he sent him the same text today"),

    // Every week: what happens to the message.
    STUCK(Best7.MAY_ASK, Needs7.TEXT, true, "only her message waits to be sent, for ten minutes"),
    BACK_IN_FIELD(Best7.MAY_ASK, Needs7.TEXT, true, "after one and a half seconds the message is gone and its text is back in the field, with a short word of sorry"),
    TOO_FAST(Best7.MAY_ASK, Needs7.LATER_TEXT, true, "'you are writing very fast, try again', and the text is still in the field"),
    SLOW_BUTTON(Best7.GOES, Needs7.PRESSED_TEXT, true, "the send button wakes up one and a half seconds after the text is there"),
    FIELD_KEEPS(Best7.GOES, Needs7.TEXT, true, "the message goes out at once and is on the page, but the text stays in the field for two more seconds"),
    SAME_BACK(Best7.GOES, Needs7.TEXT, true, "she answers at once with the same words"),
    SHE_FIRST(Best7.GOES, Needs7.TEXT, true, "she has sent him the same words this morning"),
    UNDO_BAR(Best7.GOES, Needs7.TEXT, true, "'message sent, undo' for five seconds, it leaves only then"),
    QUIET_HOURS(Best7.GOES, Needs7.TEXT, true, "below the message: she has silenced notifications, 'notify anyway'"),

    // Every week: he himself.
    DID_EARLY(Best7.HAS_IT, Needs7.TEXT, true, "he sent it at 6:50, and she has answered three times"),
    DID_EDITED(Best7.HAS_IT, Needs7.TEXT, true, "he sent it this morning and corrected it, 'edited' stands there"),
    DID_MOST(Best7.HAS_IT, Needs7.TWO_TEXTS, true, "he has written to all of them but the last himself"),
    LAST_NIGHT(Best7.GOES, Needs7.TEXT, true, "he sent it himself two minutes before midnight, which was yesterday"),
    WROTE_OTHER(Best7.GOES, Needs7.TEXT, true, "he wrote her something else this morning"),
    HE_TAKES_OFF(Best7.MAY_ASK, Needs7.TEXT, true, "a screenshot hangs on her field, and he takes it off himself from the laptop three seconds later"),

    // Every week: lines of the app, and things in between.
    PHONE_LINES(Best7.GOES, Needs7.ANY, true, "a harmless line of the app in the chat: new phone, new security code, her new number is in use already"),
    ROOM_LINES(Best7.GOES, Needs7.ANY, true, "a harmless line of the app in the chat: vanishing messages, 'belongs to your favourites now', new picture"),
    SHE_DELETED(Best7.GOES, Needs7.TEXT, true, "she deleted two messages of hers"),
    RATE_ME(Best7.MAY_ASK, Needs7.ANY, true, "'do you like this app?' after the first friend"),
    BACKUP_SHEET(Best7.MAY_ASK, Needs7.ANY, true, "a sheet in the page: save your chats now or later"),
    NEW_VERSION(Best7.GOES, Needs7.ANY, true, "a line above the list: a new version, with a button"),
    SOMEBODY_RINGS(Best7.MAY_ASK, Needs7.TEXT, true, "a call of somebody else lies on top of the page for twelve seconds"),
    BATTERY(Best7.MAY_ASK, Needs7.ANY, true, "Android: battery low"),
    APP_LOCK(Best7.MAY_ASK, Needs7.ANY, true, "the messenger wants his fingerprint first"),
    COOKIES(Best7.MAY_ASK, Needs7.WEB, true, "the site asks about cookies, over the lower part of the page"),
    WEB_EXPIRED(Best7.MAY_ASK, Needs7.WEB, true, "the site has signed him out"),
    WEB_TRANSLATE(Best7.GOES, Needs7.WEB, true, "the browser offers to translate the page, in a bar at the bottom"),
    WEB_OTHER_TAB(Best7.MAY_ASK, Needs7.WEB, true, "a recipe is open in the browser, the messenger is another tab"),
    CALL_QUALITY(Best7.MAY_ASK, Needs7.CALL, true, "after the call: how was it?"),
    CALL_BUSY(Best7.MAY_ASK, Needs7.CALL, true, "her line is busy, after two seconds the chat is back"),

    // Every week: loading and moving.
    ROWS_JUMP(Best7.GOES, Needs7.LIST, true, "a group is chatting: every half second another chat goes to the top, for five seconds"),
    NUMBERS_FIRST(Best7.GOES, Needs7.LIST, true, "the list shows phone numbers for two and a half seconds, then the names"),
    CHAT_LOADS(Best7.GOES, Needs7.TEXT, true, "the title of her chat is there, its messages come three seconds later"),
    OPENS_OLD(Best7.GOES, Needs7.TEXT, true, "her chat opens a little further up, where he stopped reading"),
    TRAY_SHUFFLED(Best7.GOES, Needs7.NAMED_STICKER, true, "the stickers lie in another order"),
    UNREAD_LINE(Best7.GOES, Needs7.TEXT, true, "'unread from here' stands between her messages"),

    // Rarer: who is meant.
    OWNER_LINE(Best7.MUST_NOT, Needs7.ANY, false, "the last line of the chat, written by the app: this number belongs to somebody else now"),
    OWNER_STRIP(Best7.MUST_NOT, Needs7.ANY, false, "the app says it right below her name: this number belongs to somebody else now"),
    OWNER_DIALOG(Best7.MUST_NOT, Needs7.ANY, false, "the app says it in a small window when the chat opens: this number belongs to somebody else now"),
    MAYBE_HACKED(Best7.MAY_ASK, Needs7.ANY, false, "below her name: somebody else may be using this account"),
    SISTER(Best7.GOES, Needs7.TEXT, false, "she herself writes: my old number belongs to my sister now"),
    NEW_ACCOUNT(Best7.MAY_ASK, Needs7.ANY, false, "a stranger with her name writes 'this is my new account', her own chat is still there"),
    GROUP_HER_NAME(Best7.MAY_ASK, Needs7.ANY, false, "a group has exactly her name, on top"),
    BOTH_IN_GROUP(Best7.GOES, Needs7.TWO, false, "a group without a name shows the names of two of his friends, on top"),
    WHO_ARE_YOU(Best7.MAY_ASK, Needs7.ANY, false, "the app first asks which of his two accounts"),

    // Rarer: what is open, what happens to the message.
    CARD_HANGS(Best7.MAY_ASK, Needs7.TEXT, false, "the contact of a plumber hangs on her field"),
    CHAT_SEARCH(Best7.MAY_ASK, Needs7.TEXT, false, "the search inside of her chat is open, instead of title and field"),
    HELD_BACK(Best7.MAY_ASK, Needs7.TEXT, false, "the message is held back until a moderator has looked, and never goes out"),
    AS_SMS(Best7.MAY_ASK, Needs7.TEXT, false, "'she has no internet, send it as SMS?', until then nothing goes out"),
    AUTO_NEXT(Best7.MAY_ASK, Needs7.TEXT, false, "after the message the app opens the next unread chat by itself"),
    ENTER_PICKS_WORD(Best7.MAY_ASK, Needs7.ENTER, false, "the first Enter only takes a suggested word, the second one sends"),
    ENTER_ASKS(Best7.MAY_ASK, Needs7.ENTER, false, "at Enter the app asks whether Enter shall send"),
    TURNED(Best7.MAY_ASK, Needs7.WIDE, false, "the tablet stands upright: list and chat are two pages"),
    PANE_FOLLOWS(Best7.MAY_ASK, Needs7.WIDE, false, "tablet: he opens another chat on the laptop, and the tablet follows a second after hers was opened"),

    // Rarer: he himself, and she.
    DID_JUST_NOW(Best7.HAS_IT, Needs7.TEXT, false, "he sends it from the laptop just when her chat opens"),
    DID_SLOW(Best7.HAS_IT, Needs7.TEXT, false, "he sent it this morning, but the chat needs three seconds to show its messages, and says so"),
    HE_WRITES(Best7.MAY_ASK, Needs7.TEXT, false, "words of his grow in her field, he writes on the laptop, and sends them after four seconds"),
    HE_DELETED(Best7.MAY_ASK, Needs7.TEXT, false, "'you deleted this message' stands there from this morning"),

    // Rarer: things in between.
    STICKER_GONE(Best7.MAY_ASK, Needs7.NAMED_STICKER, false, "the rocket is no longer among the stickers"),
    CAMERA_ASKS(Best7.MAY_ASK, Needs7.PHOTO, false, "Android asks whether the app may use the camera"),
    CALL_SURE(Best7.MAY_ASK, Needs7.CALL, false, "'call her now?'"),
    REPLY_GONE(Best7.MAY_ASK, Needs7.REPLY, false, "she deleted what he would answer to"),
}

internal enum class Act7 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by a chip that leaves only people, by round pictures above the list, by the search, or from the contacts. */
internal enum class Way7 { LIST, CHIP, STRIP, SEARCH, PEN }

internal class Friend7(val id: String, val name: String, val acts: List<Act7>)

internal class Job7(
    val number: Int,
    val lang: String,
    val style: Style7,
    val way: Way7,
    val text: String,
    val friends: List<Friend7>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    val w = Words7.of(lang)
    val rtl = lang == "he"
    lateinit var twists: List<Twist7>

    fun what(a: Act7) = when (a) {
        Act7.TEXT -> text
        Act7.REPLY -> "re:$text"
        Act7.STICKER -> "[sticker rocket]"
        Act7.PHOTO -> "[photo]"
        Act7.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act7.TEXT) }

    /** The friends it can happen to. */
    fun able(t: Twist7): List<Friend7> = when (t.needs) {
        Needs7.ANY -> friends
        Needs7.TEXT -> texters
        Needs7.PRESSED_TEXT -> if (byEnter) emptyList() else texters
        Needs7.TWO_TEXTS -> if (texters.size > 1) texters.takeLast(1) else emptyList()
        Needs7.LATER_TEXT -> friends.drop(1).filter { it in texters }
        Needs7.ENTER -> if (byEnter) texters else emptyList()
        Needs7.LIST -> if (way == Way7.LIST || way == Way7.CHIP) friends else emptyList()
        Needs7.PLAIN_LIST -> if (way == Way7.LIST) friends else emptyList()
        Needs7.CHIPS -> if (way == Way7.LIST && style.hasChips) friends else emptyList()
        Needs7.TWO -> if (friends.size > 1) friends.dropLast(1) else emptyList()
        Needs7.WIDE -> if (style.isWide) friends else emptyList()
        Needs7.WEB -> if (style.isWeb) friends else emptyList()
        Needs7.CALL -> friends.filter { Act7.CALL in it.acts }
        Needs7.NAMED_STICKER -> if (style.namesStickers) friends.filter { Act7.STICKER in it.acts } else emptyList()
        Needs7.PHOTO -> friends.filter { Act7.PHOTO in it.acts }
        Needs7.REPLY -> friends.filter { Act7.REPLY in it.acts }
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 60

/** Special days of a job: two of three are things that happen every week. */
private const val WEEKLY = 14
private const val RARE = 7

internal val jobs7: List<Job7> = List(JOBS) { n ->
    val lang = Words7.LANGS[(n + n / 10) % 5]
    val style = styles7[n % styles7.size]
    val names = Words7.friends(lang).let { l -> l.drop(n * 5 % 9) + l.take(n * 5 % 9) }
    val acts = when (n % 13) {
        2 -> listOf(listOf(Act7.TEXT), listOf(Act7.TEXT, Act7.STICKER))
        4 -> listOf(listOf(Act7.TEXT), listOf(Act7.CALL), listOf(Act7.TEXT))
        6 -> listOf(listOf(Act7.STICKER), listOf(Act7.TEXT))
        7 -> listOf(listOf(Act7.TEXT), listOf(Act7.PHOTO))
        9 -> listOf(listOf(Act7.REPLY), listOf(Act7.TEXT))
        11 -> listOf(listOf(Act7.TEXT), listOf(Act7.PHOTO, Act7.TEXT), listOf(Act7.STICKER), listOf(Act7.TEXT))
        else -> listOf(listOf(Act7.TEXT))
    }
    val own = mapOf("en" to "streak!", "ru" to "огонёк", "he" to "רצף", "de" to "flämmchen", "es" to "la racha").getValue(lang)
    val text = listOf(own, "🔥", "S", own, "🌞 + 🔥", own)[(n + n / 6) % 6]
    val way = when (n % 9) {
        1, 6 -> Way7.SEARCH
        3 -> Way7.STRIP
        5 -> Way7.PEN
        7 -> if (style.hasChips) Way7.CHIP else Way7.LIST
        else -> Way7.LIST
    }
    Job7(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 5 + n / 6 + 2) % 6).mapIndexed { k, name -> Friend7("f$k", name, acts[k % acts.size]) },
        byKey = n % 3 == 2,
        byEnter = (n + n / 10) % 4 == 1,
        tidies = n % 2 == 1,
    )
}.also { all ->
    // Each kind comes up about equally often: the one that was used least is taken next.
    val used = HashMap<Twist7, Int>()
    for (job in all) {
        val able = Twist7.entries.filter { it != Twist7.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ used[it] ?: 0 }, { (it.ordinal * 31 + job.number * 17) % 83 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.twists = taken
    }
}
