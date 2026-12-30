package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Stripe
import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.WriteLine
import com.zqh7y.showonce.look.softEdges
import com.zqh7y.showonce.service.R as ServiceR

/** All tasks, with a search. @param search what stands in the search line at the beginning, only for pictures of the page. */
@Composable
fun TasksPage(tasks: List<TaskFace>, search: String = "", run: (String) -> Unit, open: (String) -> Unit, new: () -> Unit, back: () -> Unit) {
    val wanted = rememberTextFieldState(search)
    val found = tasks.filter { plain(wanted.text.toString()) in plain(it.name) }
    val runs = stringResource(ServiceR.string.choice_run)
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().softEdges(), contentPadding = PaddingValues(bottom = Look.between)) {
            item {
                Column(Modifier.statusBarsPadding()) {
                    Air()
                    Title(stringResource(R.string.all_tasks))
                    Air(Look.near)
                }
            }
            if (found.isEmpty()) item { Says(stringResource(if (tasks.isEmpty()) R.string.home_empty else R.string.tasks_none_found)) }
            items(found, key = { it.id }) { t ->
                Stripe(t, runs, Modifier.padding(bottom = Look.gap), more = stringResource(R.string.more_of, t.name), run = {
                    run(t.id)
                }, open = { open(t.id) })
            }
        }
        Column(Modifier.padding(Look.sides).padding(vertical = Look.gap).navigationBarsPadding()) {
            // Nobody needs to search among a few.
            if (tasks.size > FEW) {
                WriteLine(wanted, stringResource(R.string.tasks_search), action = ImeAction.Search)
                Air(Look.gap)
            }
            Choices {
                Circled(stringResource(R.string.page_back), press = back)
                Circled(stringResource(R.string.show_new), press = new)
            }
        }
    }
}

private fun plain(s: String): String = s.trim().lowercase().replace('ё', 'е')

private const val FEW = 5
