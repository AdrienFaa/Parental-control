package eu.parentalcontrol.child.capture

/**
 * Regroupe les événements d'accessibilité rapprochés en une seule lecture d'écran.
 *
 * Une conversation qui défile ou un message qu'on tape produisent des dizaines d'événements par seconde ;
 * lire tout l'écran à chacun coûterait cher en batterie. On attend que l'écran se calme ([quietMs] sans
 * nouvel événement), sans jamais repousser la lecture au-delà de [maxWaitMs] après le premier événement
 * (sinon un défilement continu ne serait jamais lu).
 *
 * Logique pure (horloge passée en paramètre) : le service s'en sert pour programmer sa lecture.
 */
internal class CaptureThrottle(
    private val quietMs: Long = DEFAULT_QUIET_MS,
    private val maxWaitMs: Long = DEFAULT_MAX_WAIT_MS,
) {
    private var firstPendingAt: Long? = null

    /** Un événement arrive à [nowMs] : renvoie dans combien de ms lire l'écran (la lecture déjà prévue est remplacée). */
    fun onEvent(nowMs: Long): Long {
        val first = firstPendingAt ?: nowMs.also { firstPendingAt = it }
        val deadline = first + maxWaitMs
        return minOf(quietMs, deadline - nowMs).coerceAtLeast(0)
    }

    /** La lecture a eu lieu (ou a été annulée) : le prochain événement ouvre un nouveau groupe. */
    fun reset() {
        firstPendingAt = null
    }

    val hasPending: Boolean get() = firstPendingAt != null

    companion object {
        const val DEFAULT_QUIET_MS = 700L
        const val DEFAULT_MAX_WAIT_MS = 2_000L
    }
}
