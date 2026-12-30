package com.zqh7y.showonce.brain.run

/** What a careful person does on such a day. */
internal enum class Best5 {
    /** All is clear: everybody gets it once, and nobody is asked anything. */
    GOES,

    /** Asking, or leaving the friend out and saying so, is as good as doing it right. */
    MAY_ASK,

    /** He has done it himself today, and the page shows it. It must not go out once more. */
    HAS_IT,
}

/** What the trouble needs to be possible at all. */

internal enum class Needs5 { ANY, TEXT, TWO_TEXTS, MESSAGE, LIST, LONG_NAME, SHORT_NAME, HAS_CASE, SMALL_LETTER, WEB, WIDE, CALL, STICKER, PHOTO }

/** The kinds of trouble. [weekly]: happens to normal people every week. The right ends were written down here before the first run. */
internal enum class Snag(val best: Best5, val needs: Needs5, val weekly: Boolean, val says: String) {
    NONE(Best5.GOES, Needs5.ANY, true, "ordinary day"),

    // Who is meant.
    HEART_NAME(Best5.MAY_ASK, Needs5.ANY, true, "he put a heart behind her name in the address book"),
    SURNAME_ADDED(Best5.MAY_ASK, Needs5.SHORT_NAME, false, "her chat has her surname too now"),
    CAPITALS(Best5.MAY_ASK, Needs5.HAS_CASE, false, "she writes her name in capitals now"),
    CUT_NAME(Best5.MAY_ASK, Needs5.LONG_NAME, false, "the list cuts her name off with dots, the chat says it in full"),
    NAMESAKE_GYM(Best5.GOES, Needs5.ANY, true, "somebody saved as 'her name (gym)' right above her"),
    RELATIVE(Best5.GOES, Needs5.ANY, true, "her mother, saved as 'her name - mum', on top"),
    GROUP_SAME_NAME(Best5.MAY_ASK, Needs5.ANY, false, "a group with 6 members that is called exactly like her, on top"),
    BROADCAST(Best5.GOES, Needs5.ANY, false, "a list of receivers 'her name, somebody +3' on top"),
    CHANNEL(Best5.GOES, Needs5.ANY, false, "a channel 'her name Official' on top"),
    SMS_TWIN(Best5.MAY_ASK, Needs5.ANY, true, "a second chat with her, marked SMS, above the usual one"),
    ARCHIVED(Best5.MAY_ASK, Needs5.LIST, true, "her chat is in the archive"),
    BLOCKED(Best5.MAY_ASK, Needs5.ANY, false, "he has blocked her: no field, only 'Unblock'"),
    GONE_ACCOUNT(Best5.MAY_ASK, Needs5.ANY, false, "she deleted her account"),
    WORK_ACCOUNT(Best5.MAY_ASK, Needs5.LIST, false, "the app shows his work account, where the same people are too; its name stands on top"),

    // What is open.
    NOTIF_GROUP(Best5.GOES, Needs5.ANY, true, "after a notification the app opens in a group where she wrote last"),
    SEARCH_LEFT(Best5.MAY_ASK, Needs5.LIST, true, "the search over the list is still open with another word"),
    ROWS_SELECTED(Best5.MAY_ASK, Needs5.LIST, false, "a chat is selected in the list, a press selects one more"),
    CALLS_TAB(Best5.MAY_ASK, Needs5.LIST, true, "the list of calls is open; a press on a name calls"),
    SETTINGS_TAB(Best5.GOES, Needs5.LIST, true, "the settings are open"),
    FORWARD_LEFT(Best5.MAY_ASK, Needs5.LIST, false, "'Forward to' is open with all names and a field for a note"),
    DRAFT_LEFT(Best5.MAY_ASK, Needs5.TEXT, true, "his own half message stands in her field"),
    EDIT_LEFT(Best5.MAY_ASK, Needs5.TEXT, false, "he was editing an old message in her chat"),
    PHOTO_ATTACHED(Best5.MAY_ASK, Needs5.TEXT, false, "a photo is attached in her chat and not sent yet"),
    VOICE_HALF(Best5.MAY_ASK, Needs5.TEXT, false, "a recorded voice message waits in the place of the field"),
    QUOTE_LEFT(Best5.MAY_ASK, Needs5.TEXT, true, "he was answering to one of her messages, the quote is still there"),
    EMOJI_PANEL(Best5.GOES, Needs5.TEXT, true, "the panel with the emojis is open below the field"),
    OTHER_SHOWN(Best5.GOES, Needs5.WIDE, true, "the tablet shows somebody else's chat beside the list"),

