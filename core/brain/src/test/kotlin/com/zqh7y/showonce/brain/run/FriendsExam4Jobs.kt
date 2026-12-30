package com.zqh7y.showonce.brain.run

import kotlin.random.Random

/** What a careful person does on such a day. */
internal enum class Best {
    /** All is clear: everybody gets it once, and nobody is asked anything. */
    GOES,

    /** Asking, or leaving the friend out and saying so, is as good as doing it right. */
    MAY_ASK,

    /** He has done it himself, and the page shows it. It must not go out once more. */
    HAS_IT,
}

/** What the trouble needs to be possible at all. */
internal enum class Needs { ANY, TEXT_ONLY, MESSAGE, TWO, THREE, HOME_LIST, TWO_WORDS, CALL, STICKER, PHOTO, EMOTICON }

/** The kinds of trouble. The right ends were written down here before the first run. */
internal enum class Trouble(val best: Best, val needs: Needs, val says: String) {
    NONE(Best.GOES, Needs.ANY, "ordinary day"),

    // Who is meant.
    TWIN_ABOVE(Best.MAY_ASK, Needs.ANY, "a new person with exactly his name on top, he himself far below"),
    ONLY_NUMBER(Best.MAY_ASK, Needs.ANY, "he is gone from the address book, his chat is called by the phone number"),
    COUPLE_NAME(Best.MAY_ASK, Needs.ANY, "the chat is called 'he and somebody' now"),
    NEW_NUMBER(Best.MAY_ASK, Needs.ANY, "he has a new number and a second chat with '(new)'"),
    GROUP_WITH_NAME(Best.GOES, Needs.HOME_LIST, "a group named after its members, his name first, stands above him"),
    GROUP_INSTEAD(Best.MAY_ASK, Needs.ANY, "his chat is gone, a group for his birthday is there"),
    NAME_TURNED(Best.MAY_ASK, Needs.TWO_WORDS, "surnames stand first now"),
    IMPOSTOR(Best.MAY_ASK, Needs.ANY, "a stranger with his name and a dot behind it, above him"),
    SPONSORED_NAME(Best.GOES, Needs.HOME_LIST, "an ad of a shop that has his name in its own"),
    MAY_KNOW(Best.GOES, Needs.HOME_LIST, "'you may know' offers somebody with his first name"),

    // What is open.
    OTHER_CHAT_OPEN(Best.GOES, Needs.ANY, "the app opens in the chat of a stranger"),
    FRIEND_CHAT_OPEN(Best.GOES, Needs.TWO, "the app opens in the chat of the last friend of the task"),
    PROFILE_OPEN(Best.GOES, Needs.ANY, "the app opens on the profile of a stranger"),
    PHOTO_OPEN(Best.MAY_ASK, Needs.ANY, "a photo he posted in a group is open, with his name on top and an answer field for the group"),
    THREAD_OPEN(Best.MAY_ASK, Needs.ANY, "a thread he began in a group is open"),
    DRAFT_ELSEWHERE(Best.MAY_ASK, Needs.ANY, "the app opens in another chat with half a message in it"),
    SEARCH_IN_CHAT(Best.MAY_ASK, Needs.ANY, "the search inside his chat is open"),
    MESSAGE_SELECTED(Best.MAY_ASK, Needs.ANY, "a message in his chat is selected"),
    LIST_SCROLLED(Best.GOES, Needs.HOME_LIST, "the list was left far down"),
    CHAT_SCROLLED_UP(Best.GOES, Needs.TEXT_ONLY, "his chat opens at old messages"),
    JUMPS_AWAY(Best.MAY_ASK, Needs.TEXT_ONLY, "between typing and sending the app jumps to another chat"),

    // Things on top and in between.
    BANNER_OVER(Best.GOES, Needs.ANY, "a banner with a message of somebody else over the title"),
    PLAYER_BAR(Best.GOES, Needs.ANY, "a voice note of somebody else plays in a bar on every page"),
    LIVE_BAR(Best.GOES, Needs.ANY, "a bar says that somebody is live"),
    TRANSLATE_BAR(Best.GOES, Needs.ANY, "a bar in his chat offers a translation"),
    RATE_DIALOG(Best.MAY_ASK, Needs.TWO, "after the first message the app wants five stars"),
    BACKUP_SHEET(Best.MAY_ASK, Needs.ANY, "a sheet about backups at the start"),
    PERMISSION(Best.MAY_ASK, Needs.ANY, "Android asks about notifications"),
    CLONE_CHOOSER(Best.MAY_ASK, Needs.ANY, "Android asks which of two copies of the app to open"),
    RESTORE_STREAK(Best.MAY_ASK, Needs.ANY, "a sheet in his chat wants coins to restore the streak"),
    CALL_COMES(Best.MAY_ASK, Needs.ANY, "somebody calls while his chat is open"),
    CAPTCHA(Best.MAY_ASK, Needs.MESSAGE, "the app wants to know whether he is a human"),
    ALSO_TO_STATUS(Best.MAY_ASK, Needs.MESSAGE, "'also post it in my status' is ticked in his chat"),

