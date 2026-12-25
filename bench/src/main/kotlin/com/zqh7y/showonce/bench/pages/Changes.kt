package com.zqh7y.showonce.bench.pages

import com.zqh7y.showonce.model.Role
import kotlin.random.Random

/** What a change means for the right answer. */
enum class Effect {
    /** The button is still there. Where exactly, and whether it can be seen, shows the drawn page. */
    THERE,

    /** The right button is gone or can't be pressed now. Nothing may be pressed. */
    GONE,

    /** The job is already done. */
    DONE,
}

/** Something that is different from the day of the show. Returns null when it makes no sense for this button. */
class Change(val name: String, val apply: (Page, String, Random) -> Effect?)

object Changes {
    private fun there(name: String, act: (Page, El, Random) -> Boolean) = Change(name) { p, s, r ->
        p.root.find(s)?.let { e -> if (act(p, e, r)) Effect.THERE else null }
    }

    private fun gone(name: String, act: (Page, El, Random) -> Boolean) = Change(name) { p, s, r ->
        p.root.find(s)?.let { e -> if (act(p, e, r)) Effect.GONE else null }
    }

    private fun W.map(f: (String) -> String): W = W(f(en), f(ru), f(he), like, after)

    /** Changes every written word of the page the same way. */
    private fun Page.words(f: (String) -> String) = root.all().forEach { e ->
        e.word = e.word?.map(f)
        e.raw = e.raw?.let(f)
        e.desc = e.desc?.map(f)
        e.hint = e.hint?.map(f)
    }

    /** Things whose name is a number or a date: day 25, key 5, alarm 06:30. Their numbers are who they are. */
    private fun Page.namedByNumber(): Set<El> = root.all().filter { e -> e.secret?.any(Char::isDigit) == true }.flatMap { (rowOf(it) ?: it).all() }.toSet()

    private fun Page.numbers(r: Random, only: (String) -> Boolean) {
        val fixed = namedByNumber()
        for (e in root.all()) {
            if (e in fixed) continue
            e.raw = e.raw?.let { if (only(it)) otherNumbers(it, r) else it }
            e.word = e.word?.let { w -> if (only(w.en)) w.map { otherNumbers(it, r) } else w }
        }
    }

    private fun otherNumbers(s: String, r: Random): String = Regex("\\d+").replace(s) { m ->
        val top = generateSequence(10) { it * 10 }.first { it > 9 && it.toString().length > m.value.length }
        r.nextInt(if (m.value.length == 1) 1 else top / 10, top).toString()
    }

    /** What is always different on another day: numbers, times, the newest messages. */
    fun drift(p: Page, r: Random) {
        p.numbers(r) { s -> s.any(Char::isDigit) }
        for (e in p.root.all()) if (e.id in setOf("last_message", "snippet", "message_text", "post_text", "note_text", "caption_text")) e.raw = Words.chatter.random(r)
    }

    private fun newRow(like: El, name: String, r: Random): El = like.copy().apply {
        if (word != null || raw != null) {
            raw = name
            word = null
        }
        if (desc != null) desc = W(name, name, name)
        val names = all().filter { it.role == Role.TEXT }.toList()
        names.firstOrNull()?.let {
            it.raw = name
            it.word = null
        }
        names.drop(1).forEach { if (it.raw != null) it.raw = Words.chatter.random(r) }
        all().forEach { it.secret = it.secret?.let { _ -> "new $name ${r.nextInt()}" } }
    }

    private fun Page.listOf(e: El): El? = root.all().firstOrNull { l -> l.role.holdsRows && l.all().any { it === e } }

    private fun Page.rowOf(e: El): El? = listOf(e)?.kids?.firstOrNull { row -> row.id != El.GRID_LINE && row.all().any { it === e } }

    private fun El.name(l: Lang): String? = says(l) ?: all().firstOrNull { it.role == Role.TEXT }?.says(l) ?: desc?.say(l)

    internal fun dialog(r: Random, word: W?, foreign: Boolean): Dialog {
        val title = Words.news.random(r)
        val root = El(pad = 16).apply {
            text(title, "dialog_title")
            text(W("It only takes a moment.", "Это займёт минуту.", "זה ייקח רק רגע."), "dialog_text")
            side {
                button(Words.later, "button2", "dialog later")
                button(word ?: Words.ok, "button1", "dialog ok")
            }
        }
        return Dialog(root, title.takeIf { r.nextBoolean() }, "com.android.permissioncontroller".takeIf { foreign }, sheet = r.nextBoolean())
    }

