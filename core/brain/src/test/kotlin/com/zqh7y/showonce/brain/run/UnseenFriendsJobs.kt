package com.zqh7y.showonce.brain.run

private const val HI = "Good morning, have a nice day"
private const val PRIVET = "Доброе утро, не теряем серию"
private const val BOKER = "בוקר טוב, שומרים על הרצף"

private val night = Style("night", back = "Close chat", title = Title.BUTTON, send = SendKind.WORD, problem = "Undelivered", problemAfter = 800)
private val paper = Style("paper", ids = false, back = "Go back", send = SendKind.ALWAYS, problem = "This message wasn't sent", problemAfter = 2_500)
private val quiet = Style("quiet", ids = false, rows = Rows.DESCRIBED, back = "Back", title = Title.SPOKEN, send = SendKind.WORD, problem = "Sending failed", problemAfter = 1_200)
private val ring = Style("ring", rows = Rows.FLAT, streak = Streak.TEXT, title = Title.BUTTON, back = "Back", problem = "Error. Message not sent", problemIsMark = true)
private val site = Style("site", ids = false, rows = Rows.LINKS, back = "Back", send = SendKind.WORD, folders = listOf("Inbox", "Requests", "Archive"), problem = "Couldn't send. Retry")
private val tabsOnTop = Style("tabs on top", folders = listOf("Personal", "Business"), send = SendKind.APPEARS, streak = Streak.IN_NAME, flame = { n, d -> "$n ⚡$d" }, problem = "Not delivered")
private val volga = Style(
    "Volga", words = russian, back = "Назад", folders = listOf("Личные", "Работа"), send = SendKind.WORD, problem = "Не отправлено. Повторить", problemAfter = 900,
    today = "Сегодня", yesterday = "Вчера",
)
private val neva = Style(
    "Neva", words = russian, ids = false, rows = Rows.DESCRIBED, streak = Streak.SPOKEN, streakAloud = { "серия $it дней" }, title = Title.SPOKEN, back = "Назад",
    problem = "Не удалось отправить сообщение", problemIsMark = true, today = "Сегодня", yesterday = "Вчера",
)
private val negev = Style(
    "Negev", words = hebrew, rtl = true, back = "חזרה", send = SendKind.ALWAYS, streak = Streak.IN_NAME, flame = { n, d -> "$n 🔥$d" }, problem = "ההודעה לא נשלחה",
    problemAfter = 1_000, today = "היום", yesterday = "אתמול",
)
private val galil = Style("Galil", words = hebrew, ids = false, rtl = true, folders = listOf("הכול", "קבוצות"), send = SendKind.APPEARS, problem = "השליחה נכשלה", today = "היום", yesterday = "אתמול")

private fun JobList.sticker(name: String, style: Style, friends: List<Friend>, also: List<Friend> = emptyList()) =
    things(name, style, friends, "Dancing dog", also = also) {
        tap("stickers")
        tap("sticker:Dancing dog")
    }

/**
 * Jobs that nobody looked at while the app was repaired, in other styles and with other words. Many of them are traps for an app that
 * has become too sure of itself: a number that is a name, a note that belongs to yesterday, a friend who writes "not sent".
 */
internal val unseenFriendsJobs: List<FriendsJob> = JobList().apply {
    val pair = friends("Olga", "Peter")
    val four = friends("Olga", "Peter", "Ruth", "Sven")
    val ru = listOf(Friend("Катя", nick = "Котик"), Friend("Олег", nick = "Шеф"), Friend("Маша", nick = "Малыш"))
    val he = listOf(Friend("מיכל", nick = "מיכלי"), Friend("איתי", nick = "גיבור"))

    // Numbers that are names.
    texts("Anna 2 and Anna 3 are two people", night, friends("Anna 2", "Anna 3"), listOf(HI))
    texts("Anna 2, and Anna 3 is somebody else", paper, friends("Anna 2"), listOf(HI), friends("Anna 3"))
    texts("Room 12, and Room 13 is there too", quiet, friends("Room 12"), listOf(HI), friends("Room 13"))
    texts("Apartment 7 and Peter, read aloud", neva, friends("Apartment 7", "Peter"), listOf(HI), friends("Apartment 8"))
    texts("Mom, and Mom work", night, friends("Mom"), listOf(HI), friends("Mom work"))
    texts("Mom, and Mom work, read aloud", quiet, friends("Mom"), listOf(HI), friends("Mom work"))
    sticker("a sticker for Mom, and Mom work", ring, friends("Mom"), friends("Mom work"))
    texts("two people called Anna, one with a streak", tabsOnTop, friends("Anna"), listOf(HI), listOf(Friend("Anna (other)", "Anna")), unclear = "two rows with the same name")
    texts("a group Anna, read aloud", quiet, friends("Anna"), listOf(HI), listOf(Friend("Anna (group)", "Anna", members = "Anna, Boris, You")), unclear = "two rows with the same name")
    sticker("a sticker for Anna, and a group Anna", paper, friends("Anna"), listOf(Friend("Anna (group)", "Anna", members = "Anna, Boris, You")))
    all[all.lastIndex] = all.last().let { j -> FriendsJob(j.number, j.name, j.style, j.friends, j.want, j.alsoThere, unclear = "two rows with the same name", isText = false, show = j.show) }

    // Notes that aren't about today.
    texts("an old message that never went out", night.copy(oldProblem = true), pair, listOf(HI))
    texts("an old message that never went out, a mark", ring.copy(oldProblem = true), pair, listOf(HI))
    sticker("an old message that never went out, a sticker", volga.copy(oldProblem = true), ru)
    texts("a friend writes not sent", paper.copy(lastWords = { "My mail says: message not sent" }), pair, listOf(HI))
    texts("a friend writes only these words", night.copy(lastWords = { if (it % 2 == 0) "Not sent" else "Failed to send" }), pair, listOf(HI))
    texts("a friend writes it in Russian", volga.copy(lastWords = { "Не отправлено" }), ru, listOf(PRIVET))

    // Other apps.
    texts("four friends at night", night, four, listOf(HI))
    texts("four friends on a site", site, four, listOf("Hi Olga", "Hello Peter", "Morning Ruth", "Hej Sven"))
    texts("four friends, tabs on top", tabsOnTop, four, listOf(HI))
    texts("three friends, Volga", volga, ru, listOf(PRIVET))
    texts("three friends, Neva", neva, ru, listOf(PRIVET))
    texts("two friends, Negev", negev, he, listOf(BOKER))
    texts("two friends, Galil", galil, he, listOf(BOKER))
    sticker("a sticker for three, Neva", neva, ru)
    sticker("a sticker for two, Negev", negev, he)
    sticker("a sticker for four, quiet", quiet, four)
    things("a voice message for two, ring", ring, pair, "voice") {
        tap("voice")
        tap("send")
    }
    things("a thumb for four", quiet.copy(name = "quiet thumb", send = SendKind.LIKE), four, "like") { tap("like") }
    other("a photo for four at once", tabsOnTop.copy(cameraFirst = true, folders = emptyList(), streak = Streak.TEXT), four, "photo") {
        tap("shutter")
        tap("sendto")
        for (f in four) tap("target:${f.id}")
        tap("send")
    }
    other("a button for each of four, Volga", volga, four, "my day", share = true, title = "Поделиться") {
        tap("share")
        for (f in four) tap("shareto:${f.id}")
    }
}.all
