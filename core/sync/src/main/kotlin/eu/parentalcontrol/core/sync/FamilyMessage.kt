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
        /** Envoyé ou reçu par l'enfant (OUTGOING, INCOMING, UNKNOWN) : sert au texte de la demande pré-écrite. */
        val direction: String = "UNKNOWN",
        /** Nom de l'appli installée (alerte « navigateur non surveillé »), sinon null. */
        val appName: String? = null,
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

    /**
     * Enfant -> parent : accord de l'enfant (null = pas encore répondu) et état de la protection
     * (service d'accessibilité actif ou coupé). Envoyé à chaque changement, et régulièrement comme signe de vie.
     */
    @Serializable
    @SerialName("child_status")
    data class ChildStatus(val consentGiven: Boolean?, val protectionActive: Boolean, val atEpochSeconds: Long) : FamilyMessage

    /**
     * Parent -> enfant : prénom et réglages, pour que l'enfant voie ce qui est surveillé (transparence).
     * Le prénom ne passe que chiffré : le serveur ne le connaît pas.
     */
    @Serializable
    @SerialName("profile")
    data class ProfileUpdate(val firstName: String, val categories: List<String>, val apps: List<String>) : FamilyMessage

    /** Enfant -> parent : réponse choisie parmi les réponses proposées pour cette demande. */
    @Serializable
    @SerialName("chat_reply")
    data class ChatReply(val requestId: String, val replyIndex: Int, val sentAtEpochSeconds: Long) : FamilyMessage
}
