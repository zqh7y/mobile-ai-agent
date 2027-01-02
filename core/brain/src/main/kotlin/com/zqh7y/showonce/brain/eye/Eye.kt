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
        if (like.things.isEmpty()) return null
        val sure = sure(like.rows())
        // The frame and the word on it share what is one button.
        val together = FloatArray(sure.size)
        for (k in sure.indices) together[like.spots[k]] += sure[k]
        val spot = together.indices.maxBy { together[it] }
        val best = sure.indices.filter { like.spots[it] == spot }.maxBy { sure[it] }
        return if (like.hasOtherName(like.things[best])) null else Opinion(like.things[best], together[spot])
    }

    /** How sure it is of each of them. What is missing to 1 is "none of them". */
    internal fun sure(rows: List<FloatArray>): FloatArray {
        val scores = rows.map(::score)
        val top = max(scores.max(), 0f)
        val all = scores.sumOf { exp((it - top).toDouble()) } + exp(-top.toDouble())
        return FloatArray(rows.size) { (exp((scores[it] - top).toDouble()) / all).toFloat() }
    }

    private fun score(row: FloatArray): Float {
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

        /** How many layers, and for each of them: from, to, the weights and the bias. */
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
