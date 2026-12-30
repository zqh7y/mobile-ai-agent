package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Between
import com.zqh7y.showonce.look.Card
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Icon
import com.zqh7y.showonce.look.LinkLine
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Mood
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Pick
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Segments
import com.zqh7y.showonce.look.SlimeView
import com.zqh7y.showonce.look.SwitchLine
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.comesIntoSight
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Theme
import com.zqh7y.showonce.pen.Ink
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
    WholePage(bottom = { Circled(stringResource(R.string.page_back), press = back) }) {
        Title(stringResource(R.string.settings_title))
        Air(18.dp)
        Card {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                SlimeView(if (isOn) Mood.LOOKS else Mood.SLEEPS, 58.dp, bare = true, color = if (isOn) Look.ink.slime else Ink.SOFT_NIGHT)
                SwitchLine(null, stringResource(R.string.settings_works), stringResource(R.string.settings_works_note), isOn, change = turn)
            }
        }
        Card {
            val phone = stringResource(R.string.settings_like_phone)
            val looks = listOf(
                Theme.PHONE to phone,
                Theme.LIGHT to stringResource(R.string.settings_light),
                Theme.DARK to stringResource(R.string.settings_dark),
            )
            Segments(Icon.LOOK, stringResource(R.string.settings_look), looks, now.theme) { change(now.copy(theme = it)) }
            // Every language in its own words, so that everybody finds the way back.
            val all = listOf(
                Language.PHONE to phone,
                Language.ENGLISH to stringResource(R.string.settings_english),
                Language.RUSSIAN to stringResource(R.string.settings_russian),
            )
            Segments(Icon.LANGUAGE, stringResource(R.string.settings_language), all, now.language) { change(now.copy(language = it)) }
        }
        Card {
            val all = listOf(
                Speed.CAREFUL to stringResource(R.string.settings_careful),
                Speed.NORMAL to stringResource(R.string.settings_normal),
                Speed.FAST to stringResource(R.string.settings_fast),
            )
            Segments(Icon.SPEED, stringResource(R.string.settings_speed), all, now.speed) { change(now.copy(speed = it)) }
            Between()
            SwitchLine(Icon.BUZZ, stringResource(R.string.settings_vibration), null, now.vibrate) { change(now.copy(vibrate = it)) }
        }
        Card {
            if (canLock || now.appLock) {
                SwitchLine(Icon.LOCK, stringResource(R.string.settings_lock), stringResource(R.string.settings_lock_note), now.appLock) {
                    change(now.copy(appLock = it))
                }
                Between()
            }
            LinkLine(Icon.NEVER, stringResource(R.string.settings_no_touch), stringResource(R.string.settings_no_touch_note)) { go(Page.NO_TOUCH) }
        }
        Card {
            LinkLine(Icon.SAVE, stringResource(R.string.settings_save)) { go(Page.SAVE) }
            Between()
            LinkLine(Icon.LOAD, stringResource(R.string.settings_load)) { go(Page.LOAD) }
        }
        Card {
            LinkLine(Icon.EYE, stringResource(R.string.settings_what_i_see)) { go(Page.WHAT_I_SEE) }
            Between()
            LinkLine(Icon.LOCK, stringResource(R.string.settings_privacy)) { go(Page.PRIVACY) }
            Between()
            LinkLine(Icon.PAPER, stringResource(R.string.settings_terms)) { go(Page.TERMS) }
            Between()
            LinkLine(Icon.PERSON, stringResource(R.string.settings_accessibility)) { go(Page.ACCESSIBILITY) }
            Between()
            LinkLine(Icon.PAPER, stringResource(R.string.settings_licences)) { go(Page.LICENCES) }
        }
        Card {
            LinkLine(Icon.LETTER, stringResource(R.string.settings_contact)) { go(Page.CONTACT) }
            Between()
            LinkLine(Icon.WRONG, stringResource(R.string.settings_report)) { go(Page.REPORT) }
        }
        Card {
            LinkLine(Icon.BIN, stringResource(R.string.settings_delete), stringResource(R.string.settings_delete_note)) { asking = !asking }
            if (notDeleted) Writing(stringResource(R.string.settings_delete_not), Type.SAYS, Modifier.comesIntoSight().padding(bottom = Look.near))
            if (asking) {
                Writing(stringResource(R.string.settings_delete_q), Type.SAYS, Modifier.padding(bottom = 4.dp))
                Choices(Modifier.comesIntoSight().padding(bottom = 6.dp)) {
                    Circled(stringResource(R.string.settings_delete_yes), acts = true) {
                        asking = false
                        deleteAll()
                    }
                    Circled(stringResource(ServiceR.string.choice_no)) { asking = false }
                }
            }
        }
        Air()
        Note(stringResource(R.string.settings_version, stringResource(R.string.app_name), version))
        Air(4.dp)
        Note(rights)
    }
}
