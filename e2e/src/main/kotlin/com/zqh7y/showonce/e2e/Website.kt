package com.zqh7y.showonce.e2e

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

/**
 * A tiny website on the phone itself: made-up recipes to search in, and a made-up podcast. Nobody outside can reach it, and nothing
 * has to be asked from outside. Our own app may not open connections, so this is a little program of its own, like [Language].
 *
 * It writes down what was done on it: that is the truth for the tests.
 */
object Website {
    const val HOME = "http://127.0.0.1:8080/"
    private const val FOLDER = "/data/local/tmp/website"

    /** Every episode sounds like this. */
    const val SOUND = "$FOLDER/garden.wav"
    private const val PORT = 8080

    // ---- For the tests ----------------------------------------------------------------------------------------------

    /** Starts it when it doesn't run, and forgets everything that was done on it. */
    fun opens() {
        // More than one can't have the same address, so a second one just ends.
        val apks = with(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()) {
            context.applicationInfo.sourceDir + ":" + targetContext.applicationInfo.sourceDir
        }
        Sms.script(
            """
            mkdir -p $FOLDER; rm -f $FOLDER/done $FOLDER/more
            if ! pgrep -f 'e2e.Website$' > /dev/null; then
              CLASSPATH=$apks nohup app_process / ${Website::class.java.name} > $FOLDER/log 2>&1 < /dev/null &
              i=0; while [ ${'$'}i -lt 60 ] && ! grep -q open $FOLDER/log; do sleep 1; i=${'$'}((i+1)); done
            fi
            """.trimIndent(),
        )
        check("open" in Phone.shell("cat $FOLDER/log")) { "the website doesn't open: ${Phone.shell("cat $FOLDER/log")}" }
    }

    /** What somebody did there: "searched soup", "read Pumpkin soup", "kept Pumpkin soup". */
    fun knows(): List<String> = Phone.shell("cat $FOLDER/done").lines().map(String::trim).filter { it.isNotEmpty() && "No such file" !in it }

    /** From now on it has more recipes, and the new ones stand on top. */
    fun grows() = Phone.shell("touch $FOLDER/more")

    // ---- The program ------------------------------------------------------------------------------------------------

    private val dishes = listOf("Apple pie", "Lentil soup", "Pumpkin soup", "Potato salad", "Rice with peas")
    private val newer = listOf("Onion soup", "Plum cake")

    private fun all() = if (File(FOLDER, "more").exists()) newer + dishes else dishes

    @JvmStatic
    fun main(args: Array<String>) {
        val door = ServerSocket(PORT, 20, InetAddress.getByName("127.0.0.1"))
        File(SOUND).writeBytes(sound())
        println("open")
        while (true) {
            val s = door.accept()
            // A browser also opens connections that it doesn't use at once.
            thread { runCatching { s.use(::answer) } }
        }
    }

    private fun answer(s: Socket) {
        s.soTimeout = 60_000
        val asked = line(s.getInputStream()) ?: return
        do {
            val more = line(s.getInputStream())
        } while (!more.isNullOrEmpty())
        val path = asked.split(' ').getOrElse(1) { "/" }
        // A button without fields leaves an empty "?" behind.
        val last = path.removeSuffix("?")
        val name = URLDecoder.decode(last.substringAfter('=', last.substringAfterLast('/')).replace('-', ' '), "UTF-8").trim()
        val (kind, body) = when {
            path == "/" -> HTML to page("Recipes", search("") + list(all()))

            path.startsWith("/search") -> {
                done("searched $name")
                val found = all().filter { name.lowercase() in it.lowercase() }
                HTML to page("Results for $name", search(name) + "<p>${found.size} recipes</p>" + list(found))
            }

            path.startsWith("/dish/") -> {
                done("read $name")
                val keep = "<form action=\"/keep/${link(name)}\"><button>Keep this recipe</button></form>"
                HTML to page(name, "<p>Takes half an hour. Good for four people.</p>$keep")
            }

            path.startsWith("/keep/") -> {
                done("kept $name")
                HTML to page(name, "<p>It is in your cookbook now.</p>")
            }

            path == "/podcast.xml" -> "application/rss+xml" to podcast()

            path.endsWith(".wav") -> "audio/x-wav" to sound()

            else -> null to "Nothing here".toByteArray()
        }
        val out = ByteArrayOutputStream()
        out.write("HTTP/1.1 ${if (kind == null) "404 Not Found" else "200 OK"}\r\n".toByteArray())
        out.write("Content-Type: ${kind ?: "text/plain"}\r\nContent-Length: ${body.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".toByteArray())
        if (!asked.startsWith("HEAD")) out.write(body)
        s.getOutputStream().apply { write(out.toByteArray()) }.flush()
    }

    private fun line(from: InputStream): String? {
        val b = StringBuilder()
        while (true) {
            when (val c = from.read()) {
                -1 -> return b.toString().ifEmpty { null }
                '\n'.code -> return b.toString()
                '\r'.code -> Unit
                else -> b.append(c.toChar())
            }
        }
    }

    @Synchronized
    private fun done(what: String) = File(FOLDER, "done").appendText("$what\n")

    private const val HTML = "text/html; charset=utf-8"

    private fun link(name: String) = name.replace(' ', '-')

    private fun search(word: String) =
        """<form action="/search"><input type="search" name="q" placeholder="Search recipes" value="$word"><button>Search</button></form>"""

    private fun list(names: List<String>) = names.joinToString("", "<ul>", "</ul>") { """<li><a href="/dish/${link(it)}">$it</a></li>""" }

    private fun page(title: String, body: String): ByteArray = """
        <!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
        <title>$title</title><style>body{font:18px sans-serif;margin:16px} input,button{font:inherit;padding:8px;margin:4px 0} li{padding:12px 0}</style>
        </head><body><h1>$title</h1>$body<p><a href="/">All recipes</a></p></body></html>
    """.trim().toByteArray()

    private val episodes = listOf("Bees in winter", "Planting bulbs", "The first frost")

    private fun podcast(): ByteArray = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0"><channel><title>Garden Radio</title><link>$HOME</link><description>A made-up podcast.</description><language>en</language>
        ${
        episodes.mapIndexed { i, e ->
            """<item><title>$e</title><guid>garden-$i</guid><pubDate>${"Mon, %02d Dec 2026 08:00:00 GMT".format(21 - 7 * i)}</pubDate>
            <description>$e.</description><enclosure url="${HOME}garden-$i.wav" length="${sound().size}" type="audio/x-wav"/></item>"""
        }.joinToString("\n")
    }
        </channel></rss>
    """.trim().toByteArray()

    /** Three minutes of a quiet hum. */
    private fun sound(): ByteArray {
        val rate = 8_000
        val n = rate * 180
        val b = ByteBuffer.allocate(WAV_HEAD + n).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(WAV_HEAD - 8 + n).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        b.putInt(rate).putInt(rate).putShort(1).putShort(8).put("data".toByteArray()).putInt(n)
        val wave = ByteArray(rate) { (128 + 20 * sin(2 * PI * 220 * it / rate)).toInt().toByte() }
        for (i in 0 until n) b.put(wave[i % rate])
        return b.array()
    }

    private const val WAV_HEAD = 44
}
