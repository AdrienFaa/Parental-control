package eu.parentalcontrol.core.sync.android

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking

/**
 * Reçoit le signal de réveil du relais via Google. Le message est vide : le service réveille la synchro,
 * qui va chercher les paquets chiffrés sur le relais, et l'appli affiche elle-même la notification.
 * Rien n'est journalisé (le message ne contient de toute façon aucune donnée).
 */
abstract class WakeMessagingService : FirebaseMessagingService() {
    /** Synchro de l'appli (la même que celle de [SyncLoop]). */
    protected abstract fun wakeGate(): WakeGate

    /** Nouveau jeton FCM : à transmettre au relais. */
    protected abstract fun pushTokenChanged(token: String)

    override fun onMessageReceived(message: RemoteMessage) {
        // Exécuté hors du thread principal : on garde l'appli éveillée jusqu'à la fin de la synchro.
        runBlocking { wakeGate().wakeAndAwaitSync() }
    }

    override fun onNewToken(token: String) {
        pushTokenChanged(token)
    }
}
