package com.zqh7y.showonce.look

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import java.util.Locale

/** "1,000". In Russian nobody parts a number this short: "1000". */
fun Locale.number(n: Int): String = if (language == "ru" && n < TEN_THOUSAND) n.toString() else NumberFormat.getIntegerInstance(this).format(n)

@Composable
fun number(n: Int): String = LocalConfiguration.current.locales[0].number(n)

/** "2 490 ₽" never breaks in the middle. */
fun price(text: String): String = text.replace(' ', '\u00A0')

private const val TEN_THOUSAND = 10_000
