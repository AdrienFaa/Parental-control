package eu.parentalcontrol.child

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.parentalcontrol.child.data.ChildServices
import eu.parentalcontrol.child.ui.ChildNavViewModel
import eu.parentalcontrol.child.ui.ChildRoot
import eu.parentalcontrol.child.ui.ChildRoute
import eu.parentalcontrol.core.ui.AppTheme

/**
 * Appli Enfant : appairage, information et consentement AVANT l'activation de l'accessibilité
 * (exigence produit et Play Store), puis accueil transparent sur ce qui a été envoyé aux parents.
 * Toutes les autorisations sont demandées d'un coup, avant le code des parents (décision du 13/12/2026).
 */
class MainActivity : ComponentActivity() {
    private val nav: ChildNavViewModel by viewModels()
    private var protectionEnabled by mutableStateOf(false)
    private var notificationsGranted by mutableStateOf(false)
    private val prefs by lazy { getSharedPreferences("child_ui", MODE_PRIVATE) }
    private val mainHandler = Handler(Looper.getMainLooper())

    // Après la fenêtre des notifications (acceptée ou non), on enchaîne directement sur l'Accessibilité.
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsGranted = areNotificationsEnabled()
        openAccessibilitySettings()
    }

    /**
     * Ramène l'appli au premier plan dès que l'enfant a activé le réglage, pour qu'il n'ait pas à chercher
     * le chemin du retour. Android l'autorise en principe (service d'accessibilité lié par le système), mais certaines
     * versions ou surcouches peuvent le bloquer : l'enfant revient alors lui-même, et onResume relit l'état.
     */
    private val accessibilityObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            if (!ChildServices.isProtectionEnabled(this@MainActivity)) return
            stopWatchingAccessibility()
            mainHandler.postDelayed({
                startActivity(Intent(this@MainActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            }, RETURN_DELAY_MS)
        }
    }
    private var watchingAccessibility = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repo = ChildServices.repository(this)
        ChildServices.startNotifications(this)
        if (intent?.action == ChildServices.ACTION_OPEN_CHAT && savedInstanceState == null) nav.stack.add(ChildRoute.Chat)
        setContent {
            AppTheme {
                ChildRoot(
                    repo = repo,
                    nav = nav,
                    protectionEnabled = protectionEnabled,
                    wasEverEnabled = prefs.getBoolean(KEY_EVER_ENABLED, false),
                    notificationsGranted = notificationsGranted,
                    showRestrictedHelp = isRestrictedSettingsLikely(),
                    requestPermissions = ::requestPermissions,
                    openAccessibilitySettings = ::openAccessibilitySettings,
                    call = { number -> startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number.filter(Char::isDigit)))) },
                    onExit = { finish() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ChildServices.ACTION_OPEN_CHAT && nav.stack.lastOrNull() != ChildRoute.Chat) nav.stack.add(ChildRoute.Chat)
    }

    override fun onResume() {
        super.onResume()
        // L'enfant revient des réglages Android : on relit l'état du service d'accessibilité.
        protectionEnabled = ChildServices.isProtectionEnabled(this)
        notificationsGranted = areNotificationsEnabled()
        if (protectionEnabled) prefs.edit().putBoolean(KEY_EVER_ENABLED, true).apply()
        stopWatchingAccessibility()
    }

    override fun onDestroy() {
        stopWatchingAccessibility()
        super.onDestroy()
    }

    /** Écran des autorisations : d'abord la fenêtre des notifications (une seule fois), puis l'Accessibilité. */
    private fun requestPermissions() {
        val askNotifications = Build.VERSION.SDK_INT >= 33 && !areNotificationsEnabled() && !prefs.getBoolean(KEY_NOTIFICATIONS_ASKED, false)
        if (askNotifications) {
            prefs.edit().putBoolean(KEY_NOTIFICATIONS_ASKED, true).apply()
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAccessibilitySettings()
        }
    }

    private fun openAccessibilitySettings() {
        if (!watchingAccessibility) {
            contentResolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, accessibilityObserver)
            watchingAccessibility = true
        }
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun stopWatchingAccessibility() {
        if (!watchingAccessibility) return
        contentResolver.unregisterContentObserver(accessibilityObserver)
        watchingAccessibility = false
    }

    private fun areNotificationsEnabled(): Boolean = getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    /**
     * Android 13+ grise l'Accessibilité des applis installées hors d'un magasin d'applis (« paramètre restreint »).
     * Concerne les APK de test, pas la version Play Store : l'aide ne s'affiche que dans ce cas.
     */
    private fun isRestrictedSettingsLikely(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        val installer = runCatching { packageManager.getInstallSourceInfo(packageName).installingPackageName }.getOrNull()
        return installer != PLAY_STORE
    }

    private companion object {
        const val KEY_EVER_ENABLED = "protection_ever_enabled"
        const val KEY_NOTIFICATIONS_ASKED = "notifications_asked"
        const val PLAY_STORE = "com.android.vending"
        const val RETURN_DELAY_MS = 600L
    }
}
