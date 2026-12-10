package eu.parentalcontrol.core.sync.android

import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

/**
 * Enregistre le jeton FCM du téléphone auprès du relais, depuis la boucle de synchro ([ensureRegistered],
 * thread d'arrière-plan). Tant que ce n'est pas fait, ou si le relais n'envoie pas les signaux, [WakeGate]
 * garde l'attente en direct.
 *
 * [register] : `ParentLink.registerPushToken` ou `ChildLink.registerPushToken`.
 */
class PushRegistration(
    context: Context,
    private val gate: WakeGate,
    private val register: (String?) -> Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val app = context.applicationContext

    @Volatile
    private var done = false

    @Volatile
    private var lastAttemptMs = 0L

    /** Nouveau jeton, nouvelle connexion ou nouvel appairage : refaire l'enregistrement au prochain tour. */
    fun invalidate() {
        done = false
        lastAttemptMs = 0L
    }

    fun ensureRegistered() {
        if (done) return
        val now = clock()
        if (lastAttemptMs != 0L && now - lastAttemptMs < RETRY_MS) return
        lastAttemptMs = now
        if (!PushSupport.isAvailable(app)) {
            gate.setPushReady(false)
            done = true
            return
        }
        // Pas de jeton (pas de services Google sur le téléphone, réseau) : nouvel essai plus tard.
        val token = PushSupport.fetchToken(app) ?: return gate.setPushReady(false)
        // Une erreur réseau remonte à SyncLoop, qui réessaiera.
        gate.setPushReady(register(token))
        done = true
    }

    private companion object {
        const val RETRY_MS = 5 * 60_000L
    }
}

/** Indique à [WakeGate] si une activité de l'appli est visible. À appeler dans Application.onCreate. */
fun WakeGate.followProcessLifecycle() {
    ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) = setForeground(true)
        override fun onStop(owner: LifecycleOwner) = setForeground(false)
    })
}
