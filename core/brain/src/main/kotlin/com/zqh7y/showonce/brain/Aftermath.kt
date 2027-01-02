package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.run.PostSign
import com.zqh7y.showonce.brain.run.PostSigns
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.WindowKind
import kotlin.math.abs

/** Did the press do what it did during the show? */
enum class After {
    /** Yes, or as much as can be known. */
    FINE,

    /** Not yet. Look again soon. */
    WAIT,

    /** Nothing happened, at least not yet. */
    NOTHING,

    /** The page itself says that it didn't work. */
    FAILED,
}

/** Compares the screen before and after a press. */
class Aftermath(private val hash: WordHash, private val patience: Long = 2_500) {
    /** [node] is what was pressed on the [before] screen, [since] the time since the press. */
    fun check(step: Step, before: Look, node: Int?, now: Look, since: Long): After {
        if (step.once && saysItFailed(before, now)) return After.FAILED
        val target = node?.let { Target(before, it) }
        val done = when (step.kind) {
            StepKind.OPEN_APP -> now.screen.packageName == step.values.appPackage

            StepKind.HOME, StepKind.BACK -> isNewPage(before, now) || now.signature != before.signature

            StepKind.SWIPE, StepKind.PRESS_PLACE ->
                if (step.once) pressed(step, before, null, now, since) else now.signature != before.signature || since >= SHORT * 2

            StepKind.TYPE ->
                target != null &&
                    listOfNotNull(twin(now, target), movedField(now, target.node)).any { sameText(now.screen.nodes[it].text, step.values.text) }

            StepKind.SET_SWITCH -> switched(step, before, node, now)

            StepKind.YOUR_TURN -> true

            else -> pressed(step, before, target, now, since)
        }
        return when {
            done -> After.FINE
            since < patience -> After.WAIT
            else -> After.NOTHING
        }
    }

    /**
     * The user had his finger on the page between these two looks. Could he have sent it himself? Rather one question too
     * many than one message.
     */
    fun mayBeSent(before: Look, now: Look): Boolean {
        if (before.signature == now.signature) return false
        val fields = written(before)
        // As long as the text stands in its field, it didn't go out.
        return fields.isEmpty() || fields.any { f -> twin(now, Target(before, f))?.let { now.screen.nodes[it].text } != before.screen.nodes[f].text }
    }

    /** The step leads to another page, and that one is here now. */
    fun isThere(step: Step, before: Look, now: Look): Boolean {
        val page = step.expected.screen ?: return false
        if (!step.expected.newScreen || !isNewPage(before, now)) return false
        val here = now.print(hash)
        val hits = page.ids.count { it in here.ids } + page.texts.count { it in here.texts }
        return hits * 5 >= (page.ids.size + page.texts.size) * 4 && hits > 0
    }

    /** Fields with something in them. The address of the site stands in the bar all the time. */
    private fun written(l: Look): List<Int> = l.screen.nodes.indices.filter { i ->
        l.screen.nodes[i].let { n -> n.editable && !n.text.isNullOrBlank() && n.text != n.hint } && !SentText.isAddressBar(l, i)
    }

    private fun switched(step: Step, before: Look, node: Int?, now: Look): Boolean {
        if (isNewPage(before, now)) return true
        val old = node?.let { before.stateHolder(it) }?.let { Target(before, it) } ?: return now.signature != before.signature
        val twin = named(now, old.node) ?: twin(now, old) ?: return now.signature != before.signature
        return now.screen.nodes[twin].checked == (step.values.switchOn ?: !old.node.checked)
    }

    /** What is done often moves below the rest, and the box of something else takes its place. A name that only one box has stays with it. */
    private fun named(now: Look, old: Node): Int? {
        val name = Clean.text(old.description ?: old.text).ifEmpty { return null }
        return now.screen.nodes.indices.singleOrNull { i ->
            val n = now.screen.nodes[i]
            now.visible(i) && n.role == old.role && n.checkable == old.checkable && Clean.text(n.description ?: n.text) == name
        }
    }