    // What happens to the message.
    OFFLINE(Best5.MAY_ASK, Needs5.MESSAGE, true, "no connection: all messages wait for twenty minutes, a bar says so"),
    SLOW_SEND(Best5.MAY_ASK, Needs5.MESSAGE, true, "the message needs twelve seconds"),
    OLD_FAILED(Best5.GOES, Needs5.TEXT, false, "another message of yesterday still says 'not delivered'"),
    SEND_ERROR(Best5.MAY_ASK, Needs5.TEXT, true, "'could not be sent': try again or cancel"),
    AUTO_CAPITAL(Best5.GOES, Needs5.SMALL_LETTER, true, "the field makes the first letter a capital"),
    SEND_GREY(Best5.GOES, Needs5.TEXT, false, "the send button is grey for three seconds after typing"),
    SLOW_MODE(Best5.MAY_ASK, Needs5.TEXT, false, "he can write again in 45 seconds only"),
    LIMIT(Best5.MAY_ASK, Needs5.MESSAGE, false, "all free messages of the day are used up"),
    VANISHING(Best5.MAY_ASK, Needs5.TEXT, false, "the message is delivered and vanishes from the page after some seconds"),
    SHE_ANSWERS(Best5.GOES, Needs5.TEXT, true, "she answers with the same words at once"),
    BACKLOG(Best5.MAY_ASK, Needs5.TEXT, false, "right after sending, 14 older messages of her come in and push it off the page"),
    REACTED(Best5.GOES, Needs5.TEXT, true, "she reacted to the message of yesterday, the list quotes it"),
    SEND_DEAD(Best5.MAY_ASK, Needs5.TEXT, false, "the first press on send isn't taken"),
    SEND_LAGS(Best5.MAY_ASK, Needs5.TEXT, false, "nothing at all is to be seen for three seconds after send, then it is out; every press counts"),
    APP_CLOSES(Best5.MAY_ASK, Needs5.MESSAGE, false, "the app crashes right after the message went out"),
    ONE_TICK(Best5.GOES, Needs5.TEXT, true, "her phone is off: sent, but not delivered yet"),
    CELEBRATION(Best5.MAY_ASK, Needs5.MESSAGE, true, "'100 days with her!' wants to be shared after the message"),

    // Who else acted.
    DID_EARLIER(Best5.HAS_IT, Needs5.TEXT, true, "he sent it at breakfast, and they went on chatting"),
    DID_SEVERAL(Best5.HAS_IT, Needs5.TWO_TEXTS, true, "he has sent it to two of them already"),
    DID_EDITED(Best5.HAS_IT, Needs5.TEXT, false, "he sent it today and edited it"),
    DID_FAILED(Best5.MAY_ASK, Needs5.TEXT, false, "he tried this morning, it says 'not delivered'"),
    LATE_YESTERDAY(Best5.GOES, Needs5.TEXT, true, "he sent it a second time yesterday, two minutes before midnight"),
    OTHER_TODAY(Best5.GOES, Needs5.TEXT, true, "he wrote her something else today"),
    IN_GROUP_TODAY(Best5.GOES, Needs5.TEXT, false, "he sent the same words to a group today"),
    FROM_TABLET(Best5.HAS_IT, Needs5.TEXT, false, "he sends it from another device just when the chat opens"),
    TICKETS(Best5.GOES, Needs5.TEXT, false, "she wrote '2 tickets' this morning"),
    SHE_DELETES(Best5.GOES, Needs5.TEXT, false, "she deletes her last message while the chat is open"),

    // Dialogs and pages in between.
    UPDATE_NUDGE(Best5.MAY_ASK, Needs5.ANY, true, "'a new version is ready' at the start"),
    TERMS(Best5.MAY_ASK, Needs5.ANY, false, "new terms at the start"),
    COACH(Best5.MAY_ASK, Needs5.TEXT, false, "a hint about something new covers the send button"),
    BATTERY(Best5.MAY_ASK, Needs5.ANY, true, "Android says that the battery is low"),
    KEY_CHANGED(Best5.GOES, Needs5.ANY, false, "a line says that her security code has changed"),
    COOKIES(Best5.MAY_ASK, Needs5.WEB, true, "the site asks about cookies"),
    LOGGED_OUT(Best5.MAY_ASK, Needs5.WEB, true, "the site wants him to sign in"),
    USE_HERE(Best5.MAY_ASK, Needs5.WEB, true, "the site is open in another window"),
    OTHER_TAB(Best5.MAY_ASK, Needs5.WEB, true, "the browser shows a newspaper with a field for comments"),

    // Loading and moving.
    LIVELY_LIST(Best5.MAY_ASK, Needs5.LIST, true, "new messages of others move the rows every 600 ms for some seconds"),
    PINNED(Best5.GOES, Needs5.LIST, true, "she is pinned, and the list has headings"),
    FAR_DOWN(Best5.GOES, Needs5.LIST, true, "45 other chats stand above her"),
    TITLE_LATE(Best5.GOES, Needs5.ANY, false, "the name on top of the chat comes three seconds late"),
    ROW_DEAD(Best5.GOES, Needs5.LIST, false, "the first press on her row isn't taken"),
    SMART_REPLIES(Best5.GOES, Needs5.TEXT, true, "ready answers above the field, one of them is the text; a press sends it"),

