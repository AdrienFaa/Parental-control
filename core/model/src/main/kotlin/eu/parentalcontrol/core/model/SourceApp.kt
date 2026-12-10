package eu.parentalcontrol.core.model

/** Ce que la capture lit dans une appli. */
enum class CaptureMode {
    /** Messageries : le texte affiché des conversations. */
    MESSAGES,

    /** Navigateurs : seulement la barre d'adresse, une fois la saisie validée. Jamais le contenu des pages. */
    ADDRESS_BAR,

    /** Applis à recherche (YouTube) : seulement le champ de recherche, une fois la recherche validée. */
    SEARCH_BOX,

    /** Rien n'est lu (sert seulement à l'alerte « navigateur non surveillé »). */
    NONE,
}

/**
 * Applications surveillées dans le MVP, lues via l'accessibilité. Le parent peut désactiver chacune, enfant par enfant.
 * Les SMS sont hors MVP (décision d'Adrien du 10/12/2026 : politique Play Store sur les SMS).
 *
 * Navigateurs et YouTube (décisions d'Adrien du 10/12/2026) : seules la recherche validée et l'adresse de la page
 * sont lues, jamais le contenu des pages ni des vidéos. Pas de filtre ni de blocage.
 * Toute liste de paquets ajoutée ici doit aussi figurer dans accessibility_service_config.xml (et inversement).
 */
enum class SourceApp(val labelFr: String, val packageNames: Set<String>, val captureMode: CaptureMode) {
    WHATSAPP("WhatsApp", setOf("com.whatsapp"), CaptureMode.MESSAGES),
    INSTAGRAM("Instagram", setOf("com.instagram.android"), CaptureMode.MESSAGES),
    SNAPCHAT("Snapchat", setOf("com.snapchat.android"), CaptureMode.MESSAGES),
    TIKTOK("TikTok", setOf("com.zhiliaoapp.musically"), CaptureMode.MESSAGES),
    YOUTUBE("YouTube", setOf("com.google.android.youtube"), CaptureMode.SEARCH_BOX),
    CHROME("Chrome", setOf("com.android.chrome"), CaptureMode.ADDRESS_BAR),
    SAMSUNG_INTERNET("Samsung Internet", setOf("com.sec.android.app.sbrowser"), CaptureMode.ADDRESS_BAR),
    FIREFOX("Firefox", setOf("org.mozilla.firefox"), CaptureMode.ADDRESS_BAR),
    EDGE("Edge", setOf("com.microsoft.emmx"), CaptureMode.ADDRESS_BAR),
    OPERA("Opera", setOf("com.opera.browser"), CaptureMode.ADDRESS_BAR),
    BRAVE("Brave", setOf("com.brave.browser"), CaptureMode.ADDRESS_BAR),

    /** Navigateur installé que l'appli ne sait pas lire : source de l'alerte « navigateur non surveillé ». */
    OTHER_BROWSER("Autre navigateur", emptySet(), CaptureMode.NONE),
    ;

    val isBrowser: Boolean get() = captureMode == CaptureMode.ADDRESS_BAR || this == OTHER_BROWSER

    /** Recherche (navigateur ou YouTube) plutôt que message : change les textes de l'alerte. */
    val isSearch: Boolean get() = captureMode == CaptureMode.ADDRESS_BAR || captureMode == CaptureMode.SEARCH_BOX

    /** Lue par l'appli Enfant, donc proposée dans Réglages > Applis surveillées. */
    val isMonitored: Boolean get() = captureMode != CaptureMode.NONE

    companion object {
        /** Applis réellement lues, dans l'ordre d'affichage des réglages. */
        val monitored: List<SourceApp> = entries.filter { it.isMonitored }

        fun fromPackage(packageName: String?): SourceApp? =
            entries.firstOrNull { packageName in it.packageNames }

        /** null pour un nom inconnu (version plus récente ou plus ancienne de l'appli). */
        fun fromName(name: String): SourceApp? = entries.firstOrNull { it.name == name }

        /**
         * Réglage « applis surveillées » reçu ou relu. « WEB » (tous les navigateurs, version du 10/12/2026 midi)
         * devient la liste des navigateurs lus.
         */
        fun parseNames(names: Collection<String>): Set<SourceApp> = names.flatMap { n ->
            if (n == "WEB") entries.filter { it.captureMode == CaptureMode.ADDRESS_BAR } else listOfNotNull(fromName(n))
        }.toSet()
    }
}
