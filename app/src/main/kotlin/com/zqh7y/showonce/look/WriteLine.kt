package com.zqh7y.showonce.look

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * A line to write on. [hint] stands there until something is written.
 * @param secret nothing is suggested, and the keyboard learns nothing.
 */
@Composable
fun WriteLine(
    text: TextFieldState,
    hint: String,
    modifier: Modifier = Modifier,
    action: ImeAction = ImeAction.Done,
    secret: Boolean = false,
    most: Int = MOST,
    done: () -> Unit = {},
) {
    val ink = Look.ink
    BasicTextField(
        text,
        modifier.fillMaxWidth().semantics { contentDescription = hint },
        inputTransformation = InputTransformation.maxLengthTrim(most),
        textStyle = Type.SAYS.style(Color(ink.ink)),
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = if (secret) false else null,
            keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text,
            imeAction = action,
        ),
        onKeyboardAction = { done() },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(Color(ink.ink)),
        decorator = { field ->
            Box(
                Modifier.defaultMinSize(minHeight = Look.finger).drawBehind { under(Color(ink.ink)) }.padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.text.isEmpty()) Writing(hint, Type.SAYS, color = ink.soft)
                field()
            }
        },
    )
}

/** Nobody writes longer commands. */
private const val MOST = 500
