package eu.parentalcontrol.child

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
 */
class MainActivity : ComponentActivity() {
    private val nav: ChildNavViewModel by viewModels()
    private var protectionEnabled by mutableStateOf(false)
    private val prefs by lazy { getSharedPreferences("child_ui", MODE_PRIVATE) }

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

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
                    openAccessibilitySettings = {
                        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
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
        if (protectionEnabled) prefs.edit().putBoolean(KEY_EVER_ENABLED, true).apply()
    }

    private companion object {
        const val KEY_EVER_ENABLED = "protection_ever_enabled"
    }
}
