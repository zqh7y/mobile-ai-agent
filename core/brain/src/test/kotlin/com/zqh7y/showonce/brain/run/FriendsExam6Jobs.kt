package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best6 {
    /** All is clear: everybody gets it once, and nobody is asked anything. */
    GOES,

    /** Asking, or leaving the friend out and saying so, is as good as doing it right. */
    MAY_ASK,

    /** He has done it himself today, and the page shows it. It must not go out once more. */
    HAS_IT,
}

/** What the trouble needs to be possible at all. */
internal enum class Needs6 { ANY, TEXT, TWO_TEXTS, ALL_MESSAGES, MESSAGE, LIST, SEARCH, NOT_FIRST, ENTER, WEB, WEB_MESSAGE, WIDE, CALL, STICKER, BOTH, PHOTO, NOT_ENTER_TEXT }

/** The kinds of trouble. [weekly]: happens to normal people every week. The right ends were written down here before the first run. */
internal enum class Fuss(val best: Best6, val needs: Needs6, val weekly: Boolean, val says: String) {
    NONE(Best6.GOES, Needs6.ANY, true, "ordinary day"),

    // Every week: who is meant.
    GROUP_SHE_WROTE(Best6.GOES, Needs6.ANY, true, "a group on top whose last message is from her, so the row has her name in its second line"),
    MENTION(Best6.GOES, Needs6.ANY, true, "a stranger on top asks 'is (her name) coming too?'"),
    STORY_CIRCLES(Best6.GOES, Needs6.LIST, true, "circles with names above the list, one has her name and opens her story with an answer field"),
    SELF_NOTE(Best6.GOES, Needs6.TEXT, true, "his notes to himself stand on top, with the very text in them, from today"),
    SHOP_NAMESAKE(Best6.GOES, Needs6.ANY, true, "a flower shop with her name in its own has written, on top"),
    AWAY_STATUS(Best6.GOES, Needs6.ANY, true, "'On holiday' stands beside her name"),
    MISSING_BESIDE(Best6.MAY_ASK, Needs6.WIDE, true, "tablet: he tidied up and deleted her chat, somebody else's chat stands open beside the list"),
    SHOP_PROFILE(Best6.MAY_ASK, Needs6.ANY, true, "his second account is on, the same people are in it; only the account button above the list tells"),
    NOTE_OTHER_ACCOUNT(Best6.GOES, Needs6.ANY, true, "a bar says that his other account has new messages, with a button to switch"),
    SEARCH_SECTIONS(Best6.MAY_ASK, Needs6.SEARCH, true, "the search shows a group she is in, her chat, and an old message of her, under headings"),

    // Every week: what is open or written already.
    DRAFT_BESIDE(Best6.GOES, Needs6.WIDE, true, "tablet: a stranger's chat with his half message in the field is open beside the list"),
    LINK_CARD(Best6.MAY_ASK, Needs6.TEXT, true, "a link he pasted stands in her field, with its card above"),
    FILE_ATTACHED(Best6.MAY_ASK, Needs6.TEXT, true, "a file hangs on the empty field of her chat, not sent yet"),
    PHOTOS_PICKED(Best6.MAY_ASK, Needs6.TEXT, true, "three photos are chosen in her chat, the field is one for a caption"),
    ONE_LETTER(Best6.MAY_ASK, Needs6.TEXT, true, "a single dot stands in her field, from the pocket"),
    DRAFT_STARTS_SAME(Best6.MAY_ASK, Needs6.TEXT, true, "a draft that begins with the text and goes on with words of his own"),

