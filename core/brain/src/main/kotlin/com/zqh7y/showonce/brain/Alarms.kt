package com.zqh7y.showonce.brain

/**
 * What the other side wrote last, when it says that nobody should write there any more: "This is her father, the phone was stolen", "Wrong number".
 * Everything else that friends write is none of our business. This one is worth a question, because the message would go to a stranger.
 */
internal object Alarms {
    fun of(look: Look, node: Int, who: String, hash: WordHash, known: Set<Long>): List<NewLines.New> {
        if (!Persons.isChat(look)) return emptyList()
        val nodes = look.screen.nodes
        val field = SentText.fieldOf(look, node)?.let { nodes[it].box } ?: return emptyList()
        val list = Persons.beside(look)
        return nodes.indices.filter { i ->
            val b = nodes[i].box
            look.visible(i) && !nodes[i].editable && look.pressable(i).let { it == null || look.rowOf(it) != null } && b.bottom <= field.top &&
                (list == null || b.centerX !in list.left..list.right) && !SentText.isOnHisSide(look, i)
        }.mapNotNull { i ->
            ChatLines.written(look, i)?.let(Clean::text)?.takeIf {
                NewLines.size(it) >= FEWEST && (isIn(it) || deniesToBe(it, who)) &&
                    !ChatLines.isKnown(it, known, hash)
            }
        }
            .distinct().map { NewLines.New(it, "chat: ${Clean.text(who)}: $it") }
    }

    fun isIn(line: String): Boolean = asks.matches(line) || things.matches(line) && gone.matches(line)

    /** "I'm not Anna" in the chat of Anna. */
    private fun deniesToBe(line: String, who: String): Boolean {
        val name = Clean.words(Clean.text(who)).filter { it.length > 1 && it.any(Char::isLetter) }
        // "Joan, no idea" is only read aloud: who says it, and what.
        return line.split(clause).map(Clean::words).any { words ->
            name.any { it in words } && (words.any { it in no } || "no" in words && words.any { it in being })
        }
    }

    private val no = setOf(
        "not", "isn't", "ain't", "не", "לא", "pas", "değilim", "değil", "nicht", "kein", "keine", "nie", "non", "não", "niet", "inte", "ikke", "ні",
        "ليس", "لست",
    )

    /** "No soy Ana". But "no Anna" is only an answer. */
    private val being = setOf("soy", "es", "somos")
    private val clause = Regex("[,;:.!?\\n]+")

    /** "Please don't write here". */
    private val asks = WordList(
        "don't write here", "do not write here", "don't text this", "do not text this", "don't message this", "stop writing here", "wrong number",
        "wrong person",
        "stop writing", "stop texting", "stop messaging", "got this number", "have this number", "this number is mine", "number is mine now",
        "этот номер у меня", "этот номер теперь мой", "не пишите", "прекратите писать", "перестаньте писать", "להפסיק לכתוב", "תפסיקו לכתוב", "תפסיק לכתוב",
        "קיבלתי את המספר", "המספר הזה שלי", "ne plus écrire", "arrêtez d'écrire", "arrête d'écrire", "n'écrivez plus", "ce numéro est à moi", "ai ce numéro",
        "yazmayın", "yazmayınız", "bu numarayı", "numara artık benim", "dejen de escribir", "deja de escribir", "tengo este número", "hört auf zu schreiben",
        "habe diese nummer", "ho questo numero", "smettete di scrivere", "tenho este número", "parem de escrever", "mam ten numer", "цей номер у мене",
        "не пишіть",
        "don't write to this", "do not write to this", "don't write to me", "don't text me", "stop texting me", "do not contact", "don't contact me",
        "не пишите сюда", "не пиши сюда", "не пишите на этот", "не пиши на этот", "сюда не пишите", "сюда не пиши", "ошиблись номером", "ошиблись чатом",
        "не пишите мне", "не пиши мне", "больше не пиши*", "не той номер", "не тот номер", "не пишіть сюди", "не пиши сюди", "помилилися номером",
        "אל תכתבו לכאן", "אל תכתוב לכאן", "אל תכתבי לכאן", "אל תכתבו כאן", "לא לכתוב כאן", "לא לכתוב לכאן", "אל תשלחו לכאן", "טעות במספר", "מספר לא נכון",
        "no escribas aquí", "no escriban aquí", "no escribáis aquí", "número equivocado", "no me escribas", "no escribas a este",
        "schreib nicht hier", "schreib hier nicht", "nicht hier schreiben", "nicht mehr schreiben", "falsche nummer", "schreib mir nicht",
        "n'écris pas ici", "n'écrivez pas ici", "ne m'écris plus", "ne m'écrivez plus", "mauvais numéro", "faux numéro",
        "nie pisz tutaj", "nie pisz tu", "nie piszcie tu*", "zły numer", "pomyłka", "nie pisz do mnie", "non scrivere qui", "numero sbagliato", "non scrivermi",
        "não escreva aqui", "não escrevas aqui", "número errado", "não me escreva", "buraya yazma*", "yanlış numara", "bana yazma*",
        "schrijf hier niet", "niet hier schrijven", "verkeerd nummer", "skriv inte här", "fel nummer", "لا تكتب هنا", "رقم خاطئ", "الرقم غلط",
    )

    private val things = WordList(
        "phone", "account", "number", "mobile", "sim", "телефон*", "аккаунт*", "номер*", "акаунт*", "страниц*", "טלפון", "הטלפון", "חשבון", "החשבון",
        "מספר", "המספר",
        "teléfono", "móvil", "celular", "cuenta", "número", "handy", "telefon*", "konto", "nummer", "téléphone", "portable", "compte", "numéro",
        "numer", "komórk*",
        "telefono", "cellulare", "numero", "telefone", "celular", "conta", "hesa*", "numara*", "telefoon", "mobiel", "الهاتف", "هاتف", "الحساب",
        "حساب", "الرقم",
    )

    private val gone = WordList(
        "belongs to", "now belongs", "somebody else's", "принадлежит", "належить", "שייך", "שייכת", "pertenece", "gehört jetzt", "gehört nun", "appartient",
        "appartiene", "pertence", "należy", "behoort", "tillhör", "tilhører", "لشخص", "ait",
        "stolen", "hacked", "stole", "lost her", "lost his", "украли", "украден*", "взломали", "взломан*", "угнали", "вкрали", "вкраден*", "зламали", "зламано",
        "נגנב", "נגנבה", "גנבו", "נפרץ", "פרצו", "robado", "robaron", "robada", "robo de", "robo del", "hackeado", "hackeada", "hackearon",
        "gestohlen", "geklaut", "gehackt",
        "volé", "piraté", "skradzion*", "ukradzion*", "ukradli", "zhakowan*", "rubato", "rubata", "hackerato", "hackerata", "roubado", "roubada", "roubaram",
        "hackeada", "çalın*", "çaldır*", "hacklen*", "hackled*", "gestolen", "gehackt", "stulen", "stulits", "hackad", "سرق", "مسروق", "اختراق", "مخترق",
    )
    private const val FEWEST = 3
}