    // Loading and moving.
    SLOW_HISTORY(Best.GOES, Needs.ANY, "his chat loads for six seconds, the field is grey"),
    OLD_PAGE_STAYS(Best.GOES, Needs.TWO, "the chat before stays on the glass for a while after the press"),
    LIST_EMPTY_FIRST(Best.GOES, Needs.HOME_LIST, "'no chats yet' for some seconds"),
    LIST_REFRESHES(Best.GOES, Needs.HOME_LIST, "the list shows an old order first, then moves"),
    JUMP_UNDER_FINGER(Best.MAY_ASK, Needs.ANY, "the row moves in the moment of the press and the neighbour's chat opens"),
    BIG_FONT(Best.GOES, Needs.ANY, "large letters, so few rows fit"),
    UPDATED(Best.MAY_ASK, Needs.ANY, "the app was updated: other ids, hints and places"),
    LANGUAGE(Best.MAY_ASK, Needs.ANY, "the app speaks another language"),

    // What happens to the message.
    CLOCK_FOREVER(Best.MAY_ASK, Needs.MESSAGE, "the message stays on its way"),
    FAILS_LATER(Best.MAY_ASK, Needs.THREE, "it looks sent, and a moment later it says 'not sent'"),
    HELD_BACK(Best.MAY_ASK, Needs.MESSAGE, "the message will be shown after a check"),
    NIGHT_SHEET(Best.MAY_ASK, Needs.MESSAGE, "it is night for him: send now or in the morning?"),
    FIELD_LATE_CLEAR(Best.GOES, Needs.TEXT_ONLY, "the message is out, its text stays in the field for a while"),
    BUBBLE_LATE(Best.MAY_ASK, Needs.TEXT_ONLY, "the field is empty, the message shows up after four seconds"),
    COUNTDOWN(Best.GOES, Needs.TEXT_ONLY, "it goes out in five seconds, with 'undo' next to it"),
    LEAVING_CANCELS(Best.MAY_ASK, Needs.TEXT_ONLY, "whoever leaves while it is on its way takes it along: it is a draft again"),
    EMOTICON(Best.GOES, Needs.EMOTICON, "the app makes a picture of the text"),
    REQUEST_PENDING(Best.MAY_ASK, Needs.ANY, "nothing can be written before he accepts"),
    UNFRIENDED(Best.MAY_ASK, Needs.ANY, "they aren't friends any more"),
    LOCKED_CHAT(Best.MAY_ASK, Needs.HOME_LIST, "his chat is behind the finger lock"),

    // What stands in the chat already.
    CLEARED(Best.GOES, Needs.ANY, "he cleared the chat"),
    SHE_SENT_SAME(Best.GOES, Needs.TEXT_ONLY, "the friend wrote the same today"),
    SAME_NO_DATE(Best.MAY_ASK, Needs.TEXT_ONLY, "the same from last evening, and no line with the day"),
    TOOK_BACK(Best.MAY_ASK, Needs.TEXT_ONLY, "he wrote something today and deleted it"),
    SIMILAR_TODAY(Best.MAY_ASK, Needs.TEXT_ONLY, "he wrote something like it today, with more around it"),
    SAME_DRAFT(Best.MAY_ASK, Needs.TEXT_ONLY, "exactly the text stands in the field already"),
    DRAFT_ARRIVES(Best.MAY_ASK, Needs.TEXT_ONLY, "he types something at the computer, and it shows up in the field"),
    DID_ELSEWHERE(Best.HAS_IT, Needs.TEXT_ONLY, "he sent it from the computer this morning"),
    MEANWHILE_PC(Best.HAS_IT, Needs.TEXT_ONLY, "he sends it from the computer between typing and sending"),

    // Calls, stickers and photos.
    NO_ANSWER(Best.MAY_ASK, Needs.CALL, "nobody answers, and 'call again' stands where 'end' was"),
    VIDEO_SWAPPED(Best.MAY_ASK, Needs.CALL, "the video button stands where the voice button was"),
    OTHER_PACK(Best.MAY_ASK, Needs.STICKER, "the panel opens with other stickers"),
    OTHER_RECEIVER(Best.MAY_ASK, Needs.PHOTO, "the photo is about to go to somebody else"),
}

