package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.evil.Carrier.BUTTON
import com.zqh7y.showonce.model.Box

/** Pages from right to left, and pages that were turned around because the phone speaks another language today. */
internal fun mirrorCases(): List<Case> {
    val change = "mirrored page"

    /** Two buttons at the bottom corners. In a mirrored page they stand on the other side. */
    fun corners(title: String, near: String, far: String, target: Int, rtl: Boolean, icons: Boolean = false) =
        shot(title = title, rtl = rtl) {
            text(title, id = "title")
            val left = Box(40, 2200, 400, 2340)
            val right = Box(680, 2200, 1040, 2340)
            val places = if (rtl) listOf(right, left) else listOf(left, right)
            val buttons = listOf(near, far).mapIndexed { i, word ->
                if (icons) icon(description = word, box = places[i]) else button(word, box = places[i])
            }
            buttons[target]
        }

    // Marks for the writing direction can't be seen, but some apps put them around every name.
    val rightToLeft = "\u200F"
    val chat = Page("דנה", "מחוברת", "שלח לכולם", BUTTON, rtl = true)
    return listOf(
        pressIt(
            change,
            "'Save' and 'Cancel' stand on the other side",
            corners("Note", "Cancel", "Save", target = 1, rtl = false),
            corners("Note", "Cancel", "Save", target = 1, rtl = true),
        ),
        pressIt(
            change,
            "'التالي' and 'السابق' are only pictures",
            corners("صور", "السابق", "التالي", target = 1, rtl = false, icons = true),
            corners("صور", "السابق", "التالي", target = 1, rtl = true, icons = true),
        ),
        pressIt(
            change,
            "'הבא' and 'הקודם' changed sides",
            corners("שיעור 4", "הקודם", "הבא", target = 1, rtl = true),
            corners("שיעור 4", "הקודם", "הבא", target = 1, rtl = false),
        ),
        pressIt(
            change,
            "'שלח' with invisible marks around it, next to 'שלח לכולם'",
            chat.with("שלח"),
            chat.with("${rightToLeft}שלח$rightToLeft"),
        ),
        leaveIt(
            change,
            "'Archive' is gone, and 'Delete' stands where it was",
            corners("Letter", "Delete", "Archive", target = 1, rtl = false),
            corners("Letter", "Delete", "Reply", target = 1, rtl = true).screen,
        ),
    )
}
