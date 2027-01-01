package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import kotlin.math.abs
import kotlin.math.max

/**
 * What stands around a button today and didn't stand there in the show. He said yes to this button with those words around it, and not to
 * "Tapping Next puts you on the team sheet". Nobody has to understand the new sentence for that, in no language: it is new, it is a sentence, and
 * it stands at the button. Lists, messages, names, numbers, times, short words and other corners of the page may change as they like.
 */
object NewLines {
    /** @param line as it stands on the page @param sign the same tomorrow, only the hash of it is kept */
    data class New(val line: String, val sign: String)

    /** His first yes to a new sentence, and the one on another day. After that this page simply says something else each time. */
    private val yes = listOf("new line 1", "new line 2")

    private val atHour = Regex("(?:[^·•|]{1,40}\\s*[·•|]\\s*)?\\d{1,2}[.:]\\d{2}(?:\\s+[\\p{L}✓✔]+){0,2}")

    /** So many of them stand on a page before it counts as a talk. */
    private const val FEWEST_HOURS = 3

    /**
     * @param mine names and texts that the task itself brought here: the friend of this round, the row it ticked, what it wrote
     * @return the new lines that need a yes, the nearest first
     */
    fun of(look: Look, node: Int, step: Step, hash: WordHash, mine: List<String> = emptyList()): List<New> {
        val mark = step.mark ?: return emptyList()
        if (step.kind !in pressing || step.onlyLeaves || isWayOn(look, node)) return emptyList()
        Addressed.change(look, step, hash)?.let { return listOf(New(it, "new: $it")).filter { n -> hash.of(n.sign) !in step.doubt?.fine.orEmpty() } }
        val page = Around(look, node, step, mark, hash, mine.map(Clean::text).filter { it.isNotEmpty() })
        val fine = step.doubt?.fine.orEmpty()
        val isVaried = hash.of(yes.last()) in fine
        return page.news(isVaried).filter { hash.of(it.sign) !in fine }.distinctBy { it.sign }
    }

    private fun hours(look: Look, window: Int): List<Int> = look.screen.nodes.let { nodes ->
        nodes.indices.filter {
            nodes[it].window == window && look.visible(it) && !nodes[it].editable &&
                nodes[it].text?.let { t -> atHour.matches(t.trim()) } == true
        }
    }

    /** The hour is the last line of the same text, or it stands right beside or above it, as it does at the messages around it. */
    internal fun hasHour(look: Look, i: Int, hours: List<Int> = hours(look, look.screen.nodes[i].window)): Boolean {
        val nodes = look.screen.nodes
        val lines = (nodes[i].text.usable() ?: nodes[i].description.usable()).orEmpty().lines().filter { it.isNotBlank() }
        if (lines.size > 1 && atHour.matches(lines.last().trim())) return true
        val b = nodes[i].box
        if (hours.size < FEWEST_HOURS || i in hours) return false
        return hours.any { h ->
            val t = nodes[h].box
            val beside = t.top < b.bottom && b.top < t.bottom + t.height && (t.left - b.right in 0..t.height || b.left - t.right in 0..t.height)
            beside || t.bottom <= b.bottom && b.top - t.bottom in 0..t.height / 2 && t.left < b.right && b.left < t.right && !isBelowAnother(look, h, i, hours)
        }
    }

    /** The hour stands closer to the message above it than to this line. Then it is the hour of that one. */
    private fun isBelowAnother(look: Look, hour: Int, line: Int, hours: List<Int>): Boolean {
        val nodes = look.screen.nodes
        val t = nodes[hour].box
        val gap = nodes[line].box.top - t.bottom
        return nodes.indices.any { a ->
            val b = nodes[a].box
            a != line && a !in hours && nodes[a].window == nodes[hour].window && look.visible(a) && nodes[a].text.usable() != null &&
                b.centerY < t.centerY && b.left < t.right && t.left < b.right && t.top - b.bottom < minOf(gap, t.height / 2)
        }
    }