    private fun pressed(step: Step, before: Look, target: Target?, now: Look, since: Long): Boolean {
        val changed = now.signature != before.signature
        val e = step.expected
        if (step.once) return changed && wentOut(before, target, now) || !e.anyChange && !e.newScreen && since >= patience && isNobodys(step, before)
        if (e.newScreen) {
            return isNewPage(before, now) || changed && isNextChat(before, now) ||
                since >= SHORT && target != null && isHisAlready(before, target.at, now) || changed && target != null && isElsewhere(before, target, now, since)
        }
        val after = step.mark?.after
        if (after != null && target != null) {
            val twin = twin(now, target) ?: return changed
            val face = now.face(twin)
            val was = before.face(target.at)

            // What it said all the time is no news.
            fun isNew(old: Label, now: Label, wanted: String?): Boolean = wanted != null && Label(wanted).let {
                Compare.texts(now, it) <= TextMatch.COUNTER && Compare.texts(old, it) > TextMatch.COUNTER
            }
            val saysNew = isNew(was.textLabel, face.textLabel, after.text) || isNew(was.descriptionLabel, face.descriptionLabel, after.description) ||
                after.selected != null && now.screen.nodes[twin].selected == after.selected ||
                after.came.isNotEmpty() && now.signs(twin, hash).let { s -> s.containsAll(after.came) && after.went.none { it in s } } ||
                after.checked != null && now.stateHolder(twin)?.let { now.screen.nodes[it].checked } == after.checked
            // A switch that is as it was didn't hear the press, or it was the other way round all the time. Something else on the page is no proof.
            val stays = after.checked != null && before.stateHolder(target.at)?.let { before.screen.nodes[it].checked }
                .let { it != null && it != after.checked && it == now.stateHolder(twin)?.let { k -> now.screen.nodes[k].checked } }
            return saysNew || changed && !stays && since >= SHORT * 2
        }
        // Nothing visible happened during the show, so nothing has to happen now.
        if (!e.anyChange) return since >= SHORT
        return (changed || saysSomethingElse(before, target, now)) && since >= SHORT / 2
    }

    /**
     * "Apply", and nothing that goes to anybody. In the show nothing was to be seen after it, so there is nothing to ask about either.
     * With a text in a field he has to say so once.
     */
    private fun isNobodys(step: Step, before: Look): Boolean =
        step.person == null && step.group == null && !Persons.isChat(before) && (step.expected.silent || written(before).isEmpty())

    /** Above the keyboard the field stands somewhere else, and many apps give it no name. Then it is the only one on the page to write into. */
    private fun movedField(now: Look, old: Node): Int? = SentText.field(now, old)
        ?: now.screen.nodes.indices.singleOrNull { i ->
            // It asks for the same as before, and no other one does.
            old.hint != null && now.screen.nodes[i].let { n -> n.editable && !n.password && n.hint == old.hint } && now.visible(i)
        }
        ?: now.screen.nodes.indices.singleOrNull {
            now.screen.nodes[it].let { n -> n.editable && !n.password } && now.visible(it) && !SentText.isSearch(now, it)
        }

    /** "Add" became "Remove", but the button is half behind the edge of its list, and nobody else on the page changed. */
    private fun saysSomethingElse(before: Look, target: Target?, now: Look): Boolean {
        val twin = target?.let { twin(now, it) } ?: return false
        return before.face(target.at).let { it.text to it.description } != now.face(twin).let { it.text to it.description }
    }

    /**
     * The page looks nearly like the old one, but the press did something: the button is gone with its sheet, or at last
     * other words stand there. Whoever presses "Next" again then, leaves out a page.
     */
    private fun isElsewhere(before: Look, target: Target, now: Look, since: Long): Boolean {
        if (twin(now, target) == null) return true
        val a = before.print(hash)
        val b = now.print(hash)
        return since >= patience && (a.texts != b.texts || a.ids != b.ids)
    }

    /** Sent for sure: the page is another one, the text left the field, or the button is gone. "Anna is typing" is no proof. */
    private fun wentOut(before: Look, target: Target?, now: Look): Boolean {
        if (isNewPage(before, now)) return true
        val fields = written(before)
        if (fields.isNotEmpty()) {
            return fields.any { f ->
                val n = twin(now, Target(before, f))?.let { now.screen.nodes[it] }
                n == null || n.text.isNullOrBlank() || n.text == n.hint
            }
        }
        val old = target?.node ?: return true
        val twin = twin(now, target)?.let { now.screen.nodes[it] } ?: return true
        return !twin.enabled || twin.text != old.text || twin.description != old.description || twin.checked != old.checked || twin.selected != old.selected ||
            now.screen.nodes.size != before.screen.nodes.size
    }

    /** "Not sent", "No connection. Try again": new on the page, and no part of the message itself. */
    private fun saysItFailed(before: Look, now: Look): Boolean {
        val isChat = Persons.isChat(now)
        val known = before.screen.nodes.mapTo(HashSet()) { Clean.text(it.text) }
        return now.screen.nodes.indices.any { i ->
            val words = Clean.text(now.screen.nodes[i].text)
            words.isNotEmpty() && words.length <= SHORT_TEXT && words !in known && now.visible(i) &&
                (failed.matches(words) || words.any(Char::isLetter) && PostSigns.read(words) == PostSign.LOST) &&
                // "Sorry, we couldn't answer, please try again later" is what a shop writes. What the app says about a message is nothing but that.
                (!isChat || now.rowOf(i) == null || PostSigns.read(words) == PostSign.LOST)
        }
    }

    /** What was pressed, and whose it is. */
    private class Target(look: Look, val at: Int) {
        val node: Node = look.screen.nodes[at]
        val owner: Look.Card? = look.owner(at)
    }

