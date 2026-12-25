package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Pick
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.comesIntoSight
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Theme
import com.zqh7y.showonce.service.R as ServiceR

/**
 * Plain lines. Everything counts at once, there is no "Save".
 * @param rights whose app this is: "© 2026 ...".
 * @param isOn the phone lets the app watch and work.
 * @param notDeleted the phone didn't let go of something the last time.
 * @param canLock the phone has a screen lock that can be asked for.
 * @param asks only for pictures of the page: the question about deleting everything is open.
 */
@Composable
fun SettingsPage(
    now: Settings,
    version: String,
    rights: String,
    canLock: Boolean,
    asks: Boolean = false,
    isOn: Boolean = true,
    notDeleted: Boolean = false,
    turn: (Boolean) -> Unit = {},
    change: (Settings) -> Unit,
    go: (Page) -> Unit,
    deleteAll: () -> Unit,
    back: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(asks) }
    val yes = stringResource(R.string.settings_on)
    val no = stringResource(R.string.settings_off)
    WholePage(bottom = { Circled(stringResource(R.string.page_back), press = back) }) {
        Title(stringResource(R.string.settings_title))
        Setting(R.string.settings_works, R.string.settings_works_note) { Pick(listOf(true to yes, false to no), isOn, choose = turn) }
        Setting(R.string.settings_language) {
            // Every language in its own words, so that everybody finds the way back.
            val all = listOf(
                Language.PHONE to stringResource(R.string.settings_like_phone),
                Language.ENGLISH to stringResource(R.string.settings_english),
                Language.RUSSIAN to stringResource(R.string.settings_russian),
            )
            Pick(all, now.language) { change(now.copy(language = it)) }
        }
        Setting(R.string.settings_look) {
            val all = listOf(
                Theme.PHONE to stringResource(R.string.settings_like_phone),
                Theme.LIGHT to stringResource(R.string.settings_light),
                Theme.DARK to stringResource(R.string.settings_dark),
            )
            Pick(all, now.theme) { change(now.copy(theme = it)) }
        }
        Setting(R.string.settings_speed) {
            val all = listOf(
                Speed.CAREFUL to stringResource(R.string.settings_careful),
                Speed.NORMAL to stringResource(R.string.settings_normal),
                Speed.FAST to stringResource(R.string.settings_fast),
            )
            Pick(all, now.speed) { change(now.copy(speed = it)) }
        }
        Setting(R.string.settings_vibration) { Pick(listOf(true to yes, false to no), now.vibrate) { change(now.copy(vibrate = it)) } }
        if (canLock || now.appLock) {
            Setting(R.string.settings_lock, R.string.settings_lock_note) {
                Pick(listOf(true to yes, false to no), now.appLock) { change(now.copy(appLock = it)) }
            }
        }
        Setting(R.string.settings_no_touch, R.string.settings_no_touch_note) {
            Choices { Circled(stringResource(R.string.settings_choose)) { go(Page.NO_TOUCH) } }
        }
        Setting(R.string.settings_file, R.string.settings_file_note) {
            Choices {
                Circled(stringResource(R.string.settings_save)) { go(Page.SAVE) }
                Circled(stringResource(R.string.settings_load)) { go(Page.LOAD) }
            }
        }
        Setting(R.string.settings_read) {
            Choices {
                Circled(stringResource(R.string.settings_what_i_see)) { go(Page.WHAT_I_SEE) }
                Circled(stringResource(R.string.settings_privacy)) { go(Page.PRIVACY) }
                Circled(stringResource(R.string.settings_terms)) { go(Page.TERMS) }
                Circled(stringResource(R.string.settings_accessibility)) { go(Page.ACCESSIBILITY) }
                Circled(stringResource(R.string.settings_licences)) { go(Page.LICENCES) }
            }
        }
        Setting(R.string.settings_help) {
            Choices {
                Circled(stringResource(R.string.settings_contact)) { go(Page.CONTACT) }
                Circled(stringResource(R.string.settings_report)) { go(Page.REPORT) }
            }
        }
        Setting(R.string.settings_delete, R.string.settings_delete_note) {
            if (notDeleted) Says(stringResource(R.string.settings_delete_not), Modifier.comesIntoSight().padding(bottom = Look.near))
            if (asking) {
                Says(stringResource(R.string.settings_delete_q), Modifier.padding(bottom = Look.near))
                Choices {
                    Circled(stringResource(R.string.settings_delete_yes)) {
                        asking = false
                        deleteAll()
                    }
                    Circled(stringResource(ServiceR.string.choice_no)) { asking = false }
                }
            } else {
                Choices { Circled(stringResource(R.string.settings_delete_word)) { asking = true } }
            }
        }
        Air()
        Note(stringResource(R.string.settings_version, stringResource(R.string.app_name), version))
        Air(4.dp)
        Note(rights)
    }
}

@Composable
private fun Setting(name: Int, note: Int? = null, what: @Composable () -> Unit) {
    Air()
    Column(Modifier.padding(Look.sides)) {
        Writing(stringResource(name), Type.SAYS)
        if (note != null) Writing(stringResource(note), Type.NOTE, color = Look.ink.soft)
        Air(Look.gap)
        what()
    }
}
