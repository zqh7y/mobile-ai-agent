package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.run.PostSigns
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Whose
import kotlin.math.abs

/**
 * A group or a shop can be called like a friend. What the app writes beside a name says which of them it is: "5 members", "Business
 * account". Only a line that says nothing else counts, because everything else may come from somebody.
 */
internal object Kinds {
    private val members = WordList(
        "members", "member", "participants", "people", "участник*", "участниц*", "משתתפים", "משתתפות", "חברים", "חברי קבוצה", "учасник*", "учасниц*",
        "mitglied*", "teilnehmer*", "miembros",
        "participantes", "integrantes", "membres", "membre", "üye", "katılımcı", "członk*", "uczestnik*", "membri", "partecipanti", "membros", "leden",
        "deelnemers", "medlemmar", "deltagare",
        "أعضاء", "عضو", "عضوا", "مشارك", "مشاركين", "مشاركا",
        "subscribers", "subscriber", "подписчик*", "מנויים", "підписник*", "abonnenten", "suscriptores", "abonnés", "subskrybent*", "iscritti",
        "inscritos", "abonnees", "مشترك", "مشتركين",
    )
    private val firms = WordList(
        "business account", "business", "official account", "official business account", "verified business", "бизнес аккаунт", "официальный аккаунт",
        "компания", "חשבון עסקי", "עסק", "бізнес акаунт",
        "unternehmenskonto", "geschäftskonto", "unternehmen", "cuenta de empresa", "empresa", "compte professionnel", "entreprise", "işletme hesabı",
        "işletme", "konto firmowe", "firma",
        "account aziendale", "azienda", "conta comercial", "zakelijk account", "bedrijf", "företagskonto", "företag", "حساب تجاري",
    )
    private val beside =
        setOf(
            "online", "group", "and", "в", "сети", "группа", "онлайн", "מחוברים", "קבוצה", "gruppe", "grupo", "groupe", "grup", "grupa", "gruppo",
            "en", "línea", "ligne", "groep", "grupp", "مجموعة", "у", "мережі", "група",
        )
    private val parts = Regex("\\n|\\s*[,;·•|]\\s*")
    private const val LONGEST = 50

    private fun read(line: String?): Whose? {
        val clean = Clean.text(line)
        if (clean.isEmpty() || clean.length > LONGEST) return null
        fun isAll(list: WordList) = list.matches(clean) && Clean.words(list.cut(clean)).none { w -> w.any(Char::isLetter) && w !in beside }
        return if (clean.any(Char::isDigit) && isAll(members) || isCrowd(clean)) {
            Whose.GROUP
        } else if (clean.none(Char::isDigit) && isAll(firms)) {
            Whose.FIRM
        } else {
            null
        }
    }

    /**
     * "1,204 subscribers": a number and one word for those it counts, in any language. A list may have
     * "12 things", so it takes a hundred. How long, how far and what is new says nothing about it.
     */
    private fun isCrowd(clean: String): Boolean =
        crowd.matches(clean) && clean.count(Char::isDigit) > 2 && !Numbers.isAmount(clean) && !Numbers.isNews(clean) && !Numbers.isCounted(clean) &&
            !Numbers.hasTime(clean) &&
            Label(clean).reading.meanings.isEmpty()

    private val crowd = Regex("\\d[\\d.,' ]*\\s?\\p{L}{3,}")

    /** Somewhere in this line, behind the name. */
    fun inLine(raw: String?): Whose? = raw?.split(parts)?.firstNotNullOfOrNull(::read)

    /** Whose page is it? */
    fun ofPage(look: Look): Whose? = above(look).firstNotNullOfOrNull(::inLine)

    /** The lines at the top of the page that say so. */
    fun linesAbove(look: Look): List<String> = above(look).flatMap { it.split(parts) }.filter { read(it) != null }

