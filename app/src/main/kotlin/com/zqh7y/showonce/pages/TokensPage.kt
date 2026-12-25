package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Strokes
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.tokens.TokensNow

/** @param fullAt "14:20", or null when they are full. @param plans null while Google Play has nothing to sell. */
@Composable
fun TokensPage(tokens: TokensNow, fullAt: String?, plans: (() -> Unit)?, back: () -> Unit) {
    WholePage(
        bottom = {
            Circled(stringResource(R.string.page_back), press = back)
            if (plans != null) Circled(stringResource(R.string.plans_title), press = plans)
        },
    ) {
        Title(stringResource(R.string.tokens_title))
        Air()
        TokensLeft(tokens, fullAt)
        Air()
        for (id in listOf(R.string.tokens_what, R.string.tokens_free, R.string.tokens_stop)) {
            Says(stringResource(id))
            Air(Look.near)
        }
    }
}

/** The big number, the pen strokes and when they are full again. Also inside the chat. */
@Composable
fun ColumnScope.TokensLeft(tokens: TokensNow, fullAt: String?) {
    val left = tokens.left
    val of = tokens.of
    if (left == null || of == null) {
        Writing(stringResource(R.string.no_limit), Type.TASK, Modifier.padding(Look.sides))
        return
    }
    val said = pluralStringResource(R.plurals.tokens_left, left, left, of)
    Writing(left.toString(), Type.TOKENS, Modifier.padding(Look.sides).clearAndSetSemantics { contentDescription = said })
    Air(Look.near)
    // With a thousand tokens one stroke stands for ten.
    val each = if (of > MOST_STROKES) of / MOST_STROKES else 1
    Strokes((left + each - 1) / each, of / each, Modifier.padding(Look.sides))
    Air(Look.near)
    if (each > 1) Note(stringResource(R.string.tokens_each, each))
    Note(if (fullAt != null) stringResource(R.string.tokens_full_at, fullAt) else stringResource(R.string.tokens_all_there))
}

private const val MOST_STROKES = 100
