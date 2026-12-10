package eu.parentalcontrol.child.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Liste les navigateurs installés et prévient quand une appli est installée.
 *
 * Méthode compatible Google Play : pas de QUERY_ALL_PACKAGES. Le manifeste déclare dans `<queries>`
 * les applis qui ouvrent des liens http/https : ce sont les seules visibles ici. L'installation est
 * suivie par la diffusion système ACTION_PACKAGE_ADDED, reçue tant que l'appli tourne (le service
 * d'accessibilité garde le processus) ; un contrôle complet a lieu aussi à chaque démarrage.
 */
class InstalledBrowsersWatcher(private val context: Context) {

    /** Paquet + nom affiché de chaque appli capable d'ouvrir une page web. */
    fun installedBrowsers(): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")).addCategory(Intent.CATEGORY_BROWSABLE)
        val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }
        return matches.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            pkg to (runCatching { info.loadLabel(pm).toString() }.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg)
        }.distinctBy { it.first }
    }

    /** Appelle [onInstalled] à chaque installation d'appli (le tri navigateur / pas navigateur est fait ensuite). */
    fun watchInstalls(onInstalled: () -> Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = onInstalled()
        }
        val filter = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