    private fun above(look: Look): List<String> = look.screen.nodes.let { nodes ->
        nodes.indices.filter { !nodes[it].editable && nodes[it].box.top < look.screen.height * TOP && look.visible(it) && look.rowOf(it) == null }
            .flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }
    }

    /**
     * "Boris: see you" stands in the row of Anna, and Boris is somebody else in this list. So others write there, and it is a group that is called
     * like her. The same goes for "~ Boris: see you" and for "Boris created this group". What she wrote herself may have a colon as well, so the
     * name has to be one from the list.
     */
    fun hasOthers(look: Look, node: Int): Boolean {
        val (list, row) = look.rowOf(node) ?: return false
        val title = look.rowName(row) ?: return false
        val own = Clean.words(Clean.text(look.screen.nodes[title].text))
        val lines = linesBelow(look, row, title)
        if (lines.any { founded.matches(Clean.text(it)) }) return true
        val (sure, perhaps) = lines.mapNotNull(says::find).filterNot { isBy(it, own) }.partition { it.groupValues[1].isNotEmpty() }
        if (sure.isNotEmpty()) return true
        if (perhaps.isEmpty()) return false
        val rows = look.rows(list).filter { it.node != row }
        val names = rows.map { Clean.words(Clean.text(it.name)) }
        return perhaps.any { w -> names.any { isBy(w, it) } } && !tellsWriters(look, rows.map { it.node })
    }

    /**
     * Some apps write in front of every message whose it is, also where only two talk: "Boris: see you" in the row of Boris himself. There it says
     * nothing about groups.
     */
    private fun tellsWriters(look: Look, rows: List<Int>): Boolean {
        val writers = rows.mapNotNull { row ->
            val title = look.rowName(row) ?: return@mapNotNull null
            val found = linesBelow(look, row, title).mapNotNull(says::find)
            found.any { isBy(it, Clean.words(Clean.text(look.screen.nodes[title].text))) } to found.isNotEmpty()
        }
        return writers.any { it.first } || writers.size >= MANY_ROWS && writers.all { it.second }
    }

    private fun linesBelow(look: Look, row: Int, title: Int): List<String> = look.screen.nodes.let { nodes ->
        look.screen.below(row).filter { it != title && look.visible(it) && nodes[it].box.top >= nodes[title].box.bottom }.mapNotNull { nodes[it].text }.toList()
    }

    /** "Anna: see you" is by Anna Levi. */
    private fun isBy(line: MatchResult, name: List<String>): Boolean =
        Clean.words(Clean.text(line.groupValues[2])).let { it.isNotEmpty() && it == name.take(it.size) }

    /** What is kept when he says that others may write there. */
    fun signOfOthers(name: String?): String = "others write: " + Clean.text(name)

    private val says = Regex("^(~\\s?)?([^\\n:]{1,30}):\\s\\S")
    private val founded = WordList(
        "you were added", "added you", "created this group", "created the group", "created group", "вас добавил*", "добавил вас", "добавила вас",
        "создал группу", "создала группу", "создал* эту группу", "הוסיף אותך", "הוסיפה אותך", "צורפת לקבוצה", "יצר את הקבוצה", "יצרה את הקבוצה",
        "вас додано", "створив групу", "створила групу", "hat dich hinzugefügt", "hat die gruppe erstellt", "hat diese gruppe erstellt",
        "te añadió", "creó el grupo", "creó este grupo", "vous a ajouté", "a créé le groupe", "a créé ce groupe", "ti ha aggiunto", "ha creato il gruppo",
        "adicionou você", "criou o grupo", "criou este grupo", "seni ekledi", "grubu oluşturdu", "utworzył grupę", "utworzyła grupę",
        "تمت إضافتك", "أنشأ المجموعة", "أنشأ هذه المجموعة", "أنشأت المجموعة",
    )

    /** Who is in the row or the card around this? */
    fun ofRow(look: Look, node: Int): Whose? = linesOf(look, node).firstNotNullOfOrNull(::read)

    /** The lines there that say so. */
    fun linesOf(look: Look, node: Int): List<String> {
        val s = look.screen
        val box =
            look.rowOf(node)?.second ?: s.upwards(node).takeWhile { s.nodes[it].box.height < s.height / FEW && !s.nodes[it].scrollable }.lastOrNull() ?: node
        // In a list of chats this line is what somebody wrote, and it says when. No list of members does.
        val said = (sequenceOf(box) + s.below(box)).filter(look::visible).flatMap {
            sequenceOf(s.nodes[it].text, s.nodes[it].description)
        }.filterNotNull().toList()
        if (said.any { t -> t.split(parts).any { Numbers.hasTime(Clean.text(it)) } }) return emptyList()
        return said.flatMap { it.split(parts) }.filter { read(it) != null }
    }

    /**
     * The button of a friend stands beside his row and has his name in its own: "Call Anna", and to the left of it "Anna, 5 members". No list
     * says that the two belong together.
     */
    fun linesBeside(look: Look, node: Int): List<String> {
        val nodes = look.screen.nodes
        val own = look.namesOf(node).map(Clean::text)
        val box = nodes[node].box
        return nodes.indices.filter { it != node && look.visible(it) && nodes[it].box.centerY in box.top..box.bottom && !look.screen.isAbove(it, node) }
            .flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }.map { it.split(parts) }
            .filter { all -> all.size > 1 && Clean.text(all[0]).let { n -> n.isNotEmpty() && own.any { it != n && it.endsWith(n) } } }
            .flatten().filter { read(it) != null }
    }

    /** The one kind that these lines speak of. */
    fun ofLines(lines: List<String>): Whose? = lines.firstNotNullOfOrNull(::read)

    /**
     * A word right beside the name in a row or a card: "Shop", "Fan page". It isn't known what it means, only that it is no day, no state and
     * nothing that became of a message, and that most of the others have nothing there. In some lists the last message stands on that line.
     */
    fun badges(look: Look, node: Int, name: String): List<String> {
        val s = look.screen
        val card = s.upwards(node).takeWhile { s.nodes[it].box.height * 2 < s.height && !s.nodes[it].scrollable && !s.nodes[it].role.holdsRows }.lastOrNull()
            ?: node
        fun isHim(i: Int) = Compare.names(s.nodes[i].text, name)
        // "Write Anna" may stand beside her card instead of in it.
        val isInside = around(look, card, isInside = true).any(::isHim)
        val one = if (isInside) card else node
        val inside = around(look, one, isInside)
        if (inside.none(::isHim)) return emptyList()
        val title = inside.filter(::isHim).minBy { abs(s.nodes[it].box.centerY - s.nodes[node].box.centerY) }
        val words = besideTitle(look, inside, title).ifEmpty { return emptyList() }
        val others = s.nodes[one].parent.takeIf { it >= 0 }?.let(s::children)?.toList().orEmpty().filter {
            it != one && look.visible(it) &&
                s.nodes[it].role == s.nodes[one].role
        }.map { o ->
            val all = around(look, o, isInside)
            val first = all.filter { s.nodes[it].text != null }.minByOrNull { s.nodes[it].box.top }
            first != null && besideTitle(look, all, first).isNotEmpty()
        }
        // With nobody else in view it can't be told from a line that everybody has.
        return if (others.count { it } * 2 >= others.size) emptyList() else words
    }

    private fun around(look: Look, i: Int, isInside: Boolean): List<Int> {
        val s = look.screen
        if (isInside) return (sequenceOf(i) + s.below(i)).filter(look::visible).toList()
        return s.nodes.indices.filter { look.visible(it) && s.nodes[it].box.centerY in s.nodes[i].box.top..s.nodes[i].box.bottom }
    }

    private fun besideTitle(look: Look, inside: List<Int>, title: Int): List<String> {
        val s = look.screen
        val line = s.nodes[title].box
        return inside.filter { i ->
            val n = s.nodes[i]
            i != title && !n.editable && n.box.centerY in line.top..line.bottom && n.box.height <= line.height * 2 && !s.isAbove(i, title) &&
                (look.pressable(i) == null || look.pressable(i) == look.pressable(title))
        }.mapNotNull { s.nodes[it].text?.takeIf(String::isNotBlank) }.filter { t ->
            val clean = Clean.text(t)
            // "🌴 On holiday" is what he says about himself.
            t.trim().first().isLetter() && clean.none(Char::isDigit) && Clean.words(clean).size in 1..FEW_WORDS && !Numbers.isNews(clean) &&
                !Numbers.hasTime(clean) && !Persons.isOnlyChanging(t) && !States.isState(t) && PostSigns.read(t) == null &&
                Label(t).reading.let { it.meanings.isEmpty() || it.rest.isNotEmpty() }
        }
    }

    private const val FEW_WORDS = 5

    /** The mail address in the row around this, when there is one. */
    fun addressOf(look: Look, node: Int): String? {
        val row = look.rowOf(node)?.second ?: return null
        return (sequenceOf(row) + look.screen.below(row)).filter(look::visible).mapNotNull {
            look.screen.nodes[it].text
        }.filter(address::matches).toList().singleOrNull()
    }

    private val address = Regex("\\s*[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+\\s*")

    /** With fewer chats than this, all of them may be groups. */
    private const val MANY_ROWS = 3

    private const val TOP = 0.2f
    private const val FEW = 5
}

