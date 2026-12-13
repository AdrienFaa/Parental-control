package eu.parentalcontrol.parent.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import eu.parentalcontrol.core.presentation.AlertNotificationContent
import eu.parentalcontrol.core.presentation.Brand
import eu.parentalcontrol.parent.AlertNotifierActions
import eu.parentalcontrol.parent.MainActivity
import eu.parentalcontrol.parent.R
import eu.parentalcontrol.parent.data.ParentState
import java.time.Instant
import java.time.ZoneId

/**
 * Notification d'alertes du parent (décision d'Adrien du 10/12/2026) :
 * - version courte, seule visible sur l'écran verrouillé (`publicVersion`) : nombre d'alertes
 *   et une ligne de points orange par enfant (un par alerte, sans niveau), sans aucune nature ;
 * - version développée, téléphone déverrouillé : la nature de chaque alerte, l'appli et l'heure.
 *
 * Selon la marque du téléphone et les réglages de l'utilisateur, l'écran verrouillé peut masquer
 * toute la notification : c'est le comportement le plus protecteur, on le laisse faire.
 */
class AlertNotifier(private val context: Context) {

    init {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Alertes", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alertes"
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            },
        )
        // Plus d'alertes « À surveiller » ni de « Pas de bruit la nuit » (13/12/2026) : canal retiré.
        manager.deleteNotificationChannel(CHANNEL_QUIET_REMOVED)
    }

    /**
     * Affiche (ou met à jour) la notification avec les alertes non lues de tous les enfants.
     * [silent] : alerte ajoutée à un paquet déjà annoncé (13/12/2026), la notification change sans son ni vibration.
     */
    fun showUnread(state: ParentState, silent: Boolean = false) {
        val unread = state.pairedChildren.map { it.profile to state.inbox.unread(it.profile.id, it.settings) }
        val content = AlertNotificationContent.build(unread, Instant.now(), ZoneId.systemDefault())
        val nm = NotificationManagerCompat.from(context)
        if (content == null) {
            nm.cancel(NOTIFICATION_ID)
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= 33
        ) return

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setAction(AlertNotifierActions.OPEN_ALERTS).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val channel = CHANNEL_ALERTS
        val short = shortView(content)

        val publicVersion = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.title)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(shortView(content))
            .build()

        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.title)
            .setContentText(Brand.NAME)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(short)
            .setCustomBigContentView(expandedView(content))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setSilent(silent)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }

    /** « Théo vous a répondu » : ne reprend jamais la réponse (visible écran verrouillé). */
    fun showReply(childName: String, alertId: String) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, alertId.hashCode(),
            Intent(context, MainActivity::class.java)
                .setAction(AlertNotifierActions.OPEN_CHAT)
                .putExtra(AlertNotifierActions.EXTRA_ALERT_ID, alertId)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$childName vous a répondu")
            .setContentText("Touchez pour lire sa réponse.")
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(alertId.hashCode(), notification)
    }

    internal fun shortView(content: AlertNotificationContent): RemoteViews {
        val root = RemoteViews(context.packageName, R.layout.notification_alerts_short)
        root.setTextViewText(R.id.title, content.title)
        root.removeAllViews(R.id.groups)
        content.groups.forEach { g ->
            val row = RemoteViews(context.packageName, R.layout.notification_child_group)
            row.setTextViewText(R.id.child_name, g.childName)
            row.removeAllViews(R.id.dots)
            repeat(g.alertCount) { row.addView(R.id.dots, RemoteViews(context.packageName, R.layout.notification_dot_problem)) }
            root.addView(R.id.groups, row)
        }
        return root
    }

    internal fun expandedView(content: AlertNotificationContent): RemoteViews {
        val root = RemoteViews(context.packageName, R.layout.notification_alerts_expanded)
        root.setTextViewText(R.id.title, content.title)
        root.removeAllViews(R.id.rows)
        content.rows.forEach { r ->
            val row = RemoteViews(context.packageName, R.layout.notification_alert_row)
            row.setImageViewResource(R.id.dot, R.drawable.dot_problem)
            row.setTextViewText(R.id.nature, r.nature)
            row.setTextViewText(R.id.meta, r.meta)
            root.addView(R.id.rows, row)
        }
        return root
    }

    companion object {
        const val CHANNEL_ALERTS = "alerts"
        private const val CHANNEL_QUIET_REMOVED = "alerts_quiet"
        private const val NOTIFICATION_ID = 1
    }
}
