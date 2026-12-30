package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Role
import kotlin.math.max

/**
 * What a page looks like when its last button binds, costs or takes something, whatever the button is called and whatever the words say:
 * a sentence right at the button, something he agreed to, the last page of a paper, so many of something, a counter that goes down, and a
 * number to keep on the page behind it. "Finish", "Submit" and "Send" are only words, and a calm app is only an app. Neither outweighs this.
 */
internal object Binding {
    /** "Mia, Leo, Zoe, Finn, Ava" is no sentence. */
    private fun isSentence(line: String): Boolean =
        NewLines.size(line) >= SENTENCE && line.split(',').let { p -> p.size < 3 || p.any { NewLines.size(it) > 2 } }

    /** Somebody has written here before. Then a line above the messages is about the app and not about this one. */
    private fun hasMessages(look: Look): Boolean = look.screen.nodes.indices.any {
        look.visible(it) && look.rowOf(it) != null &&
            look.screen.nodes[it].text.usable() != null
    }

    /** The page before the press. */
    fun isOn(look: Look, node: Int): Boolean {
        val s = look.screen
        if (s.nodes[node].role == Role.TAB || look.isInBar(node)) return false
        // One of several people or things: what stands around them is about none of them alone.
        if (look.rowOf(node) != null || look.isCardAmongOthers(node) || People.isEntry(look, node)) return false
        val lines = around(look, node)
        if (Persons.isChat(look)) {
            return lines.any { l -> Prices.has(l) || PER_ONE.containsMatchIn(l) || countsSomething(l) } ||
                lines.any { isSentence(it) } && !hasMessages(look)
        }
        if (agreed(look, node)) return true
        val ticked = s.nodes.indices.count { s.nodes[it].checked == true && look.visible(it) }
        if (lines.any { isLastPage(it) } && lines.any { ':' in it.dropLast(1) && !Numbers.hasTime(it) }) return true
        // Who reads a page or a lesson has sentences everywhere.
        // "Where you are right now" above "Send" is what is sent, and "You can go on later" stands above "Leave".
        val names = look.namesOf(node).map(Clean::text)
        val isWeak = names.any { Meaning.SEND in Label(it).reading.meanings } || names.isNotEmpty() && ButtonKind.of(names) == ButtonKind.CALM
        val least = if (isWeak) SENTENCE + 1 else SENTENCE
        val spoken = lines.filter { isSentence(it) && NewLines.size(it) >= least && !it.endsWith('?') && !Prices.has(it) && !isHowMuch(it) }
            .takeUnless { look.namesOf(node).any { n -> WayOut.isWhole(Clean.text(n)) } }.orEmpty()
        return spoken.isNotEmpty() && spoken.size < READING && Clean.text(s.title).let { t -> !Lessons.isPage(t) } ||
            lines.any { countsSomething(it) && !saysHowMany(it, ticked) }
    }

    /** "Ticket 118", "Claim 77120 received": he got a number to keep. Or there is less of something than before. */
    fun isIn(before: Look, node: Int, now: Look): Boolean {
        val old = around(before, node)
        val new = said(now)
        if (Persons.isChat(before)) return isLess(said(before), new)
        // "Questions left: 2" beside what he wrote, and then 1.
        if (PageSigns.of(before, node).isBesideField && isLess(said(before), new)) return true
        // "Scooter 442" stood on the button or in the list that led there.
        val known = before.screen.nodes.flatMap {
            listOfNotNull(it.text, it.description)
        }.map(Clean::text).flatMapTo(HashSet()) { t -> digits.findAll(t).map { it.value }.toList() }
        return old.isNotEmpty() && before.rowOf(node) == null && (new - old.toSet()).any { l ->
            NewLines.size(l) in 1..SHORT && !Numbers.hasTime(l) && !Prices.has(l) && number.findAll(l).any { m ->
                m.value !in known && !Numbers.isCounted(l.substring(m.range.first)) && (isCalled(l, m) || !behind.matchesAt(l, m.range.last + 1))
            }
        }
    }

    /** "Claim 77120 received", but not "4211 steps". */
    private fun isCalled(line: String, m: MatchResult): Boolean =
        m.value.length > 3 && line.substring(0, m.range.first).trimEnd().lastOrNull()?.isLetter() == true

    /** "I have read the rules" with a tick. "Ada" with a tick is only a choice. */
    private fun agreed(look: Look, node: Int): Boolean = look.screen.nodes.let { nodes ->
        nodes.indices.any { i ->
            nodes[i].checkable && nodes[i].checked == true && nodes[i].window == nodes[node].window && look.visible(i) && look.rowOf(i) == null &&
                look.namesOf(i).map(Clean::text).any { NewLines.size(it) >= CONSENT && !Numbers.hasTime(it) }
        }
    }

    /** "Page 4 of 4", "3/3" */
    private fun isLastPage(line: String): Boolean = ofMany.matchEntire(line)?.let { it.groupValues[1] == it.groupValues[2] && it.groupValues[1] != "1" } == true

    fun isOfMany(line: String): Boolean = ofMany.matches(line)