/** Pages that are lists of people, by what they are called. Nothing else tells a wave from a tick in a list of things to do. */
internal object People {
    private val pages = listOf(
        "chats", "chat", "contacts", "friends", "people", "calls", "messages", "inbox", "family", "followers", "stories", "direct messages", "чаты",
        "контакты", "друзья", "люди", "звонки", "сообщения", "диалоги",
        "истории", "צ'אטים", "צאטים", "אנשי קשר", "חברים", "שיחות", "הודעות", "סיפורים", "чати", "контакти", "друзі", "люди", "дзвінки", "повідомлення",
        "історії", "kontakte", "freunde", "anrufe", "nachrichten",
        "personen", "contactos", "amigos", "llamadas", "mensajes", "conversaciones", "historias", "discussions", "amis", "appels", "messages", "sohbetler",
        "kişiler", "arkadaşlar", "aramalar", "mesajlar",
        "czaty", "kontakty", "znajomi", "połączenia", "wiadomości", "contatti", "amici", "chiamate", "messaggi", "storie", "conversas", "contatos",
        "contactos", "chamadas", "ligações", "mensagens",
        "gesprekken", "contacten", "vrienden", "oproepen", "berichten", "chattar", "kontakter", "vänner", "samtal", "meddelanden", "الدردشات",
        "جهات الاتصال", "الأصدقاء", "المكالمات", "الرسائل", "القصص",
    ).distinct()

