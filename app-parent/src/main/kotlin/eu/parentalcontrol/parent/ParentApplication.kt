package eu.parentalcontrol.parent

import android.app.Application
import eu.parentalcontrol.core.presentation.Delivery
import eu.parentalcontrol.core.presentation.NotificationPolicy
import eu.parentalcontrol.core.sync.android.PushSupport
import eu.parentalcontrol.core.sync.android.followProcessLifecycle
import eu.parentalcontrol.parent.data.ParentRepository
import eu.parentalcontrol.parent.data.RelayParentRepository
import eu.parentalcontrol.parent.data.ParentState
import eu.parentalcontrol.parent.notifications.AlertNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Câblage manuel de l'appli Parent (pas d'injection de dépendances pour l'instant). */
class ParentApplication : Application() {
    /** Données réelles : relais + chiffrement de bout en bout (DemoParentRepository reste pour les démos). */
    lateinit var repository: ParentRepository
        private set
    lateinit var notifier: AlertNotifier
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        // Notifications Google (signal de réveil sans contenu), si firebase/google-services.json est fourni.
        PushSupport.init(this)
        repository = RelayParentRepository(this).also { it.wakeGate.followProcessLifecycle() }
        notifier = AlertNotifier(this)
        watchForNotifications()
    }

    /** Notifie les nouvelles alertes (selon les réglages de chaque enfant) et les réponses de l'enfant. */
    private fun watchForNotifications() {
        scope.launch {
            var previous: ParentState? = null
            repository.state.collect { state ->
                val before = previous
                previous = state
                if (before == null) return@collect // pas de notification pour ce qui existait au lancement

                val known = before.inbox.alerts.map { it.id }.toSet()
                val deliveries = state.inbox.alerts.filter { it.id !in known }.mapNotNull { alert ->
                    state.child(alert.childId)?.let { NotificationPolicy.delivery(alert, it.settings, LocalTime.now()) }
                }
                when {
                    Delivery.ALERT_NOW in deliveries -> notifier.showUnread(state)
                    Delivery.SILENT_NOW in deliveries -> notifier.showUnread(state, silent = true)
                    // EVENING_DIGEST : résumé de 20 h à planifier (WorkManager) avec le transport réel.
                }

                state.chats.values
                    .filter { it.reply != null && before.chats[it.alertId]?.reply == null }
                    .forEach { chat ->
                        val child = state.inbox.alerts.firstOrNull { it.id == chat.alertId }?.let { state.child(it.childId) }
                        if (child != null && child.settings.childReplyNotifications) notifier.showReply(child.profile.firstName, chat.alertId)
                    }
            }
        }
    }
}
