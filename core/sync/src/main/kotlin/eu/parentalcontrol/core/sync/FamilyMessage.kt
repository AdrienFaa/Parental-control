package eu.parentalcontrol.core.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Ce qui circule chiffré entre les téléphones d'une famille. Le relais ne voit jamais ces champs.
 *
 * Le chat MVP n'a pas de champ libre : le parent envoie une demande pré-écrite ([ChatRequest.promptId]),
 * l'enfant répond par l'une de ses réponses proposées ([ChatReply.replyIndex]).
 */
@Serializable
sealed interface FamilyMessage {

    /** Enfant -> parent : une alerte, SANS le texte du message. */
    @Serializable
    @SerialName("alert")
    data class AlertNotice(
        val alertId: String,
        val category: String,
        val severity: String,
        val source: String,
        val detectedAtEpochSeconds: Long,
        val evidenceAvailable: Boolean,
    ) : FamilyMessage

    /** Parent -> enfant : « Voir le message ». */
    @Serializable
    @SerialName("evidence_request")
    data class EvidenceRequest(val alertId: String) : FamilyMessage

    /** Enfant -> parent : le message déclencheur, ou null s'il a expiré (30 jours) ou n'existe plus. */
    @Serializable
    @SerialName("evidence")
    data class EvidenceResponse(val alertId: String, val text: String?) : FamilyMessage {
        // Ne jamais exposer le texte dans un journal.
        override fun toString(): String = "EvidenceResponse(alertId=$alertId, text=${if (text == null) "null" else "<masqué>"})"
    }

    /** Parent -> enfant : demande pré-écrite (identifiant du texte, défini par l'appli). */
    @Serializable
    @SerialName("chat_request")
    data class ChatRequest(val requestId: String, val promptId: String, val sentAtEpochSeconds: Long) : FamilyMessage

    /** Enfant -> parent : réponse choisie parmi les réponses proposées pour cette demande. */
    @Serializable
    @SerialName("chat_reply")
    data class ChatReply(val requestId: String, val replyIndex: Int, val sentAtEpochSeconds: Long) : FamilyMessage
}
