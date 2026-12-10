package eu.parentalcontrol.parent

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import eu.parentalcontrol.core.ui.AppTheme
import eu.parentalcontrol.parent.ui.ParentApp
import eu.parentalcontrol.parent.ui.ParentViewModel
import eu.parentalcontrol.parent.ui.Route

class MainActivity : ComponentActivity() {
    private val vm: ParentViewModel by viewModels()

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) previewNotification()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent()
        setContent {
            AppTheme {
                ParentApp(vm, onExit = { finish() }, onPreviewNotification = ::onPreviewNotification)
            }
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

object AlertNotifierActions {
    const val OPEN_ALERTS = "eu.parentalcontrol.parent.OPEN_ALERTS"
    const val OPEN_CHAT = "eu.parentalcontrol.parent.OPEN_CHAT"
    const val EXTRA_ALERT_ID = "alert_id"
}