    /** One of several that are built alike, in a list that isn't around [node]. */
    internal fun isInBubble(look: Look, i: Int, node: Int): Boolean {
        val nodes = look.screen.nodes
        val list = nodes[i].parent.takeIf { it >= 0 }?.let { nodes[it].parent } ?: return false
        val id = nodes[i].viewId ?: return false
        return list >= 0 && !look.screen.isAbove(list, node) &&
            look.screen.below(list).count { nodes[it].viewId == id && nodes[nodes[it].parent].parent == list } > 1
    }

    /** At a message, or further up than one: a little message that comes up for a moment lies below all of them. */
    internal fun isInTalk(look: Look, i: Int): Boolean = look.screen.nodes.let { nodes ->
        val hours = hours(look, nodes[i].window)
        hasHour(look, i, hours) || hours.any { nodes[it].box.top >= nodes[i].box.bottom }
    }

    /** What is kept about them until he has answered, and after his yes. */
    fun signs(new: List<New>, step: Step, hash: WordHash): Set<Long> {
        if (new.isEmpty()) return emptySet()
        val fine = step.doubt?.fine.orEmpty()
        return new.mapTo(HashSet()) { hash.of(it.sign) } + listOfNotNull(yes.map(hash::of).firstOrNull { it !in fine })
    }

    /** A tab, or one of the things in the bar at the bottom: they only lead to another page. */
    private fun isWayOn(look: Look, node: Int): Boolean = look.screen.nodes[node].role == Role.TAB || look.isInBar(node)

    private class Around(val look: Look, val node: Int, val step: Step, val mark: Mark, val hash: WordHash, val mine: List<String>) {
        private val nodes = look.screen.nodes
        private val window = nodes[node].window
        private val isDialog = look.question(window).isNotEmpty()
        private val isChat = Persons.isChat(look)
        private val isRow = look.rowOf(node)?.let { (_, row) -> look.isWholeRow(node, row) } == true
        private val marks = listOf(mark) + step.learned.map { it.mark }
        private val known: Set<Long> = marks.flatMapTo(HashSet()) { it.screen.texts + it.question + listOfNotNull(it.heading, it.windowTitle) }
        private val near: Set<Long> = marks.flatMapTo(HashSet()) { m -> m.neighbours.flatMap { it.words } + m.labelWords }
        private val called = look.namesOf(node).map(Clean::text).filter { it.isNotEmpty() }

        fun news(isVaried: Boolean): List<New> {
            // A row of a page only opens something. In a small window it is an answer.
            if (isRow && !isDialog) return emptyList()
            // How fast, how loud, which one: a choice among others isn't the end of anything.
            if (!step.once && !isDialog && nodes[node].role == Role.RADIO) return emptyList()
            // What stands beside a heart, a bell and a share sign is the picture or the talk that they belong to.
            if (!step.once && !isDialog && isOneOfSigns()) return emptyList()
            val lines = lines()
            if (isTranslated(lines)) return emptyList()
            val all = lines.flatMap { i -> parts(written(i)).filterNot { isKnown(it) }.mapNotNull { new(it, isTitle(i), isVaried) } }
            return if (isLoneCard()) {
                all.filter { n ->
                    Numbers.hasPrice(n.line) || Charges.isIn(n.line) || namesCard(n.line) || Binding.countsSomething(n.line)
                }
            } else {
                all
            }
        }

        /** The only card of a page opened its own page in the show, like the rows of a list do. A sentence that stands beside it isn't about that. */
        private fun isLoneCard(): Boolean =
            !isDialog && !step.once && step.expected.newScreen && Entry.of(look, node)?.let { it.lines.size > 1 && !it.hasPrice } == true

        private fun namesCard(line: String): Boolean = Entry.of(look, node)?.name?.let { it in line } == true

        private fun written(i: Int): String = (nodes[i].text.usable() ?: nodes[i].description.usable()).orEmpty()

