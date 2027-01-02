package com.zqh7y.showonce.model

import kotlinx.serialization.Serializable

@Serializable
enum class Direction { LEFT, RIGHT, ABOVE, BELOW }

/** A text near a button. Only salted hashes of its words are kept, so it can be compared but never read back. */
@Serializable
data class Neighbour(val direction: Direction, val words: List<Long>)

/** One level on the way up the tree: what it is, and the how-manieth of its kind. */
@Serializable
data class PathStep(val role: Role, val number: Int)

/** Several people at once, or a shop: they can be called like a friend. */
@Serializable
enum class Whose { GROUP, FIRM }

/** The row of a list a button was in. */
@Serializable
data class RowMark(
    val name: String?,
    /** First real row is 0. Ads, headers and "new" banners don't count. */
    val position: Int,
    val count: Int,
    /** View id of the list, if it has one. */
    val listId: String? = null,
    /** True when the whole row was pressed, false for a button inside the row. */
    val whole: Boolean = true,
    /** A text in front of the name, like the number of a bus line, as a hash. */
    val lead: Long? = null,
    /** Another row had nearly the same name, "Photo (1)" and "Photo (2)". Then only the exact name counts. */
    val exact: Boolean = false,
    /** Another row had exactly the same name. Then the name alone never says which one it is. */
    val isTwin: Boolean = false,
    /** The headline above the row, as a hash. "Vibrate" below "Calls" isn't "Vibrate" below "Messages". */
    val headline: Long? = null,
    /** Whose row it is, or the page behind it. Null when nothing there said that it is more than one person. */
    val whose: Whose? = null,
    /** The chat behind it didn't show that it is the right one. So the list is looked through before it is opened. */
    val looksFirst: Boolean = false,
    /** The mail address in the row, as a hash. The same name with another address is somebody else. */
    val address: Long? = null,
)

/** A place relative to the window, 0 to 1, plus the edges it sticks to. */
@Serializable
data class Place(val left: Float, val top: Float, val right: Float, val bottom: Float, val sticksTo: Set<Direction> = emptySet()) {
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2
}

/** What the button said after the press: "Go online" became "Go offline". */
@Serializable
data class AfterPress(
    val text: String? = null,
    val description: String? = null,
    val state: String? = null,
    val checked: Boolean? = null,
    val selected: Boolean? = null,
    /** Short words and pictures in it that came with the press, as hashes: "On" below "Desk lamp", or a tick. */
    val came: Set<Long> = emptySet(),
    /** Those that went away with it, like the "Off" from before. */
    val went: Set<Long> = emptySet(),
    /** Lines on the rest of the page that came with the press, as hashes: "On air" at the bottom, when a station was chosen. */
    val cameElsewhere: Set<Long> = emptySet(),
    /** Those that went away with it, like "Paused". */
    val wentElsewhere: Set<Long> = emptySet(),
)

/** The fixed texts and ids of a screen, as hashes. Enough to say "I know this screen", useless to read. */
@Serializable
data class ScreenPrint(val ids: Set<Long> = emptySet(), val texts: Set<Long> = emptySet()) {
    val isEmpty: Boolean get() = ids.isEmpty() && texts.isEmpty()
}

/**
 * What the small net of the app compares: where the button stood, how big it was and what was written around it. Words only as
 * hashes, like everywhere in a [Mark].
 */
@Serializable
data class Sight(
    /** Everything that is written on it. */
    val words: List<Long> = emptyList(),
    /** The lines next to it, the nearest first. */
    val near: List<Long> = emptyList(),
    val left: List<Long> = emptyList(),
    val right: List<Long> = emptyList(),
    val above: List<Long> = emptyList(),
    val below: List<Long> = emptyList(),
    /** What its row is called. */
    val row: List<Long> = emptyList(),
    /** The id of what it lies in. */
    val holder: Long? = null,
    val x: Float,
    val y: Float,
    val fromBottom: Float,
    val width: Float,
    val height: Float,
    val path: List<Int> = emptyList(),
    /** The how-manieth row of its list, and the how-manieth of its kind on the page. */
    val place: Int = -1,
    val order: Int = 0,
    /** So many things could be pressed on the page, and so many of them had the same name. */
    val things: Int = 0,
    val twins: Int = 0,
    /** Can it be pressed, held, checked, written into, used now, and is it chosen? One bit for each. */
    val can: Int = 0,
    /**
     * It has no name. Where the others without one lay in its line or grid, one after the other: how far from the left and how far
     * below it, in thousandths of the page. The net doesn't see this. Null for a button with a name, and in tasks from before.
     */
    val signs: List<Int>? = null,
)