    /** A chat in a long list, or somebody on a page that lists people. Whatever he is called, it is no button. */
    fun isRow(look: Look, node: Int): Boolean {
        val (list, row) = look.rowOf(node) ?: return false
        val s = look.screen
        if (!look.isWholeRow(node, row) || s.nodes[list].box.height * FEW < s.height * 2) return false
        val isEntry = (sequenceOf(row) + s.below(row)).any { i ->
            look.visible(i) &&
                listOfNotNull(s.nodes[i].text, s.nodes[i].description).any { t ->
                    t.split(parts).size + s.children(row).size > 1 &&
                        t.split(parts).any { Numbers.hasTime(Clean.text(it)) }
                }
        }
        return isEntry || namesPeople(look)
    }

    /**
     * One of several alike that are each one text, with a name at the front: "Dana, 7€, 10:24". The price is what Dana wrote, when the page
     * lists people, or when the others say when they came and most of them speak of no price. A list of tickets has one in every line.
     */
    fun isEntry(look: Look, node: Int): Boolean {
        val s = look.screen
        val n = s.nodes[node]
        if (!n.clickable || n.editable || n.role == Role.TAB || n.parent < 0 || n.box.width * FEW < s.width * 4) return false
        fun said(i: Int) = (s.nodes[i].text ?: s.nodes[i].description).orEmpty()
        val others = s.children(n.parent).filter { i ->
            i != node &&
                s.nodes[i].let { it.clickable && it.role == n.role && it.box.left == n.box.left && it.box.right == n.box.right } &&
                look.visible(i) &&
                parts.containsMatchIn(said(i))
        }
        if (others.size < FEW - 2 || others.count { Numbers.hasPrice(Clean.text(said(it))) } * 2 > others.size) return false
        fun hasTime(i: Int) = said(i).split(parts).any { Numbers.hasTime(Clean.text(it)) }
        return namesPeople(look) || hasTime(node) && others.count(::hasTime) * 2 > others.size
    }

    private fun namesPeople(look: Look): Boolean = Persons.windowTitles(look).any(::isPage) || Persons.heading(look)?.let(::isPage) == true ||
        look.screen.nodes.indices.any {
            look.screen.nodes[it].role == Role.TAB && look.screen.nodes[it].selected && look.visible(it) &&
                isPage(look.face(it).name.orEmpty())
        }

    private fun isPage(title: String): Boolean = Numbers.without(Clean.text(title)).trim(' ', '(', ')') in pages

    /** The row that opens the chat of [name], in a list of chats. Null when there is none or more than one, and where a press on a row could call. */
    fun chatOf(look: Look, name: String): Int? {
        val s = look.screen
        val wanted = Clean.text(name).ifEmpty { return null }
        if (titles(look).any { Numbers.without(Clean.text(it)).trim(' ', '(', ')') in calls }) return null
        val row = s.nodes.indices.filter { s.nodes[it].role.holdsRows && look.visible(it) }.flatMap { look.rows(it) }
            .filter { it.name != null && Clean.text(it.name) == wanted }.distinctBy { it.node }.singleOrNull()?.node ?: return null
        val button = look.pressable(row)?.takeIf { it == row && s.nodes[it].enabled && isRow(look, it) } ?: return null
        return button.takeIf { Guard.press(look, it) == null && !Danger.isOnce(look, it) && Guard.perhaps(look, it).isEmpty() }
    }

    private fun titles(look: Look): List<String> = Persons.windowTitles(look).toList() + listOfNotNull(Persons.heading(look)) +
        look.screen.nodes.indices.filter { look.screen.nodes[it].role == Role.TAB && look.screen.nodes[it].selected && look.visible(it) }
            .map { look.face(it).name.orEmpty() }

    /** In such a list a row may call at once. In Hebrew one word is used for calls and for chats, and then it isn't pressed either. */
    private val calls = setOf(
        "calls", "recents", "call history", "звонки", "שיחות", "дзвінки", "anrufe", "llamadas", "appels", "aramalar", "połączenia", "chiamate", "chamadas",
        "ligações", "oproepen", "samtal", "المكالمات",
    )

    private val parts = Regex("\\n|[,;]\\s+|\\s+[·•|]\\s+")
    private const val FEW = 5

    fun hashes(hash: WordHash): Set<Long> = pages.mapNotNullTo(HashSet()) { hash.line(it) }

    /** Was this pressed on a page that lists people? The open tab knows best. */
    fun isList(m: Mark, known: Set<Long>): Boolean = m.windowTitle in known || (m.tab?.let { it in known } ?: m.screen.texts.any { it in known })
}
