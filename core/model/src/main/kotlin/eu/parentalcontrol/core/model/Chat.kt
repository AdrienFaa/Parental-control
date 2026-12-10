package eu.parentalcontrol.core.model

import java.time.Instant

/**
 * Réponses possibles de l'enfant à la demande pré-écrite du parent.
 * Pas de champ libre dans le MVP (décision d'Adrien du 10/12/2026), pas de réponse « l'appli s'est trompée ».
 */
enum class ChildReply {
    /** « Tu peux le regarder. » : le parent peut afficher le message déclencheur. */
    MAY_VIEW,

    /** « Je préfère en parler d'abord. » */
    PREFER_TALK,
}

/**
 * Demande pré-écrite envoyée par le parent à propos d'une alerte (« En discuter »).
 * Le texte est généré à partir de l'alerte (voir core:presentation), il ne contient pas le message.
 */
data class ChatRequest(
    val alertId: String,
    val sentAt: Instant,
    val reply: ChildReply? = null,
    val repliedAt: Instant? = null,
)
