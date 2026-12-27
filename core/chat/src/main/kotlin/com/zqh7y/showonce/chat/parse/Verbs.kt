package com.zqh7y.showonce.chat.parse

/** «Выключи чайник» is how somebody asks for the task «Выключить чайник». The endings say it, so no verb has a line of its own. */
internal object Verbs {
    /** One is the infinitive, the other one asks for it. */
    fun isSame(a: String, b: String): Boolean = asks(a, b) || asks(b, a)

    private fun asks(typed: String, infinitive: String): Boolean {
        val isItself = infinitive.endsWith("ся") || infinitive.endsWith("сь")
        val verb = if (isItself) infinitive.dropLast(2) else infinitive
        if (typed.length < 3 || typed[0] != verb.firstOrNull() || !(verb.endsWith("ть") || verb.endsWith("ти") || verb.endsWith("чь"))) return false
        val word = single(typed)
        return endings.any { (from, to) ->
            verb.length > from.length && verb.endsWith(from) && word == (verb.removeSuffix(from) + to).let { if (isItself) itself(it) else it }
        }
    }

    private fun itself(w: String) = w + if (w.last() in "аеиоуыэюя") "сь" else "ся"

    /** «Включите» is «включи». */
    private fun single(w: String): String = when {
        listOf("ите", "йте", "ьте").any(w::endsWith) -> w.dropLast(2)
        listOf("йтесь", "ьтесь").any(w::endsWith) -> w.dropLast(4) + "ся"
        w.endsWith("итесь") -> w.dropLast(4) + "сь"
        else -> w
    }

    private val endings: List<Pair<String, String>> = (
        "ить:и ить:ь ить:ей ать:ай ать:и ать:ь ять:яй ять:й еть:и еть:ь еть:ей уть:и уть:ь ыть:ой овать:уй евать:уй евать:юй ти:и йти:йди " +
            "исать:иши казать:кажи слать:шли искать:ищи брать:бери обрать:бери звать:зови чать:чни жать:жми нять:ними инять:ими анять:айми " +
            "онять:ойми зять:озьми вести:веди ехать:езжай мочь:моги стать:стань быть:будь петь:пой рийти:риди"
        ).split(' ').map { it.substringBefore(':') to it.substringAfter(':') }
}