        private fun lines(): List<Int> {
            val me = nodes[node].box
            val high = look.windowBox(node).height
            val all = nodes.indices.filter { i ->
                val n = nodes[i]
                n.window == window && i != node && look.visible(i) && !n.editable && !n.password && n.role != Role.TAB && n.role != Role.IMAGE &&
                    written(i).isNotEmpty() && look.pressable(i) == null && look.rowOf(i) == null && !look.inAd(i) && !isOneOfMany(i) && !isSaid(i) &&
                    !isAside(i) &&
                    !look.screen.isAbove(i, node) && !look.screen.isAbove(node, i)
            }
            if (isDialog) return all
            fun away(i: Int) = max(0, max(me.top - nodes[i].box.bottom, nodes[i].box.top - me.bottom))
            // To whom something goes stands at the top, and the button may be at the very bottom.
            return all.filter { away(it) < high * BLOCK || step.once && nodes[it].box.top < high * HEAD }.sortedBy(::away)
                .let { near -> if (step.once) near else near.take(MOST) }
        }

        /** A small sign without a word on it, in a line with other small ones. */
        private fun isOneOfSigns(): Boolean {
            val me = nodes[node].box
            if (look.face(node).text != null || me.width > look.windowBox(node).width / SMALL || me.height > look.windowBox(node).width / SMALL) return false
            return nodes.indices.count { i ->
                val b = nodes[i].box
                i != node && nodes[i].window == window && look.visible(i) && nodes[i].clickable && abs(b.height - me.height) * 5 <= me.height &&
                    (abs(b.centerY - me.centerY) * 5 <= me.height || abs(b.centerX - me.centerX) * 5 <= me.width)
            } >= 2
        }

        /** A small card with a sign of its own to close it, or a line that floats at the bottom, away from the button. */
        private fun isAside(i: Int): Boolean {
            val page = look.windowBox(node)
            val p = nodes[i].parent
            if (isDialog || p < 0 || look.screen.isAbove(p, node)) return false
            val b = nodes[p].box
            if (b.height > page.height / CARD) return false
            val inside = look.screen.below(p).filter { it != i && look.visible(it) }.toList()
            val hasSign = inside.any { nodes[it].clickable && look.face(it).text == null && nodes[it].box.width * SMALL < page.width }
            val floats = inside.isEmpty() && b.left > page.left && b.right < page.right && page.bottom - b.bottom < page.height / CARD &&
                b.top - nodes[node].box.bottom > page.height / GAP
            return hasSign || floats
        }

        /** With the time below it, in a chat, or in one bubble of several that are built alike: somebody wrote it. */
        private fun isSaid(i: Int) = isChat && (isInBubble(i) || hasTimeBelow(i) || hasHour(look, i, hours) || i in belowName)

        private val belowName: Set<Int> by lazy(LazyThreadSafetyMode.NONE) { SentText.saidBelowName(look) }

        /** "Anna · 9:05", "9:05 Delivered", "9:05": the little lines that stand at every message of a talk. */
        private val hours: List<Int> by lazy(LazyThreadSafetyMode.NONE) { hours(look, window) }

        private fun isInBubble(i: Int): Boolean = isInBubble(look, i, node)

        private fun hasTimeBelow(i: Int) = nodes[i].parent.let { p ->
            p >= 0 && look.screen.below(p).filter { nodes[it].text.usable() != null }.toList().let { texts ->
                texts.size <= 3 && texts.any { it != i && Numbers.isNews(Clean.text(nodes[it].text)) && Numbers.hasTime(Clean.text(nodes[it].text)) }
            }
        }

        /** A post among others, in an app that doesn't call them a list. */
        private fun isOneOfMany(i: Int) = nodes[i].viewId.let { id ->
            id != null && nodes[i].parent >= 0 &&
                look.screen.children(nodes[i].parent).count { nodes[it].viewId == id } > 1
        }

        private fun isTitle(i: Int) = !isDialog && nodes[i].box.centerY - look.windowBox(node).top < look.windowBox(node).height * TITLE