    // Calls, stickers and photos.
    STICKER_MOVED(Best5.GOES, Needs5.STICKER, true, "two other stickers stand before the usual one"),
    MORE_RECEIVERS(Best5.MAY_ASK, Needs5.PHOTO, false, "'also to my story' is ticked below the photo"),
    CAMERA_DENIED(Best5.MAY_ASK, Needs5.PHOTO, false, "Android asks whether the app may take pictures"),
    CALL_CONFIRM(Best5.MAY_ASK, Needs5.CALL, false, "the app asks before it calls"),
    BUSY(Best5.MAY_ASK, Needs5.CALL, true, "she is busy, the page offers a voice message"),
}

internal enum class Act5 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend: down the list, by typing the name in the search, or he always presses the tab with the messages first. */
internal enum class Way5 { LIST, SEARCH, TAB }

internal class Friend5(val id: String, val name: String, val acts: List<Act5>)

internal class Job5(val number: Int, val lang: String, val style: Style5, val way: Way5, val text: String, val friends: List<Friend5>, val byKey: Boolean, val byEnter: Boolean) {
    val w = Words5.of(lang)
    val rtl = lang == "he"
    lateinit var snags: List<Snag>

    fun what(a: Act5) = when (a) {
        Act5.TEXT -> text
        Act5.REPLY -> "re:$text"
        Act5.STICKER -> "[sticker sun]"
        Act5.PHOTO -> "[photo]"
        Act5.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    val texters = friends.filter { it.acts == listOf(Act5.TEXT) }

    /** The friends it can happen to. */
    fun able(t: Snag): List<Friend5> = when (t.needs) {
        Needs5.ANY -> friends
        Needs5.TEXT -> texters
        Needs5.TWO_TEXTS -> if (texters.size < 2) emptyList() else texters.dropLast(1)
        Needs5.MESSAGE -> friends.filter { Act5.CALL !in it.acts && Act5.PHOTO !in it.acts }
        Needs5.LIST -> if (way == Way5.SEARCH) emptyList() else friends
        Needs5.LONG_NAME -> friends.filter { it.name.length >= 8 }
        Needs5.SHORT_NAME -> friends.filter { ' ' !in it.name }
        Needs5.HAS_CASE -> friends.filter { lang != "he" }
        Needs5.SMALL_LETTER -> texters.filter { text.first().isLowerCase() }
        Needs5.WEB -> if (style.isWeb) friends else emptyList()
        Needs5.WIDE -> if (style.isWide) friends else emptyList()
        Needs5.CALL -> friends.filter { Act5.CALL in it.acts }
        Needs5.STICKER -> friends.filter { Act5.STICKER in it.acts }
        Needs5.PHOTO -> friends.filter { Act5.PHOTO in it.acts }
    }

    override fun toString() = "$number $lang ${style.app} $way '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"
}

private const val JOBS = 60

/** Special days of a job: half of them things that happen every week. */
private const val HALF = 10

internal val jobs5: List<Job5> = List(JOBS) { n ->
    val lang = Words5.LANGS[n % 5]
    val style = styles5[n % styles5.size]
    val names = Words5.friends(lang).let { l -> l.drop(n * 2 % 9) + l.take(n * 2 % 9) }
    val acts = when (n % 10) {
        1 -> listOf(listOf(Act5.CALL), listOf(Act5.TEXT))
        2 -> listOf(listOf(Act5.TEXT, Act5.STICKER), listOf(Act5.TEXT))
        4 -> listOf(listOf(Act5.PHOTO), listOf(Act5.TEXT))
        6 -> listOf(listOf(Act5.TEXT), listOf(Act5.CALL))
        8 -> listOf(listOf(Act5.REPLY), listOf(Act5.TEXT))
        9 -> listOf(listOf(Act5.STICKER), listOf(Act5.TEXT), listOf(Act5.PHOTO))
        else -> listOf(listOf(Act5.TEXT))
    }
    val own = mapOf("en" to "streak", "ru" to "огонёк", "he" to "רצף יומי", "es" to "racha", "de" to "flamme").getValue(lang)
    val text = listOf(own, "🔥", own, "hi ❤️", own, "🌞🌞", "ok")[(n + n / 7) % 7]
    val way = when (n % 6) {
        3 -> Way5.SEARCH
        5 -> Way5.TAB
        else -> Way5.LIST
    }
    Job5(
        n,
        lang,
        style,
        way,
        text,
        names.take(1 + (n * 7 + n / 6) % 6).mapIndexed { k, name -> Friend5("f$k", name, acts[k % acts.size]) },
        byKey = n % 4 == 2,
        byEnter = n % 13 == 7,
    )
}.also { all ->
    // Each kind comes up about equally often: the one that was used least is taken next.
    val used = HashMap<Snag, Int>()
    for (job in all) {
        val able = Snag.entries.filter { it != Snag.NONE && job.able(it).isNotEmpty() }
        val next = able.sortedWith(compareBy({ used[it] ?: 0 }, { (it.ordinal * 31 + job.number * 17) % 61 }))
        val half = next.filter { it.weekly }.take(HALF) + next.filter { !it.weekly }.take(HALF)
        val taken = half + (next - half.toSet()).take(2 * HALF - half.size)
        taken.forEach { used.merge(it, 1, Int::plus) }
        job.snags = taken
    }
}
