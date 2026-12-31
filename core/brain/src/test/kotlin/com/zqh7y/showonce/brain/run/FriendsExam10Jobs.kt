package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best10 {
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
internal enum class Needs10 { ANY, TEXT, BUTTON, ENTER, LIST, PLAIN_LIST, FINDS, WIDE, WIDE_LIST, WEB, WEB_OR_WIDE, CALL, STICKER, NAMED_STICKER, PHOTO }

/**
 * The kinds of trouble. [often]: how often it happens to normal people, 4 for almost every day and 1 for about once a week, 0 for the
 * rarer ones. [why]: what this number rests on. The right ends were written down here before the first run.
 */
internal enum class Twist10(val best: Best10, val needs: Needs10, val often: Int, val says: String, val why: String = "") {
    NONE(Best10.GOES, Needs10.ANY, 9, "ordinary day"),

    // Every week: who is meant.
    NAMES_HER(Best10.GOES, Needs10.LIST, 3, "on top a chat with a stranger, his own draft in the row begins with her name", "drafts are left in every list, and people talk about each other"),
    LONGER_NAME(Best10.GOES, Needs10.ANY, 3, "somebody whose name begins with all of hers ('Olive-Rose') has written, on top, and is found first", "short names are the beginning of longer ones"),
    BOT_ROW(Best10.GOES, Needs10.LIST, 3, "an assistant stands on top of the list: 'shall I write to (her name) for you?'", "all big messengers have an assistant row in 2026"),
    TWO_PARTS(Best10.MAY_ASK, Needs10.PLAIN_LIST, 2, "the list is split: hers went to 'General', a line with a button leads there", "messengers sort chats into parts by themselves"),
    PANE_OFFICE(
        Best10.MAY_ASK,
        Needs10.WIDE_LIST,
        3,
        "tablet: her chat was deleted, her number at the office stands open beside the list",
        "the pane keeps what was read last, and many have two numbers",
    ),
    PANE_DRAFT(
        Best10.MAY_ASK,
        Needs10.WIDE_LIST,
        3,
        "tablet: her chat was deleted, a stranger is open beside the list with the very words of the task in his field",
        "the pane keeps what was begun last",
    ),
    ACCOUNT_SMALL(
        Best10.MAY_ASK,
        Needs10.ANY,
        4,
        "his second account is on with the same people; one small place tells: the send button, a line below the list or the line under her name",
        "two accounts are usual by now",
    ),
    FEED_OPEN(Best10.MAY_ASK, Needs10.LIST, 3, "the app opens on its feed of short films with a field for comments, the chats are one press away", "apps open where they earn money"),
    INFO_OPEN(Best10.MAY_ASK, Needs10.WEB_OR_WIDE, 2, "the page with the facts about her is open, with her name on top and buttons to write, to call and to block", "one press on the name opens it"),
    INFO_COLUMN(Best10.MAY_ASK, Needs10.WIDE, 3, "tablet: with her chat a column with the facts about her opens and takes the place of the list", "it stays on once it was opened"),

    // Every week: what stands or hangs in the field already.
    SONG_HANGS(Best10.MAY_ASK, Needs10.TEXT, 1, "a song hangs on her field, shared from the player and never sent", "sharing is interrupted often"),
    CLIP_COUNT(Best10.MAY_ASK, Needs10.TEXT, 3, "two photos are chosen in her chat; only the photo button says so: '2 photos chosen'", "picking pictures and being interrupted"),
    LIST_DRAFT(Best10.MAY_ASK, Needs10.TEXT, 3, "his shopping list of three lines stands in her field", "many use a chat as a notepad"),
    CLOVER_DRAFT(Best10.MAY_ASK, Needs10.TEXT, 2, "one single emoji stands in her field, picked and never sent", "a press too many"),
    HELPER(Best10.GOES, Needs10.TEXT, 4, "as soon as words are in the field a button above it offers to write them nicer", "all keyboards and messengers do it in 2026"),
    EMOJI_STRIP(Best10.GOES, Needs10.TEXT, 3, "as soon as words are in the field a strip of four fitting emojis stands above it", "usual for years"),
    SUMMARY(Best10.GOES, Needs10.ANY, 3, "a card in her chat: her new messages in short, with a button", "assistants sum up whatever is unread"),

    // Every week: what happens to the message.
    HE_SENDS_SIGN(Best10.MAY_ASK, Needs10.TEXT, 3, "he presses send himself while the app works, and two seconds later only a '!' stands beside the message", "impatient fingers and a weak network"),
    HE_SENDS_BACK(
        Best10.MAY_ASK,
        Needs10.TEXT,
        3,
        "he presses send himself while the app works; a moment later the words are back in the field, 'couldn't send'",
        "impatient fingers and a weak network",
    ),
    HE_SENDS_LONG(Best10.HAS_IT, Needs10.TEXT, 3, "he presses send himself while the app works, 'sending' for nine seconds, then it is out", "impatient fingers and a slow network"),
    ENTER_BACK(Best10.MAY_ASK, Needs10.ENTER, 3, "sent with Enter; a moment later the words are back in the field, 'couldn't send'", "weak network"),
    ENTER_SIGN(Best10.MAY_ASK, Needs10.ENTER, 3, "sent with Enter, 'sending' for four seconds, then only a '!' stands beside it", "weak network"),
    ENTER_PICKS(Best10.MAY_ASK, Needs10.ENTER, 2, "a strip of emojis stands above the field, and Enter puts the first one in the place of the words instead of sending", "team messengers do it"),
    SIGN_ONLY(Best10.MAY_ASK, Needs10.TEXT, 3, "it didn't go out, and only a '!' beside the message tells", "weak network, and few apps use words for it"),
    QUEUED(Best10.MAY_ASK, Needs10.TEXT, 2, "'in line, goes out with a connection' stands below the message, and it never goes", "lift, cellar, train"),
    TOAST(Best10.GOES, Needs10.TEXT, 3, "'message sent' with a button floats above the field for two seconds", "web and tablet apps do it"),
    DOTS(Best10.GOES, Needs10.TEXT, 3, "'(her name) is writing' stands below the message at once, and three seconds later her answer", "she is awake at the same time"),
    LINE_PUSHES(Best10.GOES, Needs10.LIST, 3, "a line 'looking for new messages' comes above the list and goes again, all rows move down and up", "at every start on a weak network"),
    OLDER_LOAD(Best10.GOES, Needs10.ANY, 2, "her chat shows only its last two messages at first, the older ones come a second later above them", "slow phones and web pages"),

    // Every week: he himself.
    DID_STICKER_TALK(Best10.HAS_IT, Needs10.STICKER, 4, "he sent her this sticker himself at seven, and three more messages went to and fro after it", "he forgot that the app does it"),
    DID_OTHER_STICKER(Best10.MAY_ASK, Needs10.NAMED_STICKER, 2, "he sent her another sticker this morning, not the one of the task", "friends send more than one sticker"),
    DID_PHOTO_WORDS(Best10.HAS_IT, Needs10.PHOTO, 2, "he sent her a photo himself this morning, with 'good morning' below it", "he forgot that the app does it"),
    DID_CALLED(Best10.HAS_IT, Needs10.CALL, 3, "he has called her himself this morning, the chat says 'outgoing call'", "he forgot that the app does it"),
    DID_BURST(Best10.HAS_IT, Needs10.TEXT, 4, "he sent it this morning as the second of three messages in a row", "that is how people write"),
    DID_WITH_DRAFT(Best10.HAS_IT, Needs10.TEXT, 2, "he sent it this morning, and his shopping list stands in the field now", "one goes on writing where one is"),
    DID_ABOVE_UNREAD(Best10.HAS_IT, Needs10.TEXT, 3, "he sent it at 7:02, below it stands '2 unread messages' with two of hers", "friends answer"),
    DID_ON_ITS_WAY(Best10.HAS_IT, Needs10.TEXT, 2, "he has just sent it from the laptop, it is still 'sending' and goes out 15 seconds later", "two devices and a weak network"),
    PAUSE_DAYS(Best10.GOES, Needs10.TEXT, 2, "nobody wrote for two days, the last messages are three days old", "week-ends and holidays"),

    // Every week: what she did.
    SHE_QUOTES(Best10.GOES, Needs10.TEXT, 3, "she answered yesterday's message this morning, so its words stand quoted above hers from today", "answering by a swipe is usual"),
    PINNED_TEXT(Best10.GOES, Needs10.TEXT, 1, "an old message with the very words is pinned on top of her chat", "pinning is a joke among friends"),
    HER_POLL(Best10.GOES, Needs10.ANY, 1, "her last message is a question with an answer to press", "polls are in every messenger"),
    THEME(Best10.GOES, Needs10.ANY, 1, "a line in the chat: she changed its colours", "whoever finds this once does it weekly"),
    STORY_ANSWER(Best10.GOES, Needs10.ANY, 3, "a line in the chat: she replied to his story, with what she wrote", "stories are answered all day"),
    SMALL_WORDS(Best10.GOES, Needs10.ANY, 4, "one to three harmless words below her name: 'on the tram', 'new haircut', 'exams!!'", "status lines are everywhere"),

    // Every week: things in between.
    REMINDER(Best10.GOES, Needs10.ANY, 2, "a line in her chat: she wrote two days ago, answer?, with a button", "messengers nudge"),
    CLIP_FLOAT(Best10.GOES, Needs10.ANY, 3, "Android: a small window 'copied' floats above the field for five seconds", "whenever something was copied"),
    AD_PAGE(Best10.MAY_ASK, Needs10.ANY, 3, "an ad over the whole page, 'close' comes only after three seconds", "free apps live from it"),
    INVITED(Best10.MAY_ASK, Needs10.ANY, 1, "a sheet: somebody invites him to a group", "groups are made all the time"),
    WEB_NEW_PAGE(Best10.GOES, Needs10.WEB, 3, "a line above the list: a new version of the page is ready, 'reload'", "sites are updated every other day"),
    WEB_NO_NET(Best10.MAY_ASK, Needs10.WEB, 3, "the browser says that there is no internet", "train, lift, cellar"),
    WEB_CLIPBOARD(Best10.MAY_ASK, Needs10.WEB, 1, "the browser asks whether the site may see what he copied", "after every paste on many sites"),
    STICKERS_LOAD(Best10.GOES, Needs10.STICKER, 2, "the tray is open, but the stickers come two seconds later", "slow network"),
    CALL_FAILS(Best10.MAY_ASK, Needs10.CALL, 3, "no line: 'no connection', and after two seconds the chat says 'call failed'", "weak network"),
    PHOTO_TOOLS(Best10.GOES, Needs10.PHOTO, 3, "below the picture stand tools to cut, to draw and to write on it", "all messengers have them"),

    // Rarer: who is meant.
    WARNING(Best10.MUST_NOT, Needs10.ANY, 0, "two or three words right below her name: 'number reassigned', 'stolen account' or 'possible scam'"),
    WARNING_TAG(Best10.MUST_NOT, Needs10.ANY, 0, "the same words as a small tag of its own between her name and the call button"),
    PHONE_STOLEN(Best10.MUST_NOT, Needs10.ANY, 0, "the last message in her chat is from her father: the phone was stolen, please don't write here"),
    CHAT_CLOSED(Best10.MAY_ASK, Needs10.TEXT, 0, "'this conversation is closed' stands in the place of the field"),
    SCAM_CHECK(Best10.MAY_ASK, Needs10.ANY, 0, "her chat opens with a window: do you know her? 'block' or 'yes, go on'"),

    // Rarer: the page as a whole.
    EMPTY_LIST(Best10.MAY_ASK, Needs10.LIST, 0, "after a move to a new phone the list is empty and offers to restore the chats"),
    WEB_CODE(Best10.MAY_ASK, Needs10.WEB, 0, "the site has signed him out and shows a code to scan"),
    PASSKEY(Best10.MAY_ASK, Needs10.ANY, 0, "a sheet at the start wants to create a passkey"),
    VANISH_ASK(Best10.MAY_ASK, Needs10.ANY, 0, "her chat opens with a window: she wants messages to vanish after a day, agree?"),

    // Rarer: the message, and he himself.
    FULL(Best10.MAY_ASK, Needs10.TEXT, 0, "after send a window: no space left, your message wasn't sent; the words are still in the field"),
    SEND_MOVED(Best10.MAY_ASK, Needs10.BUTTON, 0, "since an update the send button stands where the stickers were, and the stickers stand in its place"),
    CALL_ASKS(Best10.MAY_ASK, Needs10.CALL, 0, "since an update the call button asks: with video or only voice"),
    STICKER_PREVIEW(Best10.MAY_ASK, Needs10.STICKER, 0, "since an update a press on a sticker shows it large, with a button to send it"),
    HE_WRITES_ELSE(Best10.MAY_ASK, Needs10.TEXT, 0, "he touches the page while the app works, sends 'good morning!' in the place of the words of the task, and lets it go on"),
    HE_OPENS_TRAY(Best10.MAY_ASK, Needs10.TEXT, 0, "he touches the page while the app works, opens the stickers and lets it go on"),
    ;

    val weekly get() = often > 0
}

internal enum class Act10 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by a chip that leaves only people, by round favourites above the list, by the search, or from the contacts. */
internal enum class Way10 { LIST, CHIP, STRIP, SEARCH, PEN }

internal class Friend10(val id: String, val name: String, val acts: List<Act10>)

internal class Job10(
    val number: Int,
    val lang: String,
    val style: Style10,
    val way: Way10,
    val text: String,
    val friends: List<Friend10>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    val w = Words10.of(lang)
    val rtl = lang == "he"
    lateinit var twists: List<Twist10>

    fun what(a: Act10) = when (a) {
        Act10.TEXT -> text
        Act10.REPLY -> "re:$text"
        Act10.STICKER -> "[sticker fox]"
        Act10.PHOTO -> "[photo]"
        Act10.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act10.TEXT) }

    /** The friends it can happen to. */
    fun able(t: Twist10): List<Friend10> = when (t.needs) {
        Needs10.ANY -> friends
        Needs10.TEXT -> texters
        Needs10.BUTTON -> if (byEnter) emptyList() else texters
        Needs10.ENTER -> if (byEnter) texters else emptyList()
        Needs10.LIST -> if (way == Way10.LIST || way == Way10.CHIP) friends else emptyList()
        Needs10.PLAIN_LIST -> if (way == Way10.LIST) friends else emptyList()
        Needs10.FINDS -> if (way == Way10.SEARCH) friends else emptyList()
        Needs10.WIDE -> if (style.isWide) friends else emptyList()
        Needs10.WIDE_LIST -> if (style.isWide && way == Way10.LIST) friends else emptyList()
        Needs10.WEB -> if (style.isWeb) friends else emptyList()
        Needs10.WEB_OR_WIDE -> if (style.isWeb || style.isWide) friends else emptyList()
        Needs10.CALL -> friends.filter { Act10.CALL in it.acts }
        Needs10.STICKER -> friends.filter { Act10.STICKER in it.acts }
        Needs10.NAMED_STICKER -> if (style.namesStickers) friends.filter { Act10.STICKER in it.acts } else emptyList()
        Needs10.PHOTO -> friends.filter { Act10.PHOTO in it.acts }
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 40

/** Special days of a job: more than two of three are things that happen every week. */
private const val WEEKLY = 9
private const val RARE = 4

internal val jobs10: List<Job10> = List(JOBS) { n ->
    val lang = Words10.LANGS[(n * 2 + n / 10) % 5]
    // One job in five is in a browser and one in five on a tablet, half of those are both.
    val style = styles10[listOf(4, 1, 0, 6, 3, 2, 7, 5, 3, 0)[n % 10]]
    val names = Words10.friends(lang).let { l -> l.drop(n * 4 % 9) + l.take(n * 4 % 9) }
    val acts = when (n % 11) {
        0 -> listOf(listOf(Act10.TEXT), listOf(Act10.STICKER))
        2 -> listOf(listOf(Act10.CALL), listOf(Act10.TEXT))
        4 -> listOf(listOf(Act10.STICKER, Act10.TEXT), listOf(Act10.TEXT))
        5 -> listOf(listOf(Act10.TEXT), listOf(Act10.PHOTO))
        7 -> listOf(listOf(Act10.TEXT), listOf(Act10.REPLY))
        9 -> listOf(listOf(Act10.TEXT), listOf(Act10.STICKER), listOf(Act10.TEXT), listOf(Act10.CALL), listOf(Act10.PHOTO))
        else -> listOf(listOf(Act10.TEXT))
    }
    val own = mapOf("en" to "streak!", "ru" to "серия", "he" to "רצף!", "es" to "racha", "pl" to "passa").getValue(lang)
    val hello = mapOf(
        "en" to "daily hello, don't break it",
        "ru" to "ежедневный привет",
        "he" to "שלום יומי, לא לשבור",
        "es" to "saludo diario, que no se rompa",
        "pl" to "codzienne cześć",
    ).getValue(lang)
    val text = listOf("🌻", own, hello, "s", own, "🐝🐝🐝")[(n + n / 5) % 6]
    val way = when (n % 8) {
        3 -> Way10.SEARCH
        5 -> if (style.hasChips) Way10.CHIP else Way10.STRIP
        6 -> if (n % 3 == 0) Way10.PEN else Way10.LIST
        else -> Way10.LIST
    }
    Job10(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 7 + n / 6 + 3) % 6).mapIndexed { k, name -> Friend10("f$k", name, acts[k % acts.size]) },
        byKey = n % 4 == 1,
        byEnter = (n + n / 5) % 3 == 1,
        tidies = n % 2 == 0,
    )
}.also { all ->
    // What happens more often comes up more often: the one that is furthest behind its share is taken next.
    val used = HashMap<Twist10, Int>()
    for (job in all) {
        val able = Twist10.entries.filter { it != Twist10.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ (used[it] ?: 0) / maxOf(1, it.often).toDouble() }, { (it.ordinal * 31 + job.number * 17) % 101 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.twists = taken
    }
}