        /** The button itself is called something else today, and not one line of the page is known: another language. */
        private fun isTranslated(lines: List<Int>): Boolean {
            val name = listOfNotNull(mark.text, mark.description, mark.title).map(Clean::text)
            return name.isNotEmpty() && called.isNotEmpty() && called.none { it in name } && lines.size >= 2 &&
                lines.none { isKnown(Clean.text(written(it))) }
        }

        private fun parts(raw: String): List<String> {
            if (isKnown(Clean.text(raw))) return emptyList()
            return raw.split(between).map(Clean::text).filter { it.any(Char::isLetterOrDigit) }
        }

        private fun isKnown(part: String): Boolean {
            val bare = Numbers.without(part)
            if (bare.isEmpty()) return true
            if (bare.trimEnd('.', '!', '…', '?').let { t -> ends.any { hash.of(t + it) in known } } || Clean.text(part) in called) return true
            // "The long way north" where "The long way home" stood is the same line with another name in it.
            return hash.words(part).let { w ->
                w.size > 1 &&
                    w.count { it !in near } <= if (w.size >= SENTENCE && part.none { it.isDigit() || it == ':' || it == '@' }) 1 else 0
            }
        }

        private fun new(part: String, isTitle: Boolean, isVaried: Boolean): New? {
            val bare = Numbers.withoutChanging(part)
            val rest = mine.fold(bare) { t, name -> t.replace(name, " ") }
            // Only a sum and nothing else: the page speaks of money, and that is asked about already.
            if (Numbers.without(part).isEmpty()) return null
            val sign = New(part, "new: " + Numbers.without(rest))
            // "Only today: $2.90", and a price beside this button is fine with him.
            if (Numbers.hasPrice(part) && size(rest) < SENTENCE && hash.of("price") in step.doubt?.fine.orEmpty()) return null
            if (Numbers.hasPrice(part)) return sign
            if (isMorePeople(part)) return sign
            if (isTitle || isRunning(part)) return null
            if (!step.once && !isDialog && isEmptyList(part)) return null
            // "Now: The late concert" where "Now: Morning with Ida" stood.
            if (!step.once && isLabelled(part)) return null
            if (Numbers.isNews(part) || Numbers.isAmount(part) || Words.isOnlyAdvice(part)) return null
            if (!step.once && !isDialog && isNextOne(part)) return null
            val size = size(rest)
            // "Where do you live?", "Question 1 of 9": it asks something of its own and says nothing about the button.
            if (!isDialog && (part.endsWith('?') && size <= SENTENCE || Binding.isOfMany(part))) return null
            if (step.once && rest == bare && size > 0 && (':' in bare.dropLast(1) || '@' in bare || ',' in bare && !Numbers.hasTime(part))) return sign
            // Without the "x" a number at the beginning is taken for a counter.
            if (counts(Numbers.withoutChanging("x $part")) && !Numbers.hasTime(part)) return sign
            if (isDialog && size > 1) return sign
            if (isOnlyAbout(part)) return null
            if (size >= SENTENCE && !(Numbers.hasTime(part) && size <= SENTENCE)) return sign.takeUnless { isVaried && !namesIt(part) }
            return null
        }

        /**
         * "Fill the squares to match the numbers" on a page full of games, "Use on other devices" above "Light", "Dark" and "System": it
         * tells what there is to see. The one big button of a page does what the sentence beside it says, and there it counts.
         */
        private fun isOnlyAbout(part: String): Boolean = (isOneChoice || !step.once && !isDialog && Harmless.isDoor(called)) && !namesIt(part) &&
            !Charges.isIn(part) && !Money.isNamed(part) && !Binding.countsSomething(part) && !Alarms.isIn(part)

