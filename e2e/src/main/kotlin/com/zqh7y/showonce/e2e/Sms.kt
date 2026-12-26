package com.zqh7y.showonce.e2e

import java.io.File

/**
 * The messages of the virtual phone. It only pretends to send them, nothing ever leaves it, and all the people are made up.
 * Writing needs `adb root`.
 */
object Sms {
    class Sent(val number: String, val text: String) {
        override fun toString() = "$number \"$text\""
    }

    /** Everything that went out or is on its way, the newest one first. This is the truth, whatever the app shows. */
    fun sent(): List<Sent> = all().filter { (type) -> type != INBOX && type != DRAFT }.map { (_, m) -> m }

    /** The numbers of everybody who ever wrote to us. */
    fun writers(): Set<String> = all().filter { (type) -> type == INBOX }.map { (_, m) -> m.number }.toSet()

    private fun all(): List<Pair<String, Sent>> = Phone.shell("content query --uri content://sms --projection type:address:body").lines().mapNotNull { l ->
        row.find(l)?.destructured?.let { (type, number, text) -> type to Sent(number, text) }
    }

    /** Somebody writes to us. */
    fun comes(number: String, text: String) = script(
        // Otherwise Android takes it and throws it away without a word.
        "appops set --uid 0 WRITE_SMS allow; content insert --uri content://sms/inbox --bind address:s:$number " +
            "--bind body:s:'$text' --bind date:l:${System.currentTimeMillis()} " +
            "--bind read:i:0 --bind type:i:1",
    ).also { said -> check(number in writers()) { "the message doesn't arrive: $said" } }

    fun rename(old: String, new: String) = script(
        "content update --uri content://com.android.contacts/data --bind data1:s:'$new' --where \"mimetype='vnd.android.cursor.item/name' AND data1='$old'\"",
    )

    fun add(name: String, number: String) = script(
        """
        content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n:
        id=${'$'}(content query --uri content://com.android.contacts/raw_contacts --projection _id --sort "_id DESC LIMIT 1" | sed 's/.*_id=//')
        content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:${'$'}id --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:'$name'
        content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:${'$'}id --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:'$number' --bind data2:i:2
        """.trimIndent(),
    ).also { said ->
        check(name in people()) {
            "$name isn't among the contacts: $said ${script("content query --uri content://com.android.contacts/contacts --projection display_name")}"
        }
    }

    fun remove(name: String) = script("content delete --uri content://com.android.contacts/raw_contacts --where \"display_name='$name'\"")

    /** Ten people who are always there, and what their numbers are. */
    val everybody: Map<String, String> = listOf(
        "Anna Adler", "Ben Baker", "Cleo Cruz", "Dana Dorn", "Emil Egger",
        "Anna Adams", "Finn Fox", "Gina Grant", "Hugo Hall", "Ida Ivers",
    ).withIndex().associate { (i, n) -> n to number(i + 1) }

    /** From the range that is kept free for films. */
    fun number(i: Int) = "+120255501%02d".format(i)

    /** Whoever is missing among the contacts comes, and everybody has written once. */
    fun everybodyIsThere() {
        val there = people()
        everybody.filterKeys { it !in there }.forEach { (n, number) -> add(n, number) }
        val wrote = writers()
        everybody.values.filter { it !in wrote }.forEach { comes(it, "Good morning") }
    }

    /** The names of all contacts. */
    fun people(): List<String> = contacts("1=1")

    /** The names of those with a star. */
    fun favourites(): List<String> = contacts("starred=1")

    fun forgetFavourites() = script("content update --uri content://com.android.contacts/contacts --bind starred:i:0").let { }

    private fun contacts(which: String): List<String> =
        script("content query --uri content://com.android.contacts/contacts --projection display_name --where \"$which\"").lines()
            .filter { NAME in it }.map { it.substringAfter(NAME).trim() }

    /** One command with quotes in it. Android's own way to run a command doesn't know them. */
    fun script(text: String): String {
        // What goes wrong in it is told, too.
        val f = File(Phone.results, "script.sh").apply { writeText("exec 2>&1\n$text") }
        return Phone.shell("sh ${f.path}")
    }

    private val row = Regex("type=(\\d+), address=(.*?), body=(.*)$")
    private const val NAME = "display_name="
    private const val INBOX = "1"
    private const val DRAFT = "3"
}
