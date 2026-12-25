package com.zqh7y.showonce.gym.kit.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing

/** A text field. The hint inside says what belongs in, like the placeholder of the usual text fields. */
@Composable
internal fun FieldView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    val state = remember(thing.id) { TextFieldState(thing.value) }
    // Every page knows what is typed, so with every page the text is taken from there.
    LaunchedEffect(LocalVersion.current) {
        if (state.text.toString() != thing.value) state.setTextAndPlaceCursorAtEnd(thing.value)
    }
    val focus = remember { FocusRequester() }
    val wanted = LocalFocus.current
    LaunchedEffect(wanted) { if (wanted == thing.id) focus.requestFocus() }

    // Only called for what people type, not for what the page fills in.
    val typing = InputTransformation {
        val text = asCharSequence().toString()
        if (text != originalText.toString()) ui.desk.type(thing.id, text)
    }
    val tall = thing.height > 100
    val place = modifier.border(1.dp, ui.soft, RoundedCornerShape(8.dp)).focusRequester(focus)
        .pressed(thing.id) { ui.desk.press(thing.id) }
        .semantics {
            onClick {
                ui.desk.press(thing.id)
                focus.requestFocus()
            }
        }.told(thing).tall(thing)
    val style = TextSize.BODY.style(ui.ink)
    val cursor = SolidColor(ui.accent)
    val frame = TextFieldDecorator { field ->
        Box(
            Modifier.padding(horizontal = Measures.SIDE.dp, vertical = 8.dp),
            contentAlignment = if (tall) Alignment.TopStart else Alignment.CenterStart,
        ) {
            if (state.text.isEmpty()) Line(thing.say?.text.orEmpty(), TextSize.BODY, ui.soft)
            field()
        }
    }
    if (thing.password) {
        BasicSecureTextField(
            state,
            place,
            enabled = thing.enabled,
            inputTransformation = typing,
            textStyle = style,
            cursorBrush = cursor,
            decorator = frame,
        )
    } else {
        BasicTextField(
            state,
            place,
            enabled = thing.enabled,
            inputTransformation = typing,
            textStyle = style,
            lineLimits = if (tall) TextFieldLineLimits.Default else TextFieldLineLimits.SingleLine,
            cursorBrush = cursor,
            decorator = frame,
        )
    }
}

/** Notices a press without taking it away from the field. A finger that moves on is no press. */
private fun Modifier.pressed(id: String, press: () -> Unit): Modifier = pointerInput(id) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            if (change.changedToUp()) {
                press()
                break
            }
        }
    }
}