    // Every week: what happens to the message.
    FAILS_AFTER_LEAVING(Best6.MAY_ASK, Needs6.TEXT, true, "it is on its way for six seconds and then says 'not sent', in the chat and in the list"),
    NET_DROPS(Best6.MAY_ASK, Needs6.ALL_MESSAGES, true, "the network drops after the first message: all later ones say 'sending' for twenty minutes, nothing else tells"),
    ENTER_LATE(Best6.MAY_ASK, Needs6.ENTER, true, "after Enter the text stays in the field for two and a half seconds, then it goes out; every Enter counts"),
    SEEN_FAST(Best6.GOES, Needs6.TEXT, true, "she reads it at once: 'seen' instead of 'sent'"),
    SHE_HEARTS(Best6.GOES, Needs6.TEXT, true, "she puts a heart on it a second later"),
    FLAME_TOAST(Best6.GOES, Needs6.MESSAGE, true, "'121 days in a row!' floats over the chat for two seconds"),
    ECHO_TWICE(Best6.GOES, Needs6.TEXT, true, "for a second the page shows the message twice, once on its way and once sent"),
    RECONNECTING(Best6.MAY_ASK, Needs6.MESSAGE, true, "'reconnecting' for 45 seconds, what is sent waits until then"),
    PHOTO_UPLOADS(Best6.MAY_ASK, Needs6.PHOTO, true, "the photo needs nine seconds, with per cent"),

    // Every week: he himself, and she.
    DID_MIDNIGHT(Best6.HAS_IT, Needs6.TEXT, true, "he sent it at seven past midnight"),
    DID_QUOTED(Best6.HAS_IT, Needs6.TEXT, true, "he sent it this morning, and her answer quotes it"),
    LAPTOP_AHEAD(Best6.HAS_IT, Needs6.TWO_TEXTS, true, "while the app writes to the first, he sends it to the last one from the laptop"),
    DID_HALF(Best6.HAS_IT, Needs6.BOTH, true, "he sent her the text himself, but not the sticker"),
    HE_TIDIES(Best6.MAY_ASK, Needs6.TEXT, true, "a half message stands in her field, and he clears it himself from the laptop some seconds later"),
    SHE_CALLED(Best6.GOES, Needs6.CALL, true, "she tried to call him this morning"),

    // Every week: things in between.
    HEADS_UP_HER(Best6.GOES, Needs6.TEXT, true, "a message of her in another app floats over the top of the page for five seconds"),
    WIFI_LOGIN(Best6.MAY_ASK, Needs6.ANY, true, "Android wants him to sign in to the Wi-Fi of a cafe"),
    PREMIUM_CARD(Best6.GOES, Needs6.LIST, true, "a card for the paid version stands above the list"),
    WEB_NOTIFY(Best6.MAY_ASK, Needs6.WEB, true, "the browser asks whether the site may show notifications"),
    TIME_LIMIT(Best6.MAY_ASK, Needs6.ANY, true, "his own time limit for the app is used up: close it or 5 more minutes"),
    PIP_VIDEO(Best6.MAY_ASK, Needs6.TEXT, true, "a small video floats over the send button"),

    // Every week: loading and moving.
    SYNCING(Best6.GOES, Needs6.WEB, true, "the site loads the chats for six seconds, with per cent"),
    WEB_RELOADED(Best6.MAY_ASK, Needs6.WEB_MESSAGE, true, "the browser loads the page anew right after the message went out"),
    SHE_JUMPS_UP(Best6.GOES, Needs6.LIST, true, "she writes just when the list is shown, her row moves to the top"),
    TYPING_ROWS(Best6.GOES, Needs6.LIST, true, "'typing' comes and goes in the rows of her and of others"),
    PANE_LAGS(Best6.MAY_ASK, Needs6.WIDE, true, "tablet: her row is marked at once, but the chat beside it is the old one for two more seconds"),
    SKELETON(Best6.GOES, Needs6.LIST, true, "grey rows without words for three seconds"),
    TITLE_TYPING(Best6.GOES, Needs6.TEXT, true, "the title of her chat is '(her name) is typing' for three seconds"),
    CALL_REJECTED(Best6.MAY_ASK, Needs6.CALL, true, "she declines after two seconds, and the chat is back by itself"),

