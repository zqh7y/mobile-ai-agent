package com.zqh7y.showonce.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Film
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Strip
import com.zqh7y.showonce.look.Stripe
import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.look.Tile
import com.zqh7y.showonce.look.Tiles
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.comesIntoSight
import com.zqh7y.showonce.service.R as ServiceR

/** What can be done with a step or with somebody of a group. */
@Immutable
class LineChoice(val word: String, val press: () -> Unit)

/** One line of the list of steps. @property number null for what is only done sometimes. @property choices come up under it when it is pressed. */
@Immutable
class StepFace(val number: Int?, val words: String, val choices: List<LineChoice>)

/**
 * Everything about one task.
 * @param film the same steps as pictures, one tile for every line of [steps]. Without it, and in big letters, they are a list.
 * @param runs the last runs in words, the newest first.
 * @param choices for the whole task: when, rename, delete.
 * @param open only for pictures of the page: the line that is open at the beginning, counted from 0.
 */
@Composable
fun TaskPage(
    task: TaskFace,
    steps: List<StepFace>,
    runs: List<String>,
    choices: List<LineChoice>,
    open: Int? = null,
    run: () -> Unit,
    back: () -> Unit,
    film: Film? = null,
) {
    var line by rememberSaveable(task.id) { mutableStateOf(open) }
    WholePage(bottom = {
        Circled(stringResource(R.string.page_back), press = back)
        Circled(stringResource(ServiceR.string.choice_run), acts = true, press = run)
    }) {
        Stripe(task, stringResource(ServiceR.string.choice_run), run = run)
        Air(Look.near)
        val pictures = film?.takeIf { it.tiles.size == steps.size && LocalDensity.current.fontScale <= MOST_LETTERS }
        if (pictures != null) {
            // The tiles below say the same words, and those can be pressed.
            Strip(pictures, plays = line == null, Modifier.clearAndSetSemantics {})
            Air()
            Steps(pictures.tiles, steps, line) { line = if (line == it) null else it }
        }
        if (pictures == null) {
            steps.forEachIndexed { i, s ->
                StepRow(s, line == i) { line = if (line == i) null else i }
                if (line == i && s.choices.isNotEmpty()) {
                    Choices(Modifier.padding(Look.sides).padding(start = NUMBER, top = 4.dp, bottom = Look.near)) {
                        for (c in s.choices) Circled(c.word, press = c.press)
                    }
                }
            }
        }
        Air(Look.near)
        Choices(Modifier.padding(Look.sides)) {
            for (c in choices) Circled(c.word, press = c.press)
        }
        if (runs.isNotEmpty()) {
            Air()
            Note(stringResource(R.string.task_last_runs))
            Air(4.dp)
            for (r in runs) Writing(r, Type.NOTE, Modifier.padding(Look.sides).widthIn(max = Look.line).padding(vertical = 3.dp))
        }
    }
}

/** The steps as pictures. What can be done with the one that is picked stands below all of them. */
@Composable
private fun Steps(tiles: List<Tile>, steps: List<StepFace>, line: Int?, press: (Int) -> Unit) {
    val open = stringResource(R.string.page_open)
    val closed = stringResource(R.string.page_closed)
    Tiles(tiles, open = line, state = {
        if (steps[it].choices.isEmpty()) {
            null
        } else if (it == line) {
            open
        } else {
            closed
        }
    }) { i ->
        if (steps[i].choices.isEmpty()) null else ({ press(i) })
    }
    val s = line?.let(steps::getOrNull) ?: return
    Air()
    Says(s.words, Modifier.comesIntoSight())
    Air(4.dp)
    Choices(Modifier.padding(Look.sides)) { for (c in s.choices) Circled(c.word, press = c.press) }
}

/** "3  Press “Go online”". Pressing it shows what can be done with it. */
@Composable
private fun StepRow(s: StepFace, open: Boolean, press: () -> Unit) {
    val state = stringResource(if (open) R.string.page_open else R.string.page_closed)
    val touch = remember { MutableInteractionSource() }
    val can = if (s.choices.isEmpty()) Modifier else Modifier.clickable(touch, null, role = Role.Button, onClick = press).semantics { stateDescription = state }
    Line(s.number, s.words, if (open) Type.WROTE else Type.SAYS, can)
}

@Composable
private fun Line(number: Int?, words: String, type: Type, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().padding(Look.sides).defaultMinSize(minHeight = Look.finger).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Writing(number?.toString().orEmpty(), Type.NOTE, Modifier.width(NUMBER), color = Look.ink.soft)
        Writing(words, type, Modifier.weight(1f, fill = false).widthIn(max = Look.line))
    }
}

/** The steps as a plain list. @param pick when one of them is asked for: gets the number of the line, from 0. */
@Composable
fun StepList(lines: List<String>, modifier: Modifier = Modifier, pick: ((Int) -> Unit)? = null) {
    Column(modifier.fillMaxWidth()) {
        lines.forEachIndexed { i, words ->
            val press = pick?.let { { it(i) } }
            Line(
                i + 1,
                words,
                Type.SAYS,
                if (press ==
                    null
                ) {
                    Modifier
                } else {
                    Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = press)
                },
            )
        }
    }
}

private val NUMBER = 32.dp
