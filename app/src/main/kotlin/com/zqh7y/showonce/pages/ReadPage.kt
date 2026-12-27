package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.softEdges

/** A long text to read: terms, privacy policy, accessibility, contact, licences, a report. */
@Composable
fun ReadPage(text: String, back: () -> Unit, more: @Composable () -> Unit = {}) {
    val all = remember(text) { Paragraphs.of(text) }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().softEdges(),
            contentPadding = PaddingValues(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + Look.between, bottom = Look.between),
        ) { items(all) { Show(it) } }
        Choices(Modifier.padding(Look.sides).padding(vertical = Look.gap).navigationBarsPadding()) {
            Circled(stringResource(R.string.page_back), press = back)
            more()
        }
    }
}

@Composable
private fun Show(p: Paragraph) = when (p) {
    is Paragraph.Title -> Title(p.text, Modifier.padding(bottom = Look.near))

    is Paragraph.Head ->
        Writing(p.text, Type.CHOICE, Modifier.padding(Look.sides).padding(top = Look.near, bottom = 6.dp).widthIn(max = Look.line).semantics { heading() })

    is Paragraph.Plain -> Writing(words(p.parts), Type.READS, Modifier.padding(Look.sides).padding(bottom = 10.dp).widthIn(max = Look.line))

    is Paragraph.Point -> Row(Modifier.padding(Look.sides).padding(bottom = 6.dp).widthIn(max = Look.line)) {
        Writing("–", Type.READS, Modifier.width(20.dp))
        Writing(words(p.parts), Type.READS)
    }
}

private fun words(parts: List<Part>): AnnotatedString = buildAnnotatedString {
    for (p in parts) if (p.strong) withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(p.text) } else append(p.text)
}
