package com.zqh7y.showonce.look

import androidx.compose.runtime.Immutable

/** What is pressed, as a small picture of it. */
enum class Sign { OPEN, PRESS, PLACE, ROW, ON, OFF, WRITE, UP, DOWN, LEFT, RIGHT, ENTER, BACK, HOME }

/**
 * One thing on a screen that belongs to the task.
 * @property numbers the steps it is used in.
 * @property words what is written on it, if it has a name.
 * @property left and [right] its edges, 0 to 1. @property slot the row of the screen it is drawn in, from 0. Null for the top line.
 * @property mine the user does this step, not the app.
 */
@Immutable
data class Spot(val sign: Sign, val words: String?, val numbers: List<Int>, val slot: Int?, val left: Float, val right: Float, val mine: Boolean = false) {
    val middle: Float get() = (left + right) / 2
}

/** One screen of another app: only what was pressed there. The app never remembers more than that. @property name of the app. */
@Immutable
data class Screen(val app: String?, val name: String?, val spots: List<Spot>)

/** Where a step happens: which screen, and which of its spots. */
@Immutable
data class Beat(val screen: Int, val spot: Int)

/** One step on its own. @property says the same in a sentence. */
@Immutable
data class Tile(val number: Int, val sign: Sign, val words: String?, val app: String?, val says: String, val mine: Boolean)

/** A task as its screens, one after the other. @property tiles one for every line that is told about the task. */
@Immutable
data class Film(val screens: List<Screen>, val beats: List<Beat>, val tiles: List<Tile>)

/** So many rows a screen has in the film. */
const val SLOTS = 5