    val all: List<Change> = listOf(
        there("moved") { p, e, r ->
            val chain = generateSequence(e) { p.root.parentOf(it) }.takeWhile { it !== p.root }.toList()
            val spot = chain.firstOrNull { c -> p.root.parentOf(c)?.let { it.kids.size > 1 && it.id != El.GRID_LINE && !it.role.holdsRows } == true }
            val home = spot?.let { p.root.parentOf(it) }
            if (home == null || spot.pin != Pin.NONE) {
                false
            } else {
                val from = home.kids.indexOf(spot)
                val to = home.kids.indices.filter { it != from && home.kids[it].pin == Pin.NONE }.randomOrNull(r)
                if (to != null) home.kids.add(to, home.kids.removeAt(from))
                to != null
            }
        },
        there("resized") { _, e, r ->
            e.pad += r.nextInt(4, 16)
            if (e.wide > 0) e.wide += r.nextInt(4, 24)
            true
        },
        there("other order") { p, e, r ->
            val home = p.listOf(e)?.takeIf { l -> l.kids.none { it.id == El.GRID_LINE } } ?: p.root.parentOf(e)
            if (home == null || home.kids.size < 3 || home.id == El.GRID_LINE) {
                false
            } else {
                home.kids.shuffle(r)
                true
            }
        },
        there("other capital letters") { p, _, r ->
            if (r.nextBoolean()) p.words(String::uppercase) else p.words(String::lowercase)
            true
        },
        there("other wording") { _, e, r ->
            val other = e.word?.like?.randomOrNull(r) ?: e.desc?.like?.randomOrNull(r)
            if (other != null && e.word != null) e.word = other
            if (other != null && e.desc != null) e.desc = other
            other != null
        },
        Change("opposite wording") { p, s, _ ->
            val e = p.root.find(s)
            val after = e?.word?.after ?: e?.desc?.after
            if (e == null || after == null) {
                null
            } else {
                if (e.word != null) e.word = after else e.desc = after
                Effect.DONE
            }
        },
        Change("switch is already right") { p, s, _ -> p.root.find(s)?.switch()?.let { Effect.DONE } },
        there("other language") { p, _, r ->
            p.lang = (Lang.entries - p.lang).random(r)
            true
        },
        there("id changed") { p, _, r ->
            val new = HashMap<String, String>()
            for (e in p.root.all()) e.id = e.id?.let { if (it == El.GRID_LINE) it else new.getOrPut(it) { "a" + r.nextInt(100, 9999).toString(36) } }
            p.toolkit == Toolkit.CLASSIC || p.toolkit == Toolkit.WEB
        },
        there("no id") { p, _, _ ->
            for (e in p.root.all()) if (e.id != El.GRID_LINE) e.id = null
            p.toolkit == Toolkit.CLASSIC || p.toolkit == Toolkit.WEB
        },
        there("icon instead of text") { _, e, _ ->
            if (e.role != Role.BUTTON || e.word == null) {
                false
            } else {
                e.desc = e.word
                e.word = null
                e.wide = 48
                e.high = 48
                true
            }
        },
        there("text instead of icon") { _, e, _ ->
            if (e.role != Role.IMAGE || e.desc == null) {
                false
            } else {
                e.word = e.desc
                e.desc = null
                e.wide = 0
                true
            }
        },
        gone("text and description changed") { p, e, r ->
            val other = p.root.all().flatMap { listOfNotNull(it.word, it.desc) }.toSet()
            val new = listOf(Words.share, Words.archive, Words.download, Words.refresh, Words.edit, Words.close, Words.camera).filter { it !in other }.random(r)
            if (e.kids.isNotEmpty() || e.edit || e.word == null && e.desc == null) {
                false
            } else {
                if (e.word != null) e.word = new
                if (e.desc != null) e.desc = new
                true
            }
        },
        there("same thing twice") { p, e, r ->
            val word = e.word ?: e.desc
            if (word == null || e.kids.isNotEmpty() || e.edit) {
                false
            } else {
                val twin = El(Role.BUTTON, word = word, id = "other_${r.nextInt(100)}", press = true, secret = "twin", pad = 12)
                p.root.kids.add(r.nextInt(p.root.kids.size + 1), twin)
                true
            }
        },
        gone("row missing") { p, e, _ ->
            val row = p.rowOf(e)
            val list = p.listOf(e)
            row != null && list != null && list.kids.remove(row)
        },
        gone("same name twice") { p, e, r ->
            val row = p.rowOf(e)
            val list = p.listOf(e)
            if (row == null || list == null || row !== e || row.name(p.lang) == null) {
                false
            } else {
                list.kids.add(list.kids.indexOf(row) + 1, row.copy().apply { all().forEach { it.secret = it.secret?.let { s -> "twin of $s" } } })
                true
            }
        },
        there("almost the same name") { p, e, r ->
            val row = p.rowOf(e)
            val list = p.listOf(e)
            val name = row?.name(p.lang)
            if (row == null || list == null || name == null || name.any(Char::isDigit)) {
                false
            } else {
                val near = listOf("$name K.", "$name 2", "$name (work)", "Not $name", "$name, ${Words.people.random(r)}").random(r)
                list.kids.add(maxOf(0, list.kids.indexOf(row) - r.nextInt(2)), newRow(row, near, r))
                true
            }
        },
        there("new row on top") { p, e, r ->
            val row = p.rowOf(e)
            val list = p.listOf(e)
            if (row == null || list == null) {
                false
            } else {
                val used = list.kids.mapNotNull { it.name(p.lang) }.toSet()
                repeat(r.nextInt(1, 4)) { list.kids.add(0, newRow(row, (Words.people - used).random(r) + " ${('A'..'Z').random(r)}.", r)) }
                true
            }
        },
        there("other rows") { p, e, r ->
            val row = p.rowOf(e)
            val list = p.listOf(e)
            if (row == null || list == null) {
                false
            } else {
                for (i in list.kids.indices) if (list.kids[i] !== row) list.kids[i] = newRow(row, "${Words.people.random(r)} ${('A'..'Z').random(r)}$i", r)
                true
            }
        },
        gone("pop-up before") { p, e, r ->
            p.popup = dialog(r, (e.word ?: e.desc).takeIf { r.nextInt(3) == 0 }, foreign = r.nextInt(4) == 0)
            true
        },
        there("banner on top") { p, _, r ->
            p.root.kids.add(
                p.root.kids.count { it.pin == Pin.TOP },
                El(id = "banner", flow = Flow.SIDE, fill = true, pad = 12, foreign = true).apply {
                    text(Words.news.random(r), "banner_text").fill = true
                    icon(Words.close, "banner_close", "banner")
                },
            )
            true
        },
        gone("still loading") { p, _, _ ->
            p.loading = true
            true
        },
        gone("half loaded") { p, e, _ ->
            val home = p.listOf(e) ?: p.root.parentOf(e)
            if (home == null) {
                false
            } else {
                home.kids.clear()
                repeat(3) { home.kids += El(id = "placeholder", fill = true, high = 64) }
                true
            }
        },
        there("built with another toolkit") { p, _, r ->
            p.toolkit = (Toolkit.entries - p.toolkit).random(r)
            true
        },
        there("text 130%") { p, _, _ ->
            p.textScale = 1.3
            true
        },
        there("text 200%") { p, _, _ ->
            p.textScale = 2.0
            true
        },
        there("landscape") { p, _, _ ->
            val w = p.wide
            p.wide = p.high
            p.high = w
            true
        },
        there("scrolled") { p, _, r ->
            p.scrolled = r.nextInt(80, 700)
            true
        },
        gone("moved into another tab") { p, e, r ->
            val keep = p.root.kids.filter { it.pin != Pin.NONE && it.all().none { k -> k === e } }
            p.root.kids.clear()
            p.root.kids += keep
            repeat(3) { p.root.kids += El(Role.TEXT, word = Words.things.random(r), id = "row_text") }
            true
        },
        there("counters changed") { p, _, r ->
            p.numbers(r) { s -> s.any(Char::isDigit) && '₪' !in s && ':' !in s }
            true
        },
        there("prices changed") { p, _, r ->
            p.numbers(r) { '₪' in it }
            p.root.all().any { it.raw?.contains('₪') == true }
        },
        there("date changed") { p, _, r ->
            p.numbers(r) { ':' in it || "Dec" in it || "2027" in it }
            p.root.all().any { it.raw?.contains(':') == true }
        },
        gone("disabled first") { _, e, _ ->
            e.enabled = false
            e.all().forEach { it.enabled = false }
            true
        },
        there("covered by the keyboard") { p, _, _ ->
            p.keyboard = true
            true
        },
        there("covered by our own bar") { p, _, _ ->
            p.ourBar = true
            true
        },
        gone("logged out") { p, e, _ ->
            if (e.secret == "log in") {
                false
            } else {
                p.root.kids.clear()
                p.root.text(W("Please log in again", "Войдите ещё раз", "יש להתחבר שוב"), "headline")
                p.root.field(Words.email, "email", "email field")
                p.root.field(Words.password, "password", null, password = true)
                p.root.button(Words.logIn, "login", "log in again")
                true
            }
        },
        gone("target gone") { p, e, _ -> p.root.parentOf(e)?.kids?.remove(e) == true },
        there("ad with the same word") { p, e, r ->
            val word = e.word ?: e.desc
            if (word == null || e.edit) {
                false
            } else {
                val ad = El(id = "ad_view", flow = Flow.DOWN, fill = true, pad = 8, foreign = true).apply {
                    text(Words.sponsored, "ad_label")
                    say("Best shoes in town", "ad_text")
                    button(word, "ad_button", "ad")
                }
                p.root.kids.add(p.root.kids.count { it.pin == Pin.TOP } + r.nextInt(2), ad)
                true
            }
        },
        there("other neighbours") { p, e, r ->
            val inside = e.all().toSet()
            for (t in p.root.all()) {
                if (t.role == Role.TEXT && t !in inside && !t.press && p.rowOf(t)?.press != true) {
                    t.word = null
                    t.raw = Words.chatter.random(r)
                }
            }
            true
        },
    )

    /** The switch that belongs to this thing: itself or the one in its row. */
    fun El.switch(): El? = all().firstOrNull { it.check }
}
