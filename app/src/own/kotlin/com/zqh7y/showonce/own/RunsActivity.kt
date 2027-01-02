package com.zqh7y.showonce.own

import android.content.ActivityNotFoundException
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Card
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Icon
import com.zqh7y.showonce.look.LinkLine
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.pen.Ink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** The last runs. He looks at one, and saves it as a file if he wants to. The app itself sends nothing. */
class RunsActivity : ComponentActivity() {
    private val kept: Kept get() = (application as OwnApp).kept
    private var toSave: File? = null
    private val place = registerForActivityResult(CreateDocument("application/gzip")) { to ->
        val from = toSave ?: return@registerForActivityResult
        if (to == null) return@registerForActivityResult
        try {
            contentResolver.openOutputStream(to)?.use { out -> from.inputStream().use { it.copyTo(out) } }
        } catch (_: IOException) {
            // The file is still here, he can try it again.
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Names may stand here.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val dark = LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            Paper(if (dark) Ink.DARK else Ink.LIGHT) { Front() }
        }
    }

    private fun save(f: File) {
        toSave = f
        try {
            place.launch(f.name)
        } catch (_: ActivityNotFoundException) {
            toSave = null
        }
    }

    @Composable
    private fun Front() {
        var open by remember { mutableStateOf<File?>(null) }
        val f = open
        if (f == null) {
            All { open = it }
        } else {
            BackHandler { open = null }
            One(f) { open = null }
        }
    }

    @Composable
    private fun All(look: (File) -> Unit) {
        // Whatever is kept isn't watched, so the page is drawn anew after each press.
        var turn by remember { mutableIntStateOf(0) }
        val runs = remember(turn) { kept.all() }
        WholePage(bottom = {
            Circled(stringResource(R.string.own_forget)) {
                kept.forget()
                turn++
            }
        }) {
            Title(stringResource(R.string.own_title))
            Air(Look.near)
            Says(stringResource(if (runs.isEmpty()) R.string.own_none else R.string.own_what))
            if (runs.isNotEmpty()) Card { runs.forEach { f -> LinkLine(Icon.EYE, f.name.removeSuffix(Kept.ENDING)) { look(f) } } }
        }
    }

    /** He sees what is in it before it goes anywhere. */
    @Composable
    private fun One(f: File, back: () -> Unit) {
        // A long run takes a second to read.
        val text by produceState(emptyList<String>(), f) { value = withContext(Dispatchers.IO) { kept.read(f) } }
        WholePage(bottom = {
            Circled(stringResource(R.string.own_back), press = back)
            Circled(stringResource(R.string.own_save), acts = true) { save(f) }
        }) {
            Title(f.name.removeSuffix(Kept.ENDING))
            Air(Look.near)
            text.forEach { Note(it) }
        }
    }
}
