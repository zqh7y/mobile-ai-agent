package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen

/**
 * Behind a small window some apps lay something over the whole page that closes the window when it is pressed: "Dismiss". They name it last, like the
 * thing on top, but what is named before it is the window itself, and that is in front.
 */
internal object Veil {
    fun isOne(s: Screen, i: Int): Boolean {
        val n = s.nodes[i]
        if (!n.clickable || n.longClickable || n.editable || n.role != Role.GROUP || !n.text.isNullOrBlank() || s.children(i).isNotEmpty()) return false
        val page = s.windows.getOrNull(n.window)?.box
        val isWhole = n.box.width * 20L >= (page?.width ?: s.width) * 19L && n.box.height * 20L >= (page?.height ?: s.height) * 17L
        if (!isWhole) return false
        val words = Clean.words(Clean.text(n.description.orEmpty()))
        return words.size in 1..LONGEST && closes.lengthAt(words, 0) > 0
    }

    private const val LONGEST = 3

    private val closes = WordList(
        "dismiss", "close", "close sheet", "scrim", "закрыть", "סגירה", "סגור", "סגירת", "schließen", "cerrar", "fermer", "chiudi", "ignora", "fechar",
        "dispensar",
        "zamknij", "kapat", "sluiten", "stäng", "luk", "lukk", "sulje", "закрити", "إغلاق", "رفض", "閉じる", "关闭", "關閉", "닫기", "zavřít", "bezárás", "închideți",
        "κλείσιμο", "tutup", "đóng", "ปิด", "बंद करें", "खारिज करें", "descartar", "ignorer", "afvis", "avvis", "verwerfen",
    )
}
