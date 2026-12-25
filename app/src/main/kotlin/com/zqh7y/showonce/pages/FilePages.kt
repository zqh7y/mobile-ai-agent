package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Stripe
import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.look.WriteLine
import com.zqh7y.showonce.look.comesIntoSight

/** How far saving is. */
enum class Saving { ASKS, BUSY, FAILED }

/**
 * All tasks into one file that only the password opens. The password is only kept while the page is open.
 * @param shortest so many characters a password has at least.
 */
@Composable
fun SavePage(tasks: Int, shortest: Int, state: Saving, save: (String) -> Unit, back: () -> Unit) {
    val password = remember { TextFieldState() }
    val enough = password.text.length >= shortest && tasks > 0 && state != Saving.BUSY
    val go = { if (enough) save(password.text.toString()) }
    WholePage(bottom = {
        Circled(stringResource(R.string.page_back), press = back)
        if (enough) Circled(stringResource(R.string.save_go), press = go)
    }) {
        Title(stringResource(R.string.save_title))
        Air(Look.near)
        if (tasks == 0) {
            Says(stringResource(R.string.save_nothing))
            return@WholePage
        }
        Says(pluralStringResource(R.plurals.save_what, tasks, tasks))
        Air()
        WriteLine(password, stringResource(R.string.save_password), Modifier.padding(Look.sides), secret = true, done = go)
        Air(Look.gap)
        Note(stringResource(if (state == Saving.BUSY) R.string.save_busy else R.string.save_note, shortest))
        if (state == Saving.FAILED) {
            Air(Look.near)
            Says(stringResource(R.string.save_failed), Modifier.comesIntoSight())
        }
    }
}

/** What is in a file that was opened. @property leftOut tasks with something in them that this app never writes. */
class FileFace(val tasks: List<Pair<TaskFace, List<String>>>, val leftOut: Int = 0)

/** How far loading is. */
enum class Loading { PICK, PASSWORD, BUSY, WRONG_PASSWORD, BROKEN, NEWER, READY }

/** Tasks from a file. Every task is shown with its steps before anything is taken. */
@Composable
fun LoadPage(state: Loading, file: FileFace?, pick: () -> Unit, open: (String) -> Unit, take: () -> Unit, back: () -> Unit) {
    val password = remember { TextFieldState() }
    val go = { if (password.text.isNotEmpty()) open(password.text.toString()) }
    val asks = state == Loading.PASSWORD || state == Loading.WRONG_PASSWORD
    WholePage(bottom = {
        Circled(stringResource(R.string.page_back), press = back)
        when {
            state == Loading.READY && file != null && file.tasks.isNotEmpty() -> Circled(stringResource(R.string.load_take), press = take)
            asks -> if (password.text.isNotEmpty()) Circled(stringResource(R.string.load_open), press = go)
            state != Loading.BUSY -> Circled(stringResource(R.string.load_pick), press = pick)
        }
    }) {
        Title(stringResource(R.string.load_title))
        Air(Look.near)
        Says(
            when (state) {
                Loading.PICK -> stringResource(R.string.load_what)
                Loading.PASSWORD -> stringResource(R.string.load_password_ask)
                Loading.WRONG_PASSWORD -> stringResource(R.string.load_password_wrong)
                Loading.BUSY -> stringResource(R.string.load_busy)
                Loading.BROKEN -> stringResource(R.string.load_broken)
                Loading.NEWER -> stringResource(R.string.load_newer)
                Loading.READY -> pluralStringResource(R.plurals.load_found, file?.tasks?.size ?: 0, file?.tasks?.size ?: 0)
            },
        )
        if (asks) {
            Air()
            WriteLine(password, stringResource(R.string.load_password), Modifier.padding(Look.sides), secret = true, done = go)
        }
        if (state == Loading.READY && file != null) {
            Air(Look.near)
            Note(stringResource(R.string.load_note))
            if (file.leftOut > 0) {
                Air(Look.gap)
                Note(pluralStringResource(R.plurals.load_left_out, file.leftOut, file.leftOut))
            }
            for ((task, steps) in file.tasks) {
                Air()
                Stripe(task, runs = null, run = null)
                Air(Look.gap)
                StepList(steps)
            }
        }
    }
}
