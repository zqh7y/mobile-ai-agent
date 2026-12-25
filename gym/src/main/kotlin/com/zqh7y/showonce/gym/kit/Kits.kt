package com.zqh7y.showonce.gym.kit

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import com.zqh7y.showonce.gym.Kit
import com.zqh7y.showonce.gym.kit.canvas.CanvasKit
import com.zqh7y.showonce.gym.kit.compose.ComposeKit
import com.zqh7y.showonce.gym.kit.views.ViewsKit
import com.zqh7y.showonce.gym.kit.web.WebKit
import com.zqh7y.showonce.gym.page.Look
import java.util.Locale

internal fun makeKit(kit: Kit, base: Context, look: Look, desk: Desk, tellsTags: Boolean): GymKit {
    val context = themed(base, look)
    return when (kit) {
        Kit.VIEWS -> ViewsKit(context, look, desk)
        Kit.COMPOSE -> ComposeKit(context, look, desk, tellsTags)
        Kit.WEB -> WebKit(context, look, desk, tidy = tellsTags)
        Kit.CANVAS -> CanvasKit(context, look, desk)
    }
}

/** Colours, text size and direction of the page, whatever the phone itself is set to. */
private fun themed(base: Context, look: Look): Context {
    val phone = base.resources.configuration
    val changed = Configuration()
    // The text size of the phone stays when the test doesn't ask for another one.
    if (look.textScale != 1f) changed.fontScale = look.textScale
    val night = if (look.dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    changed.uiMode = phone.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or night
    changed.setLayoutDirection(if (look.rtl) Locale.forLanguageTag("he") else Locale.ENGLISH)
    val theme =
        if (look.dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar
    return ContextThemeWrapper(base, theme).apply { applyOverrideConfiguration(changed) }
}
