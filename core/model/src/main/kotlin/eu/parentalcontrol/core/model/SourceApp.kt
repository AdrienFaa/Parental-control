package eu.parentalcontrol.core.model

/**
 * Applications surveillées dans le MVP.
 * [packageName] est null pour les SMS, captés par un BroadcastReceiver et non par l'accessibilité.
 */
enum class SourceApp(val labelFr: String, val packageName: String?) {
    SMS("SMS", null),
    WHATSAPP("WhatsApp", "com.whatsapp"),
    INSTAGRAM("Instagram", "com.instagram.android"),
    SNAPCHAT("Snapchat", "com.snapchat.android"),
    TIKTOK("TikTok", "com.zhiliaoapp.musically"),
    ;

    companion object {
        fun fromPackage(packageName: String?): SourceApp? =
            entries.firstOrNull { it.packageName != null && it.packageName == packageName }
    }
}
