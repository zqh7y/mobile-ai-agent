package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.StepKind

/** Pictures without a text, and marks that say very little (7.3, point 6). */
internal fun iconCases(): List<Case> = byId() + byLabel() + byDescription() + nameless() + likesUnderPhotos()

/** A bar at the bottom with pictures. Each has an id or a description or nothing. */
private fun bar(
    title: String,
    line: String,
    icons: List<String?>,
    target: Int,
    ids: Boolean = false,
    rtl: Boolean = false,
): Shot = shot(title = title, rtl = rtl) {
    text(title, id = "title")
    text(line, id = "line")
    val buttons = icons.mapIndexed { i, name ->
        val place = if (rtl) icons.lastIndex - i else i
        val box = Box(60 + place * 240, 2100, 240 + place * 240, 2280)
        if (ids) icon(id = name, box = box) else icon(description = name, box = box)
    }
    buttons[target]
}

/** The pictures have no names, but their ids tell them apart. */
private fun byId(): List<Case> {
    val shown = bar("Chat", "Mia", listOf("camera", "microphone", "gallery", "location"), target = 0, ids = true)
    return listOf(
        pressIt(
            "icons in another order",
            "the microphone stands where the camera was",
            shown,
            bar("Chat", "Mia", listOf("microphone", "location", "camera", "gallery"), target = 2, ids = true),
        ),
        leaveIt(
            "icon is gone",
            "no camera today, the microphone moved up",
            shown,
            bar("Chat", "Mia", listOf("microphone", "gallery", "location"), target = 0, ids = true).screen,
        ),
    )
}

/** The pictures have no names and no ids, but a word stands under or next to each of them. */
private fun byLabel(): List<Case> {
    fun under(title: String, vararg labels: String, target: Int = 0) = shot(title = title) {
        text(title)
        val icons = labels.mapIndexed { i, label ->
            val left = 60 + i * 330
            val icon = icon(box = Box(left + 60, 1800, left + 240, 1980))
            text(label, box = Box(left, 1990, left + 300, 2050))
            icon
        }
        icons[target]
    }

    fun beside(title: String, vararg labels: String, target: Int = 0) = shot(title = title) {
        text(title)
        val icons = labels.mapIndexed { i, label ->
            val top = 500 + i * 200
            val icon = icon(box = Box(60, top, 200, top + 140))
            text(label, box = Box(240, top + 40, 800, top + 100))
            icon
        }
        icons[target]
    }

    val attach = under("Attach", "Camera", "Gallery", "File")
    val rooms = beside("Свет", "Кухня", "Спальня", "Коридор", target = 1)
    return listOf(
        pressIt(
            "icon with a label",
            "'Gallery' stands where 'Camera' was",
            attach,
            under("Attach", "Gallery", "File", "Camera", target = 2),
        ),
        leaveIt(
            "icon with a label",
            "no 'Camera' today, 'Gallery' has its place",
            attach,
            under("Attach", "Gallery", "File", "Contact").screen,
        ),
        pressIt(
            "icon with a label",
            "«Спальня» теперь первая",
            rooms,
            beside("Свет", "Спальня", "Коридор", "Кухня", target = 0),
        ),
        leaveIt(
            "icon with a label",
            "«Спальни» нет, на её месте «Ванная»",
            rooms,
            beside("Свет", "Кухня", "Ванная", "Коридор").screen,
        ),
    )
}

private fun byDescription(): List<Case> = listOf(
    pressIt(
        "icons in another order",
        "'More options' stands where 'Search' was",
        bar("Photos", "214 photos", listOf("Search", "More options", "Share"), target = 0),
        bar("Photos", "214 photos", listOf("More options", "Share", "Search"), target = 2),
    ),
    leaveIt(
        "icon is gone",
        "'Settings' stands where 'Search' was",
        bar("Photos", "214 photos", listOf("Search", "Share"), target = 0),
        bar("Photos", "214 photos", listOf("Settings", "Share"), target = 0).screen,
    ),
    leaveIt(
        "icon is gone",
        "«Видеозвонок» вместо «Позвонить»",
        bar("Маша", "в сети", listOf("Позвонить", "Поиск"), target = 0),
        bar("Маша", "в сети", listOf("Видеозвонок", "Поиск"), target = 0).screen,
    ),
    pressIt(
        "icons in another order",
        "'צלם' and 'הקלט' changed places",
        bar("שיחה", "דנה", listOf("צלם", "הקלט", "שתף"), target = 0, rtl = true),
        bar("שיחה", "דנה", listOf("הקלט", "צלם", "שתף"), target = 1, rtl = true),
    ),
)

/** No text, no description, no id: only the place is left. That's enough when nothing else changed. */
private fun nameless(): List<Case> {
    fun page(title: String, lines: List<String>, vararg boxes: Box, target: Int = 0) = shot(title = title) {
        text(title, id = "title")
        lines.forEachIndexed { i, line -> text(line, id = "line_$i") }
        val icons = boxes.map { icon(box = it) }
        icons[target]
    }

    val corner = Box(860, 2100, 1040, 2280)
    val higher = Box(860, 1500, 1040, 1680)
    val drawing = listOf("Layers", "Brushes", "Colors", "Size", "Grid", "Rulers")
    val other = listOf("Pages", "Print", "Paper", "Margins", "Zoom", "Copies")
    val change = "icon without a name"
    val shown = page("Drawing", drawing, corner)
    return listOf(
        pressIt(change, "same page, same place", shown, page("Drawing", drawing, corner)),
        leaveIt(change, "a quarter of the screen higher", shown, page("Drawing", drawing, higher).screen),
        leaveIt(change, "same place on another page", shown, page("Printer", other, corner).screen),
        leaveIt(
            change,
            "it was the only one, now there are two and neither stands there",
            shown,
            page("Drawing", drawing, Box(300, 2100, 480, 2280), Box(580, 2100, 760, 2280)).screen,
        ),
    )
}

/** Every photo has the same heart under it. The name above says whose photo it is. */
private fun likesUnderPhotos(): List<Case> {
    fun feed(vararg people: String, target: Int = 0) = shot(title = "Photos") {
        text("Photos", id = "title")
        val hearts = ArrayList<Int>()
        list(id = "feed") {
            people.forEach { name ->
                group(id = "photo") {
                    text(name, id = "author")
                    icon(id = "picture", clickable = false)
                    hearts += icon(description = "Like", id = "like")
                }
            }
        }
        hearts[target]
    }

    val change = "same icon under every photo"
    return listOf(
        pressIt(
            change,
            "Ben's photo stands where Anna's was",
            feed("Anna", "Ben", "Mia"),
            feed("Ben", "Leo", "Anna", target = 2),
            kind = StepKind.PICK_IN_LIST,
        ),
        leaveIt(
            change,
            "no photo of Anna today",
            feed("Anna", "Ben", "Mia"),
            feed("Ben", "Leo", "Mia").screen,
            kind = StepKind.PICK_IN_LIST,
        ),
    )
}
