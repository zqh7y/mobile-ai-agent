package com.zqh7y.showonce.brain

/** The chat is open, but nobody can write in it: "You blocked this contact", with "Unblock" in place of the field. */
internal object Blocked {
    private val words = WordList(
        "you blocked", "you have blocked", "you've blocked", "is blocked", "contact blocked", "tap to unblock", "you can't reply",
        "you can't send messages", "you can no longer send",
        "only admins can send", "you're no longer a member", "you are no longer a member",
        "вы заблокировали", "контакт заблокирован*", "пользователь заблокирован*", "вы не можете отправлять", "вы не можете писать", "только администраторы",
        "вы больше не участник", "вас исключили",
        "חסמת", "חסמתם", "איש הקשר חסום", "רק מנהלים", "אי אפשר לשלוח הודעות", "לא ניתן לשלוח הודעות", "אינך חבר*",
        "ви заблокували", "has bloqueado", "contacto bloqueado", "vous avez bloqué", "contact bloqué", "du hast diesen kontakt blockiert",
        "kontakt blockiert", "blockiert",
        "engellediniz", "hai bloccato", "zablokowałeś", "zablokowałaś",
    )

    fun isIt(look: Look): Boolean {
        val nodes = look.screen.nodes
        if (look.isLoading || nodes.any { it.editable && it.visible }) return false
        return nodes.indices.any { i ->
            look.visible(i) && look.rowOf(i) == null && (nodes[i].text ?: nodes[i].description).let { t ->
                words.matches(Clean.text(t)) || nodes[i].clickable && Label(t).reading.let { it.rest.isEmpty() && it.meanings == setOf(Meaning.UNBLOCK) }
            }
        }
    }
}
