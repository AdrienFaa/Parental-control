package eu.parentalcontrol.core.sync.android

import android.content.Context

/**
 * Adresse du relais. Pour le MVP, le relais tourne sur le PC de développement :
 * l'émulateur Android le joint par http://10.0.2.2:8080 (10.0.2.2 = le PC hôte vu de l'émulateur).
 *
 * Un vrai téléphone sur le même Wi-Fi doit utiliser l'adresse du PC (ex. http://192.168.1.20:8080)
 * et le serveur doit écouter sur 0.0.0.0 (voir server/README.md). [setUrl] permet de la changer.
 */
class RelaySettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("relay_settings", Context.MODE_PRIVATE)

    val url: String get() = prefs.getString(KEY, null) ?: DEFAULT_LOCAL_URL

    fun setUrl(url: String?) {
        prefs.edit().apply { if (url.isNullOrBlank()) remove(KEY) else putString(KEY, url.trim()) }.apply()
    }

    companion object {
        const val DEFAULT_LOCAL_URL = "http://10.0.2.2:8080"
        private const val KEY = "url"
    }
}