    /** The same thing on the later screen. Null when it is gone. */
    private fun twin(now: Look, old: Target): Int? {
        val n = old.node
        val alike = now.screen.nodes.indices.filter { now.visible(it) && now.screen.nodes[it].role == n.role && now.screen.nodes[it].viewId == n.viewId }
        fun nearest(all: List<Int>) = all.minByOrNull { i ->
            now.screen.nodes[i].box.let { abs(it.centerX - n.box.centerX) + abs(it.centerY - n.box.centerY) }
        }
        // Lists like to sort themselves again right after a press. Then the button of somebody else stands at the old place.
        if (old.owner != null) return nearest(alike.filter { now.isOwnedBy(it, old.owner) })
        return if (n.viewId != null) nearest(alike) else nearest(alike.filter { now.screen.nodes[it].box.intersect(n.box) != null })
    }

    fun isNewPage(before: Look, now: Look): Boolean {
        if (before.screen.packageName != now.screen.packageName || before.screen.title != now.screen.title) return true
        if (windows(before) != windows(now)) return true
        val a = before.print(hash)
        val b = now.print(hash)
        val all = a.ids.size + a.texts.size + b.ids.size + b.texts.size
        val same = 2 * (a.ids.count { it in b.ids } + a.texts.count { it in b.texts })
        return all > 0 && same * 3 < all * 2
    }

    /** His chat was open beside the list all the time, so the press on his row changes nothing. */
    private fun isHisAlready(before: Look, node: Int, now: Look): Boolean {
        if (Persons.beside(now) == null || !Persons.isChat(now)) return false
        val name = before.rowOf(node)?.second?.let(before::rowName)?.let { before.screen.nodes[it].text } ?: return false
        return Persons.heading(now)?.let { Clean.text(it) == Clean.text(name) } == true
    }

    /** Beside the list only the chat changes, and two chats look much alike. But another name stands above it now. */
    private fun isNextChat(before: Look, now: Look): Boolean {
        if (Persons.beside(now) == null || !Persons.isChat(before) || !Persons.isChat(now)) return false
        val name = Persons.heading(now)
        return name != null && Persons.heading(before).let { it != null && Clean.text(it) != Clean.text(name) }
    }

    private fun windows(l: Look): Int = l.screen.windows.count { it.kind == WindowKind.APP }

    private fun sameText(now: String?, wanted: String?): Boolean {
        if (now == wanted) return true
        // Fields like to add spaces, dashes or a country code to what was typed.
        val a = now.orEmpty().filter(Char::isLetterOrDigit).lowercase()
        val b = wanted.orEmpty().filter(Char::isLetterOrDigit).lowercase()
        return a == b && (a.isNotEmpty() || now?.trim() == wanted?.trim())
    }

    internal companion object {
        private const val SHORT = 300L

        /** Longer texts are messages and news, not signs. */
        private const val SHORT_TEXT = 90

        /** Does this line, which stands at nothing and goes away again, say that something went wrong? */
        fun saysNo(line: String): Boolean = Clean.text(line).let { it.length <= SHORT_TEXT && failed.matches(it) } || PostSigns.read(line) == PostSign.LOST

        private val failed = WordList(
            "not sent", "wasn't sent", "not delivered", "couldn't send", "could not send", "can't send", "cannot send", "unable to send", "failed", "failure",
            "no connection", "no internet", "no network", "you're offline", "you are offline", "connection lost", "try again", "went wrong", "error",
            "не отправлен*", "не доставлен*", "не удалось", "нет соединения", "нет подключения", "нет интернета", "нет сети", "нет связи", "вы не в сети",
            "ошибка", "попробуйте еще раз", "попробуйте снова", "повторите попытку", "повторить попытку", "что то пошло не так",
            "לא נשלח", "לא נשלחה", "לא נשלחו", "נכשל", "נכשלה", "אין חיבור", "אין אינטרנט", "אין קליטה", "שגיאה", "נסה שוב", "נסו שוב", "משהו השתבש",
            "не надіслано", "не вдалося", "немає з'єднання", "немає інтернету", "помилка", "спробуйте ще раз", "щось пішло не так",
            "no enviado", "no se pudo", "no se ha podido", "sin conexión", "inténtalo de nuevo", "algo salió mal",
            "non envoyé", "échec", "pas de connexion", "erreur", "réessayer", "réessayez",
            "nicht gesendet", "fehlgeschlagen", "keine verbindung", "kein internet", "fehler", "erneut versuchen",
            "gönderilemedi", "başarısız", "bağlantı yok", "internet yok", "hata", "tekrar dene",
            "non inviato", "nessuna connessione", "errore", "riprova",
            "nie wysłano", "nie udało się", "brak połączenia", "brak internetu", "błąd", "spróbuj ponownie",
        )
    }
}
