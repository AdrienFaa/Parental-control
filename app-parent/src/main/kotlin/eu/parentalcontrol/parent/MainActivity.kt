package eu.parentalcontrol.parent

import android.Manifest
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import eu.parentalcontrol.core.presentation.SetupGuideTexts
import android.content.pm.PackageManager
import android.provider.Settings
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import eu.parentalcontrol.core.ui.AppTheme
import eu.parentalcontrol.parent.ui.ParentApp
import eu.parentalcontrol.parent.ui.ParentViewModel
import eu.parentalcontrol.parent.ui.Route

class MainActivity : ComponentActivity() {
    private val vm: ParentViewModel by viewModels()

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refreshNotificationsOff()
        if (granted) previewNotification()
    }

    // Vrai si Android bloque les notifications de l'appli : le parent ne verrait alors aucune alerte.
    private var notificationsOff by mutableStateOf(false)
    private var askedThisSession = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent()
        setContent {
            AppTheme {
                ParentApp(
                    vm, onExit = { finish() }, onPreviewNotification = ::onPreviewNotification,
                    notificationsOff = notificationsOff, onEnableNotifications = ::enableNotifications,
                    openChildApp = ::openChildApp,
                    openChildStore = ::openChildStore,
                    shareChildStoreLink = ::shareChildStoreLink,
                )
            }
        }
        // Une fois connecté, on demande l'autorisation (Android 13+) : la première alerte ne doit pas se perdre.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                refreshNotificationsOff()
                vm.repository.state.collect { state ->
                    if (state.email != null && notificationsOff && !askedThisSession) {
                        askedThisSession = true
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }
    }

    private fun refreshNotificationsOff() {
        notificationsOff = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    }

    /** Appui sur le rappel : nouvelle demande, ou réglages Android si le système ne la montre plus. */
    private fun enableNotifications() {
        if (shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) || !askedThisSession) {
            askedThisSession = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent()
    }

    /** Une notification d'alertes ouvre la liste des alertes. */
    private fun handleIntent() {
        if (vm.repository.state.value.email == null) return
        when (intent?.action) {
            AlertNotifierActions.OPEN_ALERTS -> vm.reset(Route.Alerts)
            AlertNotifierActions.OPEN_CHAT -> intent.getStringExtra(AlertNotifierActions.EXTRA_ALERT_ID)?.let { id ->
                vm.reset(Route.Alerts)
                vm.repository.state.value.inbox.alerts.firstOrNull { it.id == id }?.let { vm.selectChild(it.childId) }
                vm.navigate(Route.AlertDetail(id))
                vm.navigate(Route.Chat(id))
            }
        }
    }

    /**
     * Guide d'installation, les deux applis sur le même téléphone : ouvre l'appli Enfant et copie le code d'association.
     * Seul ce paquet est déclaré dans `<queries>` du manifeste (pas de QUERY_ALL_PACKAGES).
     */
    private fun openChildApp(code: String?): Boolean {
        val launch = packageManager.getLaunchIntentForPackage(CHILD_PACKAGE) ?: return false
        if (code != null) {
            val clip = ClipData.newPlainText("Code d'association", code)
            // Android 13+ : contenu sensible, masqué dans l'aperçu du presse-papiers.
            if (Build.VERSION.SDK_INT >= 33) clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
            getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
        }
        startActivity(launch)
        return true
    }

    /** Fiche de l'appli Enfant : dans l'appli Play Store si elle est là, sinon dans le navigateur. */
    private fun openChildStore() {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$CHILD_PACKAGE")).setPackage("com.android.vending")
        runCatching { startActivity(market) }.onFailure {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SetupGuideTexts.CHILD_STORE_URL))) }
        }
    }

    private fun shareChildStoreLink() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "${SetupGuideTexts.CHILD_APP} : ${SetupGuideTexts.CHILD_STORE_URL}")
        startActivity(Intent.createChooser(send, SetupGuideTexts.SHARE_LINK))
    }

    private fun onPreviewNotification() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            previewNotification()
        }
    }

    private fun previewNotification() {
        (application as ParentApplication).notifier.showUnread(vm.repository.state.value)
    }
}

private const val CHILD_PACKAGE = "eu.parentalcontrol.child"

object AlertNotifierActions {
    const val OPEN_ALERTS = "eu.parentalcontrol.parent.OPEN_ALERTS"
    const val OPEN_CHAT = "eu.parentalcontrol.parent.OPEN_CHAT"
    const val EXTRA_ALERT_ID = "alert_id"
}
