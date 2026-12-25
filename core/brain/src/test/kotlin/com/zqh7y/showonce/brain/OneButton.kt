package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.screen

/** What the guard says about one button on an ordinary page. */
internal fun ruleOf(word: String, title: String = "Page 4", app: String = "com.example.app", role: Role = Role.BUTTON): Rule? {
    var node = -1
    val page = screen(app, title = title) {
        text("Blue", id = "line")
        node = button(word, id = "main", role = role)
    }
    return Guard.press(Look(page), node)
}