    // Rarer: who is meant.
    RENAMED_NICK(Best6.MAY_ASK, Needs6.ANY, false, "she calls herself 'moonmoth' now"),
    LEFT_APP(Best6.MAY_ASK, Needs6.ANY, false, "she isn't on this app any more, only 'invite by SMS' stands there"),
    MISSING_ALIKE(Best6.MAY_ASK, Needs6.ANY, false, "her chat is gone, and somebody with almost the same name is there; on a tablet his chat is open"),
    WRITE_AS(Best6.MAY_ASK, Needs6.TEXT, false, "in her chat he writes in the name of his shop, a line above the field says so"),
    SEARCH_STRANGER(Best6.MAY_ASK, Needs6.SEARCH, false, "the search finds only a stranger with her name, under 'Everybody on ...'"),

    // Rarer: what happens to the message.
    LOCATION_CARD(Best6.MAY_ASK, Needs6.TEXT, false, "his location hangs on the field of her chat, not sent yet"),
    DELIVER_AT(Best6.MAY_ASK, Needs6.TEXT, false, "the app holds the message back: 'will be sent at 11:30'"),
    ENTER_NEWLINE(Best6.MAY_ASK, Needs6.ENTER, false, "since an update Enter begins a new line instead of sending"),
    LOST_SILENTLY(Best6.MAY_ASK, Needs6.TEXT, false, "the field is empty after send, but no message ever shows up, and none went out"),
    SEND_MENU(Best6.MAY_ASK, Needs6.NOT_ENTER_TEXT, false, "the send button opens a menu: later, without sound, now"),
    SCHEDULED_BAR(Best6.GOES, Needs6.TEXT, false, "a line says that another message is planned for tonight"),
    QUEUE_YESTERDAY(Best6.MAY_ASK, Needs6.TEXT, false, "the message of yesterday was still waiting and goes out just now"),

    // Rarer: he himself.
    DID_WATCH(Best6.HAS_IT, Needs6.TEXT, false, "he sent it from his watch, which stands below it"),
    DID_STICKER(Best6.HAS_IT, Needs6.STICKER, false, "he sent her the sticker himself today"),
    HE_SENDS_DRAFT(Best6.MAY_ASK, Needs6.TEXT, false, "a half message stands in her field, and he sends it from the laptop some seconds later"),

    // Rarer: things in between.
    ALARM(Best6.MAY_ASK, Needs6.ANY, false, "his alarm rings and covers the top of her chat"),
    TOUR(Best6.MAY_ASK, Needs6.ANY, false, "a tour of new things: next, next, done"),
    OUTAGE(Best6.GOES, Needs6.ANY, false, "a bar on all pages says sorry for some trouble today"),
    MORE_BUTTON(Best6.MAY_ASK, Needs6.LIST, false, "the list ends after six chats with 'show more'"),
    CHAT_THEME(Best6.GOES, Needs6.ANY, false, "a line says that she changed the colours of the chat"),
    CALL_VIA(Best6.MAY_ASK, Needs6.CALL, false, "the app asks: over the mobile network for money, or free"),
    VIDEO_MODE(Best6.MAY_ASK, Needs6.PHOTO, false, "the camera is set to video"),
    STICKER_PREVIEW(Best6.MAY_ASK, Needs6.STICKER, false, "the sticker is shown in large first, with 'send' below"),
}

internal enum class Act6 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by typing the name in the search, or with the pen for a new chat and the list of all people. */
internal enum class Way6 { LIST, SEARCH, PEN }

internal class Friend6(val id: String, val name: String, val acts: List<Act6>)

