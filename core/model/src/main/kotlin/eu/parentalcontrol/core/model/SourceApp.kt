package eu.parentalcontrol.core.model

/**
 * Applications surveillées dans le MVP, lues via l'accessibilité.
 * Les SMS sont hors MVP (décision d'Adrien du 10/12/2026 : politique Play Store sur les SMS).
 *
 * [WEB] regroupe les navigateurs (décision d'Adrien du 10/12/2026) : seules la recherche validée
 * et l'adresse de la page sont lues, jamais le contenu des pages. Pas de filtre ni de blocage.
 * Toute liste de paquets ajoutée ici doit aussi figurer dans accessibility_service_config.xml (et inversement).
 */
enum class SourceApp(val labelFr: String, val packageNames: Set<String>, val isBrowser: Boolean = false) {
    WHATSAPP("WhatsApp", setOf("com.whatsapp")),
    INSTAGRAM("Instagram", setOf("com.instagram.android")),
    SNAPCHAT("Snapchat", setOf("com.snapchat.android")),
    TIKTOK("TikTok", setOf("com.zhiliaoapp.musically")),
    WEB(
        "Navigateur web",
        setOf(
            "com.android.chrome", // Chrome
            "com.sec.android.app.sbrowser", // Samsung Internet
            "org.mozilla.firefox", // Firefox
            "com.microsoft.emmx", // Edge
            "com.opera.browser", // Opera
            "com.brave.browser", // Brave
        ),
        isBrowser = true,
    ),
    ;

    companion object {
        fun fromPackage(packageName: String?): SourceApp? =
            entries.firstOrNull { packageName in it.packageNames }
    }
}
