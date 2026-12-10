package eu.parentalcontrol.core.sync.android

import eu.parentalcontrol.core.sync.RelayException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Boucle de synchronisation : appelle [step] (qui attend lui-même jusqu'à ~25 s un message du relais)
 * tant que le scope vit. En cas d'erreur réseau, réessaie avec un délai croissant (2 s à 2 min).
 *
 * [beforeStep] peut suspendre la boucle avant chaque tour (ex. [WakeGate.awaitTurn] : en arrière-plan avec
 * les notifications Google, la boucle dort jusqu'au prochain signal). [afterStep] suit chaque tour réussi.
 */
class SyncLoop(
    private val beforeStep: suspend () -> Unit = {},
    private val afterStep: () -> Unit = {},
    private val step: suspend () -> Boolean,
) {
    private var job: Job? = null

    /** [step] renvoie false s'il n'y a rien à faire (pas appairé) : la boucle patiente alors 10 s. */
    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            var backoffMs = INITIAL_BACKOFF_MS
            while (isActive) {
                try {
                    beforeStep()
                    val active = step()
                    afterStep()
                    if (!active) delay(IDLE_DELAY_MS)
                    backoffMs = INITIAL_BACKOFF_MS
                } catch (e: CancellationException) {
                    throw e
                } catch (e: RelayException) {
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                } catch (e: RuntimeException) {
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private companion object {
        const val INITIAL_BACKOFF_MS = 2_000L
        const val MAX_BACKOFF_MS = 120_000L
        const val IDLE_DELAY_MS = 10_000L
    }
}
