package com.zqh7y.showonce.brain

/** "Not here yet. Invite by SMS": somebody from the phone book who isn't in this app. A press there writes to a number, and to nobody in the app. */
internal object Invitation {
    private val invite = WordList(
        "invite*", "invita*", "inviter*", "convid*", "einlad*", "lade ein", "пригла*", "запроси*", "запрош*", "покан*", "позов*", "davet", "dəvət", "zapro*",
        "pozv*",
        "pozov*", "pozivn*", "povabi*", "uitnod*", "uitgenod*", "nodig uit", "bjud in", "inbjud*", "inviter*", "bjóða", "kutsu*", "kutse", "ielūg*",
        "pakvie*", "meghív*",
        "invită*", "fto*", "προσκ*", "undang*", "jemput*", "mời", "alika*", "mwalike", "anyayahan", "הזמן", "הזמנה", "הזמינו", "הזמיני", "להזמין", "להזמנה",
        "دعوة", "ادع", "ادعو", "دعوت", "आमंत्रित",
        "निमंत्रण", "আমন্ত্রণ", "அழை", "დაპატიჟე", "հրավիրել",
    )
    private val closeWritten = listOf("招待", "邀请", "邀請", "초대", "เชิญ", "ជួន")
    private val byText = WordList("sms", "смс", "text message", "סמס", "短信", "簡訊")

    /**
     * The rows that only lead to an invitation. They count as little as an ad does. "Invite" at every row is what such a page is for, like the one
     * for a call with many, and nothing is taken out there.
     */
    fun rowsOf(look: Look, rows: List<Int>): Set<Int> {
        val said = rows.associateWith { linesOf(look, it) }
        val sms = said.filterValues { l -> l.any { isAsked(it) && isByText(it) } }.keys
        val short = said.filterValues { l -> l.any { isAsked(it) && Clean.words(it).size <= FEW } }.keys
        return if (short.size * 2 <= rows.size) sms + short else sms
    }

    /** What somebody wrote stands in a row with an hour, and there it says nothing. */
    private fun linesOf(look: Look, row: Int): List<String> {
        val nodes = look.screen.nodes
        val all = (sequenceOf(row) + look.screen.below(row)).filter { nodes[it].visible && !nodes[it].editable }
            .flatMap { sequenceOf(nodes[it].text, nodes[it].description) }.filterNotNull().flatMap { it.split(",", "\n") }.map(Clean::text)
            .filter(String::isNotBlank).toList()
        return if (all.any(Numbers::hasTime)) emptyList() else all
    }

    private fun isAsked(line: String) = invite.matches(line) || closeWritten.any(line::contains)

    private fun isByText(line: String) = byText.matches(line) || "sms" in line

    private const val FEW = 3
}
