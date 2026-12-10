package eu.parentalcontrol.core.sync.android

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Décide quand la boucle de synchro ([SyncLoop]) doit interroger le relais.
 *
 * - Appli au premier plan, ou notifications Google (FCM) indisponibles : attente en direct (« long polling »),
 *   comme avant. C'est le repli si Firebase n'est pas configuré, si Google est injoignable ou si le relais
 *   n'envoie pas les signaux.
 * - Appli en arrière-plan avec FCM actif : la boucle dort jusqu'au prochain signal de réveil ([wake]),
 *   jusqu'au retour au premier plan ou au plus [maxPauseMs] (filet de sécurité : file d'attente, signe de vie).
 *   Le téléphone ne garde alors aucune connexion ouverte : seul le lien de Google, partagé par toutes les applis.
 *
 * Le service FCM appelle [wakeAndAwaitSync] : il réveille la boucle et attend la fin d'une synchro complète,
 * pour qu'Android ne fige pas l'appli avant l'affichage de la notification.
 */
class WakeGate(private val maxPauseMs: Long = DEFAULT_MAX_PAUSE_MS) {
    private val foreground = MutableStateFlow(false)
    private val pushReady = MutableStateFlow(false)
    private val wakes = MutableStateFlow(0L)
    private val completed = MutableStateFlow(0L)

    @Volatile
    private var servedAtStart = 0L

    @Volatile
    private var firstTurn = true

    val isPushReady: Boolean get() = pushReady.value

    fun setForeground(value: Boolean) {
        foreground.value = value
    }

    /** Vrai quand le jeton FCM est enregistré auprès d'un relais qui envoie bien les signaux. */
    fun setPushReady(value: Boolean) {
        pushReady.value = value
    }

    /** Signal de réveil reçu. Renvoie son numéro, à passer à [awaitSync]. */
    fun wake(): Long = synchronized(this) { (wakes.value + 1).also { wakes.value = it } }

    /**
     * Attente en direct seulement si l'appli est visible ou sans FCM ; sinon, simple relève.
     * Relève immédiate aussi quand un signal attend sa synchro (le service FCM patiente).
     */
    fun waitSeconds(longPollSeconds: Int): Int =
        if (sleepsInBackground() || servedAtStart > completed.value) 0 else longPollSeconds

    /** À appeler avant chaque tour de [SyncLoop] (paramètre `beforeStep`). */
    suspend fun awaitTurn() {
        // Pas de sommeil au premier tour (démarrage de l'appli), ni après un tour raté (réseau) : SyncLoop
        // gère alors lui-même le délai avant de réessayer.
        val lastTurnFailed = completed.value < servedAtStart
        if (!firstTurn && !lastTurnFailed && sleepsInBackground() && wakes.value <= servedAtStart) {
            withTimeoutOrNull(maxPauseMs) {
                combine(foreground, pushReady, wakes) { fg, ready, w -> fg || !ready || w > servedAtStart }.first { it }
            }
        }
        firstTurn = false
        servedAtStart = wakes.value
    }

    /** À appeler après chaque tour réussi de [SyncLoop] (paramètre `afterStep`). */
    fun stepDone() {
        val served = servedAtStart
        if (served > completed.value) completed.value = served
    }

    /** Attend qu'une synchro commencée après le signal [wakeId] soit finie. Faux si [timeoutMs] est dépassé. */
    suspend fun awaitSync(wakeId: Long, timeoutMs: Long): Boolean =
        withTimeoutOrNull(timeoutMs) { completed.first { it >= wakeId } } != null

    suspend fun wakeAndAwaitSync(timeoutMs: Long = DEFAULT_SYNC_TIMEOUT_MS): Boolean = awaitSync(wake(), timeoutMs)

    private fun sleepsInBackground() = pushReady.value && !foreground.value

    companion object {
        const val DEFAULT_MAX_PAUSE_MS = 15 * 60_000L

        /** Android laisse environ 20 s à l'appli après un message FCM haute priorité. */
        const val DEFAULT_SYNC_TIMEOUT_MS = 15_000L
    }
}
