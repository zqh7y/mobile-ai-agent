package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.brain.Compare
import com.zqh7y.showonce.brain.TextMatch

/**
 * "Start work" is no way to ask for "Stop work", though most of the letters fit. A line like that never runs a task without a
 * question.
 */
internal object Opposites {
    /** Does the line say the opposite of this name, maybe with a typo? */
    fun differ(line: String, name: String): Boolean {
        if (Compare.texts(line, name) == TextMatch.OPPOSITE) return true
        val typed = Token.read(line).map { it.word }
        val words = Token.read(name).map { it.word }
        val onlyTyped = typed.filter { t -> words.none { Closeness.isSameForm(t, it) } }
        val onlyName = words.filter { w -> typed.none { Closeness.isSameForm(it, w) } }
        return onlyTyped.any { t -> onlyName.any { n -> sides(t).any { (pair, side) -> pair to !side in exactSides(n) } } }
    }

    /** On which side of which pair a word stands. A word that stands nowhere may be a typo of one that does. */
    private fun sides(word: String): Set<Pair<Int, Boolean>> = exactSides(word).ifEmpty { sides { nearly(word, it) } }

    private fun exactSides(word: String): Set<Pair<Int, Boolean>> = sides { if (it.length <= SHORT) word == it else word.startsWith(it) }

    private fun sides(isIn: (String) -> Boolean): Set<Pair<Int, Boolean>> = pairs.flatMapIndexedTo(HashSet()) { i, (one, other) ->
        listOfNotNull((i to true).takeIf { one.any(isIn) }, (i to false).takeIf { other.any(isIn) })
    }

    private fun nearly(word: String, start: String): Boolean = start.length > SHORT && word.length >= start.length - 1 &&
        (start.length - 1..start.length + 1).any { Closeness.distance(word.take(it), start) <= 1 }

    private fun pair(one: String, other: String) = one.split('/') to other.split('/')

    /** How the words begin. The short ones stand for themselves. */
    private val pairs = listOf(
        pair("on", "off"),
        pair("in", "out"),
        pair("up", "down"),
        pair("online/онлайн", "offline/офлайн/оффлайн"),
        pair("start/begin/launch/resume", "stop/finish/quit/pause/end/ends"),
        pair("open", "close/shut"),
        pair("enable", "disable"),
        pair("lock", "unlock"),
        pair("mute", "unmute"),
        pair("show", "hide"),
        pair("add", "remove/delete"),
        pair("connect", "disconnect"),
        pair("login", "logout"),
        pair("начать/начни/начал/стартов", "закончи/законче/заверш/останов/прекрат/стоп"),
        pair("включ/вкл", "выключ/отключ/выкл/откл"),
        pair("подключ", "отключ"),
        pair("откры/откро", "закры/закро"),
        pair("заблокир", "разблокир"),
        pair("добав", "удали/удаля/убрать/убери"),
        pair("войти/войди/зайти/зайди", "выйти/выйди"),
        pair("поднять/подними", "опустит/опусти"),
    )

    private const val SHORT = 3
}