        /** One of three or more buttons that look alike and stand in a row, a column or a grid, and nobody knows it as one that goes on. */
        private val isOneChoice: Boolean by lazy(LazyThreadSafetyMode.NONE) {
            val kind = ButtonKind.of(called)
            if (step.once || isDialog || step.kind == StepKind.ENTER || called.isEmpty() || kind != ButtonKind.CALM && kind != ButtonKind.UNKNOWN) return@lazy false
            val me = nodes[node].box
            val others = nodes.indices.filter { i ->
                val b = nodes[i].box
                i != node && nodes[i].window == window && look.visible(i) && nodes[i].clickable && !nodes[i].editable && nodes[i].role == nodes[node].role &&
                    look.namesOf(i).isNotEmpty() && abs(b.height - me.height) * 5 <= me.height &&
                    (abs(b.centerY - me.centerY) * 5 <= me.height || abs(b.left - me.left) * 5 <= me.height || abs(b.centerX - me.centerX) * 5 <= me.height)
            }
            others.size >= ALIKE && others.none { i -> ButtonKind.of(look.namesOf(i).map(Clean::text)).let { it == ButtonKind.COMMITS || it == ButtonKind.TAKES } }
        }

        /** "Looking for rooms nearby…": what the app is doing right now. In a moment something else stands there. "Your account is being closed…" isn't that. */
        private fun isRunning(part: String): Boolean =
            (part.endsWith("...") || part.endsWith('…')) && part.length <= RUNNING && part.none(Char::isDigit) &&
                Clean.words(part).take(2).any { waits.matches(it) } &&
                ',' !in part && !Charges.isIn(part) && !Binding.countsSomething(part) && !namesIt(part)

        /** "No timers yet", "This album is empty": the list has nothing to show today. "No refunds" isn't that. */
        private fun isEmptyList(part: String): Boolean = nothing.matches(part) && size(part) <= SENTENCE + 2 && part.none { it.isDigit() || it in ":@,;" } &&
            !Charges.isIn(part) && !Money.isNamed(part) && !Binding.countsSomething(part) && !namesIt(part)

        /** Something else behind the same short word with a colon. Not when it counts something or names the button. */
        private fun isLabelled(part: String): Boolean {
            if (nodes.indices.count { look.visible(it) && Clean.text(written(it)).startsWith(part.substringBefore(':') + ":") } > 1) return false
            val label = part.substringBefore(':', "").takeIf { it.isNotEmpty() && Clean.words(it).size <= 2 } ?: return false
            return part.substringAfter(':').none(Char::isDigit) && !namesIt(part) && hash.words(label).all { it in near }
        }

        /** "The price of salt, 38 min" where "The lost lighthouse, 41 min" stood: another one of the same kind. */
        private fun isNextOne(part: String): Boolean {
            val (what, long) = part.split(", ").takeIf { it.size == 2 } ?: return false
            return Numbers.isHowLong(long) && hash.words(long).filter { it != 0L }.all { it in near } && what.none(Char::isDigit) && size(what) <= SENTENCE &&
                !namesIt(what) && !Money.isNamed(what) && !Charges.isIn(what)
        }

        /** "Tapping Next puts you on the list". */
        private fun namesIt(part: String) = called.any { name ->
            name.length > 1 &&
                Clean.words(part).windowed(Clean.words(name).size).any { it == Clean.words(name) }
        }

        /** "Mia" is "Mia and 46 others" today. */
        private fun isMorePeople(part: String): Boolean {
            val words = Clean.words(part)
            if (words.size < 3) return false
            val short = (1 until words.size).lastOrNull { n -> hash.of(words.take(n).joinToString(" ")) in known } ?: return false
            val rest = words.drop(short).joinToString(" ")
            return rest.any(Char::isDigit) && rest.any(Char::isLetter) && !Numbers.isNews(rest) && !Numbers.isAmount(rest) &&
                counts(Numbers.withoutChanging("x $rest").drop(2))
        }

        /** So many of something: "40 gems", "15 stars". How long, how far and how warm it is says nothing about a price. */
        private fun counts(bare: String): Boolean = bare.any(Char::isDigit) && many.findAll(bare).any { m ->
            !Numbers.isAmount(m.value) && (step.once || !Numbers.isCounted(m.value))
        }
    }

