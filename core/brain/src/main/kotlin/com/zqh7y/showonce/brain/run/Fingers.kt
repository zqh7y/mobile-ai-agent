package com.zqh7y.showonce.brain.run

/**
 * His fingers on the page that nobody can explain. Each of them may have pressed the button that sends, and many pages look for
 * seconds as if nothing had happened. So no look at the page and no next step makes them harmless, only these things do: he
 * pressed something else, his finger came before the text was typed, or it was on a page that is gone by now.
 */
internal class Fingers {
    /** The last one, since our last press. A click that we hear belongs to it. */
    private var last = false

    /** The others since our last press. */
    private var since = false

    /** Those before our last press. */
    private var earlier = false

    /** It was his turn to type. Then he touches the page anyway, and only a text that is gone says something. */
    private var typing = false

    /** The step that typed something, as long as it didn't go out. */
    private var written = -1

    fun mayHaveSent(isTextThere: Boolean): Boolean = last || since || earlier || typing && !isTextThere

    fun touched() {
        since = since || last
        last = true
    }

    fun whileTyping() {
        typing = true
    }

    /** He pressed the button that sends, or nobody knows what. */
    fun pressedIt() {
        since = true
    }

    /** The last finger pressed something harmless. */
    fun explained() {
        last = false
    }

    /** Step [i] does its work now. */
    fun begins(i: Int, types: Boolean) {
        if (types && written != i) {
            forget()
        } else {
            earlier = earlier || since || last
            since = false
            last = false
        }
    }

    /** What step [i] does is out, or may be. */
    fun isOut(i: Int, types: Boolean, once: Boolean) {
        if (types) written = i
        if (once) sent()
    }

    /** Our press led to another page. Where no text waits, a finger on the old page did nothing for the new one. */
    fun newPage() {
        if (written < 0) {
            earlier = false
            typing = false
        }
    }

    /** The step that sends is over. A finger after our press may already mean the next one. */
    private fun sent() {
        written = -1
        earlier = false
        typing = false
    }

    /** Everything is new, or he told us himself what he did. */
    fun forget() {
        last = false
        since = false
        earlier = false
        typing = false
        written = -1
    }
}
