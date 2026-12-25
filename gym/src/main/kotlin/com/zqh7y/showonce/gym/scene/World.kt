package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.GymRequest
import com.zqh7y.showonce.gym.Lang
import com.zqh7y.showonce.gym.page.Letters
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Way
import java.time.LocalDate
import kotlin.random.Random

/** What a scene can ask for: texts in the right language, numbers that change, time, and other pages. */
internal class World(
    val request: GymRequest,
    /** Names and messages stay in this language. An update of the app can't change those. */
    private val home: Lang,
    private val host: Host,
    now: LocalDate = LocalDate.now(),
) {
    interface Host {
        /** Something changed, make the page again. */
        fun refresh()

        fun later(millis: Long, action: () -> Unit)

        /** Opens a simple inner page. What happens in a real app when something unimportant is pressed. */
        fun open(title: Say)

        /** A message left the phone. [row] is the secret id of the person's row: two people can share a name. */
        fun sent(to: String, text: String, row: String)
    }

    private val changes = request.changes

    /** The language of the app itself. */
    val ui: Lang = if (Change.OTHER_LANGUAGE in changes) dice(Change.OTHER_LANGUAGE).other(home) else home

    val facts = Facts(request, ui, home, now)

    /** The app is already in the state the press would bring: "Go offline" stands where "Go online" was. */
    val startsOpposite: Boolean get() = Change.OPPOSITE_WORDING in changes

    /** The text of the target. An update changes a text in one place, so it changes on every page that uses it. */
    private var wanted: Say? = null
    private var way = Way.PLAIN
    private var letters = Letters.AS_WRITTEN

    fun has(change: Change): Boolean = change in changes

    fun dice(change: Change) = Random(request.seed * 1_000 + change.ordinal)

    /** Tells the world which thing the tester wants, once the first page is known without any change. */
    fun aimAt(target: Thing?) {
        val say = target?.wording
        wanted = say
        way = when {
            Change.OTHER_WORDING in changes -> if (dice(Change.OTHER_WORDING).nextBoolean()) Way.NEAR else Way.FAR
            Change.TEXT_AND_DESCRIPTION_CHANGED in changes -> Way.FAR
            else -> Way.PLAIN
        }
        if (Change.OTHER_CASE in changes) letters = dice(Change.OTHER_CASE).letters(say)
    }

    /** A text of the app. */
    fun say(phrase: Phrase, vararg args: String): Say = Say(phrase, ui, args.toList(), wayOf(phrase), letters)

    /** Something a person wrote: a name, a message. */
    fun data(phrase: Phrase, vararg args: String): Say {
        val isWanted = phrase === wanted?.phrase
        val way = if (isWanted && startsOpposite) Way.OPPOSITE else wayOf(phrase)
        return Say(phrase, home, args.toList(), way, if (isWanted) letters else Letters.AS_WRITTEN)
    }

    fun refresh() = host.refresh()

    fun later(millis: Long, action: () -> Unit) = host.later(millis, action)

    fun open(title: Say) = host.open(title)

    fun sent(to: Say, text: String, row: String) = host.sent(to.text, text, row)

    private fun wayOf(phrase: Phrase) = if (phrase === wanted?.phrase) way else Way.PLAIN

    private fun Random.other(lang: Lang): Lang = (Lang.entries - lang).random(this)

    /** One that really changes the target. "Send" is the same with a capital first letter. Hebrew has no capitals. */
    private fun Random.letters(say: Say?): Letters {
        val useful = (Letters.entries - Letters.AS_WRITTEN).filter { say?.copy(letters = it)?.text != say?.text }
        return useful.ifEmpty { listOf(Letters.AS_WRITTEN) }.random(this)
    }
}