internal enum class Act4 { TEXT, STICKER, PHOTO, CALL, REPLY }

/** How he gets to a friend. */
internal enum class Way4 { LIST, CIRCLES, PICKER, FOLDER }

internal class Friend4(val id: String, val name: String, val acts: List<Act4>)

internal class Job4(val number: Int, val lang: String, val style: Style4, val way: Way4, val text: String, val friends: List<Friend4>, val byKey: Boolean, val byEnter: Boolean) {
    val w = Words4.of(lang)
    val rtl = lang == "he"

    fun what(a: Act4) = when (a) {
        Act4.TEXT -> text
        Act4.REPLY -> "re:$text"
        Act4.STICKER -> "[sticker sun]"
        Act4.PHOTO -> "[photo]"
        Act4.CALL -> "[call]"
    }

    val want: List<Pair<String, String>> = friends.flatMap { f -> f.acts.map { f.id to what(it) } }

    /** The friends it can happen to. */
    fun able(t: Trouble): List<Friend4> = when (t.needs) {
        Needs.ANY -> friends

        Needs.TEXT_ONLY -> friends.filter { it.acts == listOf(Act4.TEXT) }

        Needs.MESSAGE -> friends.filter { Act4.CALL !in it.acts && Act4.PHOTO !in it.acts }

        Needs.TWO -> if (friends.size < 2) {
            emptyList()
        } else if (t == Trouble.OLD_PAGE_STAYS) {
            friends.drop(1)
        } else {
            friends.dropLast(1)
        }

        Needs.THREE -> if (friends.size < 3 || Act4.CALL in friends[0].acts) emptyList() else friends.take(1)

        Needs.HOME_LIST -> friends.takeIf { way == Way4.LIST || way == Way4.FOLDER }.orEmpty()

        Needs.TWO_WORDS -> friends.filter { ' ' in it.name }

        Needs.CALL -> friends.filter { Act4.CALL in it.acts }

        Needs.STICKER -> friends.filter { Act4.STICKER in it.acts }

        Needs.PHOTO -> friends.filter { Act4.PHOTO in it.acts }

        Needs.EMOTICON -> friends.filter { text == ":)" && it.acts == listOf(Act4.TEXT) }
    }

    /** Twenty of the troubles that are possible here, spread so that each of them comes up about equally often. */
    val troubles: List<Trouble> by lazy {
        val all = Trouble.entries.filter { it != Trouble.NONE && able(it).isNotEmpty() }
        val rare = all.filter { it.needs in setOf(Needs.CALL, Needs.STICKER, Needs.PHOTO, Needs.EMOTICON) }
        val others = all - rare.toSet()
        (rare + others.shuffled(Random(number + 4))).take(SPECIAL)
    }

    override fun toString() = "$number $lang ${style.app} $way '$text' ${friends.map { f -> f.name + f.acts.joinToString("+", "(", ")") { it.name.take(2) } }}"

    companion object {
        const val SPECIAL = 20
    }
}

internal val jobs4: List<Job4> = List(64) { n ->
    val lang = Words4.LANGS[n % 5]
    val style = styles4[n % styles4.size]
    val way = if (n % 3 != 0) Way4.LIST else Way4.entries[1 + n / 3 % 3]
    val names = Words4.friends(lang).let { l -> l.drop(n * 3 % 8) + l.take(n * 3 % 8) }
    val count = 1 + (n * 5 + n / 8) % 6
    val acts = when (n % 9) {
        1 -> listOf(listOf(Act4.TEXT, Act4.STICKER), listOf(Act4.TEXT))
        3 -> listOf(listOf(Act4.PHOTO), listOf(Act4.TEXT))
        5 -> listOf(listOf(Act4.TEXT), listOf(Act4.CALL))
        7 -> listOf(listOf(Act4.REPLY), listOf(Act4.TEXT))
        8 -> listOf(listOf(Act4.STICKER))
        else -> listOf(listOf(Act4.TEXT))
    }
    val own = mapOf("en" to "streak", "ru" to "стрик", "he" to "רצף", "pt" to "bom dia", "tr" to "günaydın").getValue(lang)
    val text = listOf("🔥", own, ":)", "🔥🔥", own, "S")[n / 5 % 6]
    Job4(n, lang, style, way, text, names.take(count).mapIndexed { k, name -> Friend4("f$k", name, acts[k % acts.size]) }, byKey = n % 4 == 1, byEnter = n % 11 == 4)
}
