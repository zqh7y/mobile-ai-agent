package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowKind

internal object SystemPlaces {
    val dialogs = setOf(
        "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.packageinstaller",
        "com.google.android.packageinstaller", "com.samsung.android.permissioncontroller", "com.miui.securitycenter",
        "com.lbe.security.miui", "com.android.vpndialogs", "com.android.companiondevicemanager",
    )
    val settings = setOf("com.android.settings", "com.samsung.accessibility", "com.google.android.settings.intelligence")

    /** Its bars and its own questions: "Allow USB debugging?", "Start casting?" */
    val thePhone = setOf("android", "com.android.systemui")

    /** A small window of the settings on top of another app: the phone asks something, and nobody showed that. */
    fun asksOnTop(screen: Screen, window: Int, pkg: String): Boolean {
        if (pkg !in settings) return false
        val w = screen.windows.getOrNull(window) ?: return false
        return w.box.area * 10 < screen.width.toLong() * screen.height * 9 &&
            screen.windows.any { it.kind == WindowKind.APP && it.packageName != null && it.packageName != pkg }
    }

    /**
     * Another app would get power over the phone here. The page of such an app is called like the app itself, so what is written
     * on it counts, too. But not its rows: on the first page "Accessibility" is one of them, and nothing there does any harm.
     */
    fun givesPower(look: Look, node: Int, said: List<String>): Boolean {
        if (said.any(::isPower)) return true
        val s = look.screen
        val isAllowed =
            look.stateHolder(node) == null && look.namesOf(node).any { t -> Label(t).reading.let { it.meanings == setOf(Meaning.ALLOW) && it.rest.isEmpty() } }
        return isAllowed || s.nodes.indices.any { i ->
            val n = s.nodes[i]
            n.window == s.nodes[node].window && !n.editable && look.visible(i) && look.pressable(i) == null && n.text?.let { isPower(Clean.text(it)) } == true
        }
    }

    private fun isPower(text: String): Boolean = dangerous.matches(text) || isOurs(text)

    /** "Do It For Me", "Stop Do It For Me?", but not "Prerunner". */
    private fun isOurs(text: String): Boolean {
        val own = Clean.text(Guard.ownName)
        if (own.isEmpty()) return false
        var at = text.indexOf(own)
        while (at >= 0) {
            val end = at + own.length
            if (text.getOrNull(at - 1)?.isLetterOrDigit() != true && text.getOrNull(end)?.isLetterOrDigit() != true) return true
            at = text.indexOf(own, end)
        }
        return false
    }

    val dangerous = WordList(
        "full control of", "control your device", "view and control", "observe your actions", "retrieve window content", "notification access", "notification listener", "device & app notifications",
        "display over other apps", "draw over other apps", "appear on top", "over other apps", "usage access", "usage data access", "special app access", "special access", "all files access",
        "modify system settings", "wireless debugging", "do not disturb access",
        "полный контроль", "полного контроля", "наблюдать за вашими действиями", "отслеживать ваши действия", "доступ к уведомлениям", "поверх других приложений", "поверх других окон",
        "поверх других",
        "доступ к истории использования", "доступ к данным об использовании", "доступ к статистике*", "специальный доступ", "доступ ко всем файлам", "изменение системных настроек",
        "שליטה מלאה", "גישה להתראות", "גישה אל התראות", "מעל אפליקציות אחרות", "גישה לנתוני שימוש", "גישה לנתוני השימוש", "גישה מיוחדת*", "גישה לכל הקבצים", "ניפוי באגים*",
        "повний контроль", "доступ до сповіщень", "поверх інших додатків", "поверх інших програм", "доступ до даних про використання", "спеціальний доступ",
        "vollständige kontrolle", "benachrichtigungszugriff", "über anderen apps", "nutzungsdatenzugriff", "spezieller app-zugriff", "control total", "acceso a notificaciones",
        "acceso a las notificaciones",
        "sobre otras aplicaciones", "acceso a datos de uso", "acceso especial*", "contrôle total", "accès aux notifications", "superposition aux autres applications",
        "accès aux données d'utilisation", "accès spécial*",
        "tam kontrol", "bildirim erişimi", "diğer uygulamaların üzerinde*", "kullanım erişimi", "özel uygulama erişimi",
        "accessibility", "device admin*", "unknown sources", "unknown apps", "developer options", "factory reset",
        "reset options", "erase all*", "usb debugging", "oem unlock*", "специальные возможности", "администратор* устройства",
        "неизвестн* источник*", "неизвестн* приложени*", "для разработчиков", "установка приложений из", "параметры разработчика",
        "невідом* джерел*", "спеціальні можливості", "для розробників", "אפליקציות לא מוכרות", "אפליקציות לא ידועות", "bedienungshilfen", "unbekannte* apps", "unbekannte* quellen",
        "entwickleroptionen", "accesibilidad", "orígenes desconocidos", "aplicaciones desconocidas", "accessibilité", "sources inconnues", "applis inconnues", "erişilebilirlik",
        "bilinmeyen uygulamalar", "geliştirici seçenekleri", "сброс* настроек", "удалить все данные", "отладка по usb",
        "נגישות", "מנהלי מכשיר", "מקורות לא ידועים", "אפשרויות מפתח", "איפוס להגדרות*", "איפוס", "miui optimization",
    )
}
