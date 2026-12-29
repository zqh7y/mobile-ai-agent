package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Whose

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

    /** The mail address in the row around this, when there is one. */
    fun addressOf(look: Look, node: Int): String? {
        val row = look.rowOf(node)?.second ?: return null
        return (sequenceOf(row) + look.screen.below(row)).filter(look::visible).mapNotNull {
            look.screen.nodes[it].text
        }.filter(address::matches).toList().singleOrNull()
    }

    private val address = Regex("\\s*[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+\\s*")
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

    private val parts = Regex("\\n|[,;]\\s+|\\s+[·•|]\\s+")
    private const val FEW = 5

    fun hashes(hash: WordHash): Set<Long> = pages.mapNotNullTo(HashSet()) { hash.line(it) }

    /** Was this pressed on a page that lists people? The open tab knows best. */
    fun isList(m: Mark, known: Set<Long>): Boolean = m.windowTitle in known || (m.tab?.let { it in known } ?: m.screen.texts.any { it in known })
}
