package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Tick
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.WriteLine
import com.zqh7y.showonce.look.softEdges

/** An app that can be opened. */
@Immutable
data class AppFace(val packageName: String, val name: String)

/** Apps the user doesn't want us to touch: there it neither watches nor presses. */
@Composable
fun NoTouchPage(apps: List<AppFace>, never: Set<String>, change: (String, Boolean) -> Unit, back: () -> Unit) {
    val wanted = rememberTextFieldState()
    val found = apps.filter { wanted.text.trim().toString().lowercase() in it.name.lowercase() }
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().softEdges(), contentPadding = PaddingValues(bottom = Look.between)) {
            item {
                Column(Modifier.statusBarsPadding()) {
                    Air()
                    Title(stringResource(R.string.settings_no_touch))
                    Air(Look.near)
                    Says(stringResource(R.string.no_touch_what))
                    Air()
                }
            }
            items(found, key = { it.packageName }) { a ->
                Row(Modifier.padding(Look.sides).padding(bottom = Look.gap)) { Tick(a.name, a.packageName in never) { change(a.packageName, it) } }
            }
        }
        Column(Modifier.padding(Look.sides).padding(vertical = Look.gap).navigationBarsPadding()) {
            WriteLine(wanted, stringResource(R.string.tasks_search), action = ImeAction.Search)
            Air(Look.gap)
            Circled(stringResource(R.string.page_back), press = back)
        }
    }
}