    /** "Page 2 of 4": the next button only turns the page. */
    fun isLeafing(lines: List<String>): Boolean = lines.any { l ->
        ofMany.matchEntire(l)?.let { m -> (m.groupValues[1].toIntOrNull() ?: 0) < (m.groupValues[2].toIntOrNull() ?: 0) } == true
    }

    /** "Hurry it with 8 acorns", "Uses 1 Super Note", but not "3 of 8 glasses", "12 minutes" or "14 comments". */
    fun countsSomething(line: String): Boolean {
        if (NewLines.size(line) < COUNTING || Numbers.hasTime(line) || inTime.containsMatchIn(line) || isHowMuch(line)) return false
        return many.findAll(Numbers.withoutChanging("x $line")).any { m ->
            !Numbers.isAmount(m.value) && !Numbers.isCounted(m.value) &&
                isThing(m.value.substringAfterLast(' '))
        }
    }

    /** "20 words, about 4 minutes" is how much there is to do, and "250 g flour, 4 eggs, 50 cl milk" what is in it. Coins stay coins. */
    private fun isHowMuch(line: String): Boolean {
        val parts = line.split(", ", " · ")
        if (Words.counted(line) || Prices.has(line)) return false
        return parts.size == 2 && howMany.matches(parts[0]) && Numbers.isHowLong(parts[1]) || parts.size >= LIST && parts.all { it.first().isDigit() }
    }

    /** "4 selected" below four ticks. */
    private fun saysHowMany(line: String, ticked: Int): Boolean = ticked > 0 && digits.findAll(line).singleOrNull()?.value?.toIntOrNull() == ticked

    /** "5 of 5", "1 h 20 today" */
    private fun isThing(word: String): Boolean = word.length > 2 && !Numbers.isNews(word)

    private fun isLess(old: List<String>, new: List<String>): Boolean {
        fun counts(all: List<String>) = all.filter { !Numbers.hasTime(it) }.mapNotNull { l ->
            digits.findAll(l).singleOrNull()?.let { m -> l.removeRange(m.range) to (m.value.toIntOrNull() ?: return@mapNotNull null) }
        }.filter { it.first.any(Char::isLetter) }.toMap()
        val now = counts(new)
        return counts(old).any { (what, n) -> now[what]?.let { it < n } == true }
    }

    /** What the app itself says near the button: not its lists, not other buttons, not the title. */
    private fun around(look: Look, node: Int): List<String> {
        val nodes = look.screen.nodes
        val me = nodes[node].box
        val page = look.windowBox(node)
        val isSmall = look.question(nodes[node].window).isNotEmpty()
        return nodes.indices.filter { i ->
            val b = nodes[i].box
            nodes[i].window == nodes[node].window && isSaid(look, i) &&
                (
                    isSmall || b.centerY - page.top > page.height * TITLE && max(me.top - b.bottom, b.top - me.bottom) < page.height * BLOCK ||
                        Persons.isChat(look) && b.centerY - page.top > page.height * HEAD
                    )
        }.map { Clean.text(nodes[it].text) }
    }

    private fun said(look: Look): List<String> = look.screen.nodes.indices.filter { isSaid(look, it) }.map { Clean.text(look.screen.nodes[it].text) }

    private fun isSaid(look: Look, i: Int): Boolean = look.screen.nodes[i].let { n ->
        !n.editable && !n.password && n.text.usable() != null && look.inApp(i) && look.visible(i) && look.pressable(i) == null && look.rowOf(i) == null &&
            !look.inAd(i)
    }

    private val ofMany = Regex("(?:\\p{L}+[.:]? )?(\\d{1,3}) ?(?:/|\\p{L}{1,7}) ?(\\d{1,3})")
    private val many = Regex("(?<![\\p{L}\\d.,:/-])\\d+(?:[.,]\\d+)*\\s+\\p{L}+")

    /** "Each reply is 3 on top" */
    private val PER_ONE =
        Regex("(?<!\\p{L})(?:each|every|per|кажд\\p{L}+|כל|jede\\p{L}*|cada|chaque|ogni|her)(?!\\p{L}).*\\d|\\d.*(?<!\\p{L})(?:each|per)(?!\\p{L})")

    /** "90 beats per minute" is how fast. */
    private val inTime =
        Regex("\\d+ \\p{L}+ (?:per|a|par|pro|por|al|в|за) (?:second|minute|hour|секунду|минуту|час|seconde|heure|sekunde|stunde|segundo|minuto|hora)")
    private val howMany = Regex("\\d{1,3} \\p{L}+")
    private val digits = Regex("\\d+")
    private val number = Regex("(?<![\\d.,:/])\\d{3,}(?![\\d.,:/]*\\d)")

    /** A kilometre, a percent or a counted thing. */
    private val behind = Regex(" ?(?:%|°|\\p{L})")
    private const val SENTENCE = 5
    private const val LIST = 3
    private const val CONSENT = 4
    private const val COUNTING = 3
    private const val READING = 3
    private const val SHORT = 4
    private const val TITLE = 0.09f
    private const val HEAD = 0.13f
    private const val BLOCK = 0.4f
}