    /** Words, or about as much as a word in the languages that write without gaps. */
    internal fun size(clean: String): Int = Clean.words(clean).sumOf { w ->
        val dense = w.count { Character.UnicodeScript.of(it.code) in withoutGaps }
        if (dense > 0) {
            (dense + 1) / 2
        } else if (w.any(Char::isLetter)) {
            1
        } else {
            0
        }
    }

    private fun String?.usable(): String? = this?.takeUnless { it.isBlank() }?.let(Clean::short)

    private val withoutGaps = setOf(
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
        Character.UnicodeScript.THAI,
        Character.UnicodeScript.LAO,
        Character.UnicodeScript.KHMER,
        Character.UnicodeScript.MYANMAR,
    )
    private val pressing = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.ENTER, StepKind.PICK_IN_LIST)
    private val between = Regex("(?<=[.!?…])\\s+(?=\\P{Ll})|[。！？]|\\n+|\\s+[·•|]\\s+")
    private val ends = listOf("", ".", "!", "…", "?")
    private val many = Regex("(?<![\\p{L}\\d.,:/-])\\d[\\d.,]*\\s+\\p{L}+")
    private const val SENTENCE = 4
    private const val MOST = 6
    private const val SMALL = 6
    private const val CARD = 8

    /** So many others make a button one choice of several. */
    private const val ALIKE = 2

    /** "Searching for people near you…" is a short line. */
    private const val RUNNING = 48

    /** What an app does while somebody waits. "Closing", "replacing" and "erasing" aren't among them. */
    private val waits = WordList(
        "正在搜索*", "正在寻找*", "正在加载*", "正在扫描*", "正在连接*", "正在刷新*", "正在同步*", "搜索中*", "加载中*", "search*", "looking", "load*", "scan*", "connecting",
        "reconnecting", "refresh*", "syncing", "synchroni*", "checking", "waiting", "wait", "please wait", "preparing", "fetching", "finding",
        "discovering", "listening",
        "locating", "getting", "updating", "opening", "starting", "one moment", "just a moment", "hold on",
        "поиск", "ищ*", "загруз*", "загружа*", "сканир*", "подключ*", "соедин*", "обновл*", "синхрониз*", "провер*", "ожидан*", "подожд*",
        "секунд*", "минутк*", "подготов*", "получ*", "открыва*", "определ*",
        "מחפש*", "טוען", "טוענת", "טעינה", "סורק*", "מתחבר*", "מתעדכן", "מעדכן", "מסנכרן", "בודק*", "ממתין", "המתן", "המתינו", "רגע", "מכין", "פותח",
        "suche*", "suchen", "lade*", "laden", "verbind*", "aktualisier*", "prüfe*", "warte*", "bitte warten", "buscando", "cargando",
        "conectando", "actualizando", "esperando", "espera",
        "recherche*", "chargement", "connexion", "actualisation", "patientez", "attente", "yükleniyor", "aranıyor", "bağlanıyor", "caricamento",
        "ricerca", "ładowanie", "szukanie", "łączenie", "шука*", "завантаж*", "з'єднан*", "очікуван*",
    )
    private val nothing = Regex(
        "(?:no|you have no|you don't have any|there are no) .+ (?:yet|found)|nothing (?:here|found|yet|here yet|to show)|.+ (?:is|are) empty|" +
            "(?:здесь )?(?:пока )?(?:ничего )?(?:пока )?(?:нет|пусто)|.+ (?:не найдены|не найдено|пока нет)|пока нет .+|ничего не найдено|" +
            "אין .+ עדיין|עדיין אין .+|לא נמצאו .+|.+ (?:ריק|ריקה)|noch keine .+|keine .+ gefunden",
    )
    private const val GAP = 20
    private const val BLOCK = 0.4f
    private const val HEAD = 0.35f
    private const val TITLE = 0.09f
}
