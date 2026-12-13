package eu.parentalcontrol.child.data

import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.presentation.ChildHistoryEvent
import kotlinx.coroutines.flow.StateFlow

sealed interface ChildPairing {
    data object NotPaired : ChildPairing

    /** Code accepté : on affiche l'empreinte, en attendant que le parent confirme. */
    data class Verifying(val fingerprint: String) : ChildPairing

    data object Paired : ChildPairing
}

enum class Consent { UNKNOWN, GIVEN, REFUSED }

/** Demande pré-écrite reçue des parents, avec la réponse de l'enfant si elle est envoyée. */
data class ChildChat(val alertId: String, val text: String, val reply: ChildReply? = null)

data class ChildState(
    val pairing: ChildPairing = ChildPairing.NotPaired,
    val consent: Consent = Consent.UNKNOWN,
    /** Prénom, s'il a été transmis par le téléphone du parent à l'appairage (chiffré). */
    val firstName: String? = null,
    /** Sujets et applis surveillés, choisis par le parent : l'enfant les voit. */
    val settings: MonitoringSettings = MonitoringSettings(),
    /** Ce qui a été envoyé aux parents, du plus récent au plus ancien. */
    val history: List<ChildHistoryEvent> = emptyList(),
    val chat: ChildChat? = null,
    /** Le parent a mis fin à l'accompagnement. */
    val ended: Boolean = false,
)

/**
 * Source des données de l'appli Enfant pour les écrans. Aujourd'hui : [DemoChildRepository].
 * Le transport réel (appairage, réception des demandes, envoi des réponses) sera branché derrière.
 */
interface ChildRepository {
    val state: StateFlow<ChildState>

    /** false si le code est faux ou expiré. */
    suspend fun pairWithCode(code: String): Boolean

    /** Accord ou refus de l'enfant. Envoyé aux parents une fois le téléphone associé (l'accord est demandé avant le code). */
    fun recordConsent(given: Boolean)

    fun answerChat(alertId: String, reply: ChildReply)

    /** « Recommencer à zéro » après la fin de l'accompagnement. */
    fun reset()
}
