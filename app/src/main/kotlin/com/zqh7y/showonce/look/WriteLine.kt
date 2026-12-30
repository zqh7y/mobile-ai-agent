package com.zqh7y.showonce.look

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.pen.Ink

/**
 * A place to write one line. [hint] stands there until something is written.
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
    val touch = remember { MutableInteractionSource() }
    val focused by touch.collectIsFocusedAsState()
    BasicTextField(
        text,
        modifier.fillMaxWidth().semantics { if (text.text.isEmpty()) contentDescription = hint },
        inputTransformation = InputTransformation.maxLengthTrim(most),
        textStyle = Type.WROTE.style(Color(ink.ink)),
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = if (secret) false else null,
            keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text,
            imeAction = action,
        ),
        onKeyboardAction = { done() },
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = touch,
        cursorBrush = SolidColor(Color(ink.accent)),
        decorator = { field ->
            Box(Modifier.field(focused).padding(horizontal = 20.dp, vertical = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (text.text.isEmpty()) Writing(hint, Type.WROTE, color = ink.soft)
                field()
            }
        },
    )
}

/** Something to write on. The line around it says that the keyboard writes here. */
@Composable
internal fun Modifier.field(focused: Boolean): Modifier {
    val ink = Look.ink
    val shape = RoundedCornerShape(FIELD / 2)
    return defaultMinSize(
        minHeight = FIELD,
    ).background(Color(ink.paper), shape).border(if (focused) 2.dp else 1.dp, Color(if (focused) ink.accent else ink.edge), shape)
}

internal val FIELD = 54.dp

/** Nobody writes longer commands. */
internal const val MOST = 500

/** Around everything to write on: clear enough to be seen on the page and on the field, 3 to 1. */
internal val Ink.edge: Int get() = Ink.mix(pale, soft, 0.6f)
