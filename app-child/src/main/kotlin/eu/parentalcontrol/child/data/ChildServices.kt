package eu.parentalcontrol.child.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import eu.parentalcontrol.child.ChildApp
import eu.parentalcontrol.child.MainActivity
import eu.parentalcontrol.child.R
import eu.parentalcontrol.child.capture.MessagingAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Point d'accès des écrans Enfant à leurs données. Séparé de ChildApp (câblage capture -> analyse,
 * géré par le chantier « Serveur et appairage ») pour éviter les conflits.
 */
object ChildServices {
    @Volatile private var repo: ChildRepository? = null

    /** Données réelles : appairage et échanges chiffrés via le relais (DemoChildRepository reste pour les démos). */
    fun repository(context: Context): ChildRepository =
        repo ?: synchronized(this) {
            repo ?: run {
                val app = context.applicationContext as ChildApp
                RelayChildRepository(app, app.childLink) { isProtectionEnabled(app) }
            }.also { repo = it }
        }

    const val ACTION_OPEN_CHAT = "eu.parentalcontrol.child.OPEN_CHAT"
    private const val CHANNEL_PARENTS = "parents"
    @Volatile private var notifying = false

    /**
     * Notification « Un message de tes parents / Touche pour répondre. » à l'arrivée d'une demande.
     * Elle ne reprend jamais le contenu de la demande.
     */
    fun startNotifications(context: Context) {
        if (notifying) return
        notifying = true
        val app = context.applicationContext
        app.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_PARENTS, "Messages de tes parents", NotificationManager.IMPORTANCE_DEFAULT),
        )
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            var lastNotified: String? = repository(app).state.value.chat?.alertId
            repository(app).state.collect { s ->
                val chat = s.chat ?: return@collect
                if (chat.reply != null || chat.alertId == lastNotified) return@collect
                lastNotified = chat.alertId
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) return@collect
                val open = PendingIntent.getActivity(
                    app, 0,
                    Intent(app, MainActivity::class.java).setAction(ACTION_OPEN_CHAT).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                )
                NotificationManagerCompat.from(app).notify(
                    2,
                    NotificationCompat.Builder(app, CHANNEL_PARENTS)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle("Un message de tes parents")
                        .setContentText("Touche pour répondre.")
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build(),
                )
            }
        }
    }

    /** true si le service d'accessibilité de l'appli est activé dans les réglages Android. */
    fun isProtectionEnabled(context: Context): Boolean {
        val expected = ComponentName(context, MessagingAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
    }
}
