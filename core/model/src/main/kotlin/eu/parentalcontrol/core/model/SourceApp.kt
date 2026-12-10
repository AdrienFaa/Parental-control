package eu.parentalcontrol.core.model

/**
 * Applications surveillées dans le MVP, lues via l'accessibilité.
 * Les SMS sont hors MVP (décision d'Adrien du 10/12/2026 : politique Play Store sur les SMS).
 */
enum class SourceApp(val labelFr: String, val packageName: String) {
    WHATSAPP("WhatsApp", "com.whatsapp"),
    INSTAGRAM("Instagram", "com.instagram.android"),
    SNAPCHAT("Snapchat", "com.snapchat.android"),
    TIKTOK("TikTok", "com.zhiliaoapp.musically"),
    ;

    companion object {
        fun fromPackage(packageName: String?): SourceApp? =
            entries.firstOrNull { it.packageName == packageName }
    }
}
