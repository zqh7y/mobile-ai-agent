package com.zqh7y.showonce.brain.eye

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Step
import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.exp
import kotlin.math.max

/**
 * The app's own small net. It has learned from thousands of pages of real apps to recognise a thing again, also when its name,
 * its place or its look has changed. It runs on the phone and needs nothing from outside. It only gives an opinion: what may be
 * pressed is decided by the rules.
 */
class Eye private constructor(private val layers: List<Layer>) {
    private class Layer(val from: Int, val to: Int, val weights: FloatArray, val bias: FloatArray)

    /** @property sure from 0 to 1. "None of them" is always one of the answers, and it takes its share. */
    class Opinion(val node: Int, val sure: Float)

    /** Which thing on the page of now is the button of [step]? Null when there is nothing on it, or the show is too old to say. */
    fun find(step: Step, now: Look, hash: WordHash): Opinion? =
        (listOfNotNull(step.mark) + step.learned.map { it.mark }).mapNotNull { find(it, now, hash) }.maxByOrNull { it.sure }

    fun find(mark: Mark, now: Look, hash: WordHash): Opinion? {
        val was = mark.sight ?: return null
        if (mark.packageName != now.screen.packageName) return null
        val like = Likeness(mark, was, now, hash)
        val scores = like.rows().map(::score)
        val best = scores.indices.maxByOrNull { scores[it] } ?: return null
        if (like.hasOtherName(like.things[best])) return null
        val top = max(scores[best], 0f)
        val all = scores.sumOf { exp((it - top).toDouble()) } + exp(-top.toDouble())
        return Opinion(like.things[best], (exp((scores[best] - top).toDouble()) / all).toFloat())
    }

    internal fun score(row: FloatArray): Float {
        var x = row
        layers.forEachIndexed { k, l ->
            val y = l.bias.copyOf()
            for (i in 0 until l.from) {
                val v = x[i]
                if (v != 0f) for (j in 0 until l.to) y[j] += v * l.weights[i * l.to + j]
            }
            if (k < layers.lastIndex) for (j in y.indices) y[j] = max(0f, y[j])
            x = y
        }
        return x[0]
    }

    companion object {
        /** The whole path: in the finished app the packages have other names. */
        private const val FILE = "/showonce/eye.bin"

        /** Null when this app carries none. */
        val own: Eye? by lazy { Eye::class.java.getResourceAsStream(FILE)?.use(::read) }

        /** How many layers, then for each of them: from, to, the weights and the bias. */
        fun read(from: InputStream): Eye = DataInputStream(from.buffered()).run {
            Eye(
                List(readInt()) {
                    val a = readInt()
                    val b = readInt()
                    Layer(a, b, FloatArray(a * b) { readFloat() }, FloatArray(b) { readFloat() })
                },
            )
        }
    }
}