/** Everything the app remembers about one pressed button so that it can find it again. */
@Serializable
data class Mark(
    val packageName: String,
    /** Fingerprint of the certificate the app was signed with. A fake app with the same name has another one. */
    val signer: String? = null,
    val windowTitle: Long? = null,
    val screen: ScreenPrint = ScreenPrint(),
    val role: Role,
    /** False when the app never said that this can be pressed. Then other silent things are candidates too. */
    val pressable: Boolean = true,
    val viewId: String? = null,
    /** Was this id only once on the screen, or at least only once in its row or card? */
    val idIsUnique: Boolean = false,
    val text: String? = null,
    val description: String? = null,
    val hint: String? = null,
    /** The first line of a thing that has several, like "Wi-Fi" with "Off" below it. That is what a person calls it. */
    val title: String? = null,
    /** Words of the other lines that change whom it is about: "for everyone". Never the other lines themselves. */
    val scopes: List<String> = emptyList(),
    /** Several buttons on the page have the same name. These words stand next to this one and tell it apart. Only as a hash. */
    val line: Long? = null,
    /** How many other texts lay between the button and [line]. */
    val lineAway: Int = 0,
    /**
     * So many other things on the page could have been taken for this one if it had been missing. With words like [line] there
     * are none. Otherwise the app has to be surer than usual before it presses.
     */
    val doubles: Int = 0,
    /** How well the best of the [doubles] fits by its name, id and kind alone, 0 to 1. */
    val doublesFit: Float = 0f,
    /** "Room 12" stood next to "Room 14". Usually a number only counts something: "Chats 12" is "Chats 5" tomorrow. */
    val numberIsName: Boolean = false,
    /**
     * Things that differ in nothing but a number, a date or an hour stood next to it: the days of a calendar, the hours of a
     * doctor. Then only the very same text is this button.
     */
    val exact: Boolean = false,
    /** Look-alikes stood on the page. What was written next to this one, numbers and dates too, as a hash. */
    val beside: Long? = null,
    /** How many other texts lay between the button and the name of its row. */
    val away: Int = 0,
    /** The label next to an icon or a switch. Kept readable only when the button has no name of its own. */
    val label: String? = null,
    val labelWords: List<Long> = emptyList(),
    val neighbours: List<Neighbour> = emptyList(),
    val path: List<PathStep> = emptyList(),
    val row: RowMark? = null,
    val place: Place,
    val sight: Sight? = null,
    val after: AfterPress? = null,
    val rtl: Boolean = false,
    /** How many windows of apps lay above this button's window. One more than that is a pop-up. */
    val windowsAbove: Int = 0,
    /** The tab that was open, as a hash. "Add" on the page of alarms isn't "Add" on the page of cities. */
    val tab: Long? = null,
    /** The same for a line of filters above a list: "All", "Work", "Friends". Who isn't in one folder may be in the other. */
    val folder: Long? = null,
    /** What a dialog asked, line by line, as hashes. Empty for whole pages. "OK" means something else under every question. */
    val question: List<Long> = emptyList(),
    /** Learned: the same button carries another text each time, so its text says nothing. */
    val textVaries: Boolean = false,
    /**
     * What the page was called, as a hash, when the app itself had chosen that page: the room, the chat or the account it was left in.
     * Under another name the same button does something else.
     */
    val heading: Long? = null,
    /** For what sends: how many text fields were filled, and not by the show. One more is something the user began to write. */
    val filled: Int? = null,
    /**
     * What stood in the text fields of the page, as hashes: "20" minutes, "New folder". Found there again it is nothing that somebody has
     * begun to write. Passwords and longer numbers, which may be codes, aren't kept.
     */
    val stood: Set<Long> = emptySet(),
    /** For what sends, after something was checked: everything with a check mark, as hashes. */
    val checks: Set<Long>? = null,
    /** For what sends: the names around the fields at the top, as hashes. One more is somebody who is still in "To" from the last time. */
    val chips: Set<Long>? = null,
    /** The account that was signed in, when the page said so, as a hash. */
    val account: Long? = null,
    /**
     * For "OK", "Save", "Send" and the like: what else was chosen on the page, like "AM", as hashes. The first one is from the show.
     * The others are what he said yes to in a run, once for every time.
     */
    val chosen: List<Set<Long>>? = null,
    /** For a row that opened a chat: what the user himself had written there before the show, as hashes. It still stands in the right one. */
    val own: Set<Long>? = null,
    /** For what goes out as soon as it is pressed: what stood there afterwards, like a sticker or "Voice message", as hashes. */
    val came: Set<Long>? = null,
    /** A small button in the corner, and the page that came was one of those before: it led back, whatever it is called. */
    val ledBack: Boolean = false,
) {
    /** How a person would call this button, if it has any name at all. */
    val name: String? get() = title ?: text ?: description ?: label ?: hint ?: row?.name
}
