package eu.parentalcontrol.core.sync.android

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Économie de batterie de l'appli Enfant : écran éteint, la synchro ne contacte le serveur qu'une fois
 * toutes les [maxPauseMs] (signe de vie, alertes restées en attente) au lieu d'une fois toutes les ~25 s.
 * Elle repart aussitôt que l'écran se rallume.
 *
 * Contrepartie : une demande du parent (voir le message, « En discuter ») faite pendant que l'écran de
 * l'enfant est éteint arrive au plus tard [maxPauseMs] après, ou dès que l'écran se rallume.
 * Les alertes, elles, partent sans attendre : elles naissent écran allumé.
 */
class ScreenOffPause(
    private val screenOn: StateFlow<Boolean>,
    private val maxPauseMs: Long = DEFAULT_MAX_PAUSE_MS,
) {
    /** Rend la main tout de suite si l'écran est allumé, sinon au rallumage ou au bout de [maxPauseMs]. */
    suspend fun await() {
        if (screenOn.value) return
        withTimeoutOrNull(maxPauseMs) { screenOn.first { it } }
    }

    companion object {
        const val DEFAULT_MAX_PAUSE_MS = 15 * 60_000L
    }
}
