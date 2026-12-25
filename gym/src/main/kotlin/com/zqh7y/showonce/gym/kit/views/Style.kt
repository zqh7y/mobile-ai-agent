package com.zqh7y.showonce.gym.kit.views

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.widget.TextView
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.TextSize
import kotlin.math.roundToInt

/** Colours, shapes and sizes for classic views. */
internal class Style(val context: Context, val look: Look) {
    val density = context.resources.displayMetrics.density
    private val ripple = ColorStateList.valueOf(look.soft and 0x00FFFFFF or 0x33000000)

    fun px(dp: Int): Int = (dp * density).roundToInt()

    fun shape(fill: Int, corner: Int = 0, line: Int = Color.TRANSPARENT): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = corner * density
        if (line != Color.TRANSPARENT) setStroke(px(Measures.STROKE), line)
    }

    fun card(): Drawable = shape(look.card, Measures.CARD_CORNER)

    /** The background of something that can be pressed. */
    fun pressable(fill: Int = Color.TRANSPARENT, corner: Int = 0, line: Int = Color.TRANSPARENT): Drawable =
        RippleDrawable(ripple, shape(fill, corner, line), shape(Color.WHITE, corner))

    fun button(loud: Loud, enabled: Boolean): Drawable = when {
        loud == Loud.FILLED && enabled -> pressable(look.accent, Measures.BUTTON_CORNER)
        loud == Loud.FILLED -> pressable(look.line, Measures.BUTTON_CORNER)
        loud == Loud.OUTLINED -> pressable(corner = Measures.BUTTON_CORNER, line = look.soft)
        else -> pressable(corner = Measures.BUTTON_CORNER)
    }

    fun buttonInk(loud: Loud, enabled: Boolean): Int = when {
        !enabled -> look.soft
        loud == Loud.FILLED -> look.onAccent
        else -> look.accent
    }

    fun write(view: TextView, size: TextSize, color: Int) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size.sp.toFloat())
        view.typeface = if (size.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        view.setTextColor(color)
    }

    fun icon(icon: Icon, color: Int, size: Int = Measures.ICON): Drawable =
        IconDrawable(icon, color, px(size), icon.mirrors && look.rtl)
}