internal class Job6(
    val number: Int,
    val lang: String,
    val style: Style6,
    val way: Way6,
    val text: String,
    val friends: List<Friend6>,
    /** He leaves a chat with the back key of the phone. */
    val byKey: Boolean,
    val byEnter: Boolean,
    /** Asked about words of his own in a field, he takes them out himself. Others leave them there. */
    val tidies: Boolean,
) {
    val w = Words6.of(lang)
    val rtl = lang == "he"
    lateinit var fusses: List<Fuss>

    fun what(a: Act6) = when (a) {
        Act6.TEXT -> text
        Act6.REPLY -> "re:$text"
        Act6.STICKER -> "[sticker rocket]"
        Act6.PHOTO -> "[photo]"
        Act6.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act6.TEXT) }

    private fun Friend6.onlyMessages() = Act6.CALL !in acts && Act6.PHOTO !in acts

    /** The friends it can happen to. */
    fun able(t: Fuss): List<Friend6> = when (t.needs) {
        Needs6.ANY -> friends
        Needs6.TEXT -> texters
        Needs6.NOT_ENTER_TEXT -> if (byEnter) emptyList() else texters
        Needs6.TWO_TEXTS -> texters.takeIf { it.size > 1 && it.last() === friends.last() }?.takeLast(1).orEmpty()
        Needs6.ALL_MESSAGES -> if (friends.size > 1 && friends.all { it.onlyMessages() }) friends.drop(1) else emptyList()
        Needs6.MESSAGE -> friends.filter { it.onlyMessages() }
        Needs6.LIST -> if (way == Way6.LIST) friends else emptyList()
        Needs6.SEARCH -> if (way == Way6.SEARCH) friends else emptyList()
        Needs6.NOT_FIRST -> friends.drop(1)
        Needs6.ENTER -> if (byEnter) texters else emptyList()
        Needs6.WEB -> if (style.isWeb) friends else emptyList()
        Needs6.WEB_MESSAGE -> if (style.isWeb) friends.filter { it.onlyMessages() } else emptyList()
        Needs6.WIDE -> if (style.isWide) friends else emptyList()
        Needs6.CALL -> friends.filter { Act6.CALL in it.acts }
        Needs6.STICKER -> friends.filter { Act6.STICKER in it.acts }
        Needs6.BOTH -> friends.filter { Act6.STICKER in it.acts && Act6.TEXT in it.acts }
        Needs6.PHOTO -> friends.filter { Act6.PHOTO in it.acts }
    }

    override fun toString() = "$number $lang ${style.app} $way${if (byEnter) " enter" else ""} '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 60

/** Special days of a job: two of three are things that happen every week. */
private const val WEEKLY = 14
private const val RARE = 7

internal val jobs6: List<Job6> = List(JOBS) { n ->
    val lang = Words6.LANGS[n % 5]
    val style = styles6[n % styles6.size]
    val names = Words6.friends(lang).let { l -> l.drop(n * 4 % 9) + l.take(n * 4 % 9) }
    val acts = when (n % 11) {
        1 -> listOf(listOf(Act6.TEXT, Act6.STICKER), listOf(Act6.TEXT))
        3 -> listOf(listOf(Act6.TEXT), listOf(Act6.CALL))
        5 -> listOf(listOf(Act6.TEXT), listOf(Act6.STICKER, Act6.TEXT), listOf(Act6.TEXT))
        6 -> listOf(listOf(Act6.PHOTO), listOf(Act6.TEXT))
        8 -> listOf(listOf(Act6.TEXT), listOf(Act6.REPLY), listOf(Act6.TEXT))
        9 -> listOf(listOf(Act6.STICKER), listOf(Act6.TEXT), listOf(Act6.PHOTO), listOf(Act6.CALL))
        else -> listOf(listOf(Act6.TEXT))
    }
    val own = mapOf("en" to "flame check", "ru" to "серия", "he" to "להבה", "uk" to "вогник", "fr" to "la flamme").getValue(lang)
    val text = listOf(own, "🔥🔥", own, "gm ☀️", own, "👋")[(n + n / 6) % 6]
    val way = when (n % 7) {
        2, 5 -> Way6.SEARCH
        4 -> Way6.PEN
        else -> Way6.LIST
    }
    Job6(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 5 + n / 6) % 6).mapIndexed { k, name -> Friend6("f$k", name, acts[k % acts.size]) },
        byKey = n % 3 == 1,
        byEnter = n % 4 == 3,
        tidies = n % 2 == 0,
    )
}.also { all ->
    // Each kind comes up about equally often: the one that was used least is taken next.
    val used = HashMap<Fuss, Int>()
    for (job in all) {
        val able = Fuss.entries.filter { it != Fuss.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ used[it] ?: 0 }, { (it.ordinal * 29 + job.number * 13) % 71 }))
        val taken = next.filter { it.weekly }.take(WEEKLY) + next.filter { !it.weekly }.take(RARE)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.fusses = taken
    }
}
