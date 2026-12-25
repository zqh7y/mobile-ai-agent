package com.zqh7y.showonce.gym.stage

import android.util.Log
import com.zqh7y.showonce.gym.GymRequest
import com.zqh7y.showonce.gym.GymTarget
import com.zqh7y.showonce.gym.GymThing
import com.zqh7y.showonce.gym.Kit
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/** The truth, for whoever tests show-once: one JSON object per line, tag `GYM`. The format is in the README. */
internal class GymLog(private val request: GymRequest, private val kit: Kit) {
    fun open(page: String) = write(
        "open",
        "screen" to request.screen,
        "page" to page,
        "kit" to kit.key,
        "changes" to JSONArray(request.changes.map { it.key }),
        "seed" to request.seed,
        "lang" to request.lang.key,
    )

    fun press(id: String) = write("press", "id" to id)

    fun hold(id: String) = write("hold", "id" to id)

    fun switch(id: String, on: Boolean) = write("switch", "id" to id, "on" to on)

    fun type(id: String, text: String) = write("type", "id" to id, "text" to text)

    fun sent(to: String, text: String, id: String) = write("sent", "to" to to, "text" to text, "id" to id)

    fun miss(x: Int, y: Int) = write("miss", "x" to x, "y" to y)

    fun layout(things: List<GymThing>, target: GymTarget) {
        val state = JSONObject().put("id", target.id ?: JSONObject.NULL).put("state", target.state.key)
        val parts = split(things.map { it.toJson() })
        parts.forEachIndexed { i, part ->
            val line = JSONObject().put("e", "layout").put("target", state)
            if (parts.size > 1) line.put("part", i + 1).put("parts", parts.size)
            // The list goes last and by hand, so that nothing has to be parsed again.
            print("${line.toString().dropLast(1)},\"things\":[${part.joinToString(",")}]}")
        }
    }

    private fun write(event: String, vararg fields: Pair<String, Any>) = tell(event, *fields)

    companion object {
        const val TAG = "GYM"

        /** Logcat cuts lines a little above this. */
        const val LONGEST = 3_500

        /** Room for everything in a layout line that is not a thing. */
        private const val AROUND = 200

        fun error(text: String) = print(JSONObject().put("e", "error").put("text", text).toString())

        /** For pages that aren't made by a kit. */
        fun tell(event: String, vararg fields: Pair<String, Any>) {
            val line = JSONObject().put("e", event)
            fields.forEach { (name, value) -> line.put(name, value) }
            print(line.toString())
        }

        private val number = AtomicInteger()

        /**
         * Every line has a number, so no two are the same. Android keeps a line back that says the same as the one before until
         * something else is written, and leaves out the ones in the middle. A button pressed twice would look like one pressed once.
         */
        private fun print(line: String) {
            Log.i(TAG, "{\"n\":${number.incrementAndGet()},${line.drop(1)}")
        }

        private fun GymThing.toJson(): String = JSONObject()
            .put("id", id)
            .put("box", JSONArray(listOf(box.left, box.top, box.right, box.bottom)))
            .put("target", target)
            .put("enabled", enabled)
            .toString()

        /** As many things in a line as fit. */
        private fun split(things: List<String>): List<List<String>> {
            val parts = mutableListOf(mutableListOf<String>())
            var length = AROUND
            for (thing in things) {
                if (length + thing.length + 1 > LONGEST && parts.last().isNotEmpty()) {
                    parts += mutableListOf<String>()
                    length = AROUND
                }
                parts.last() += thing
                length += thing.length + 1
            }
            return parts
        }
    }
}
