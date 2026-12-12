package eu.parentalcontrol.parent.data

import eu.parentalcontrol.core.model.AgeRange
import eu.parentalcontrol.core.model.ChatRequest
import eu.parentalcontrol.core.model.ChildProfile
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.presentation.AlertInbox
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

/** Étape de l'association du téléphone d'un enfant. */
sealed interface PairingState {
    data object NotStarted : PairingState

    /** Code à 6 chiffres et contenu du QR (fournis par core:sync, valables 10 minutes). */
    data class Waiting(val code: String, val qrPayload: String, val expiresAt: Instant) : PairingState

    /** L'enfant a saisi le code : les deux téléphones affichent la même empreinte à comparer. */
    data class Verify(val fingerprint: String) : PairingState

    data class Paired(val since: Instant) : PairingState

    /** L'enfant a refusé sur son téléphone : rien n'est activé. */
    data object Refused : PairingState
}

/** État de la protection sur le téléphone de l'enfant (réglage Accessibilité actif ou coupé). */
data class ProtectionState(
    val active: Boolean,
    val changedAt: Instant?,
    val lastSignal: Instant?,
    val consentAt: Instant?,
)

data class FamilyChild(
    val profile: ChildProfile,
    val settings: MonitoringSettings = MonitoringSettings(),
    val pairing: PairingState = PairingState.NotStarted,
    val protection: ProtectionState = ProtectionState(active = false, changedAt = null, lastSignal = null, consentAt = null),
)

data class ParentState(
    /** null tant que le parent n'est pas connecté. */
    val email: String? = null,
    val children: List<FamilyChild> = emptyList(),
    val inbox: AlertInbox = AlertInbox(emptyList()),
    /** Demandes « En discuter », par identifiant d'alerte. */
    val chats: Map<String, ChatRequest> = emptyMap(),
    /** Alertes dont le parent a affiché le message (l'enfant en est informé). */
    val viewedMessages: Set<String> = emptySet(),
) {
    fun child(id: String?): FamilyChild? = children.firstOrNull { it.profile.id == id }
    val pairedChildren: List<FamilyChild> get() = children.filter { it.pairing is PairingState.Paired }
}

/**
 * Source des données de l'appli Parent. Les écrans ne connaissent que cette interface.
 *
 * Aujourd'hui : [DemoParentRepository] (données de démonstration). Le transport réel (relais UE,
 * chiffrement de bout en bout, appairage) sera branché derrière par le chantier « Serveur et appairage ».
 */
interface ParentRepository {
    val state: StateFlow<ParentState>

    /**
     * Envoie un code de connexion par e-mail (pas de mot de passe).
     * Renvoie null si le code est parti, sinon le message d'erreur à afficher au parent.
     */
    suspend fun requestLoginCode(email: String): String?

    /** true si le code est bon ; le parent est alors connecté. */
    suspend fun verifyLoginCode(email: String, code: String): Boolean

    /** Ajoute un enfant. Prénom et âge restent sur ce téléphone. */
    fun addChild(firstName: String, ageRange: AgeRange): ChildProfile

    /** Crée une invitation d'appairage (code + QR) pour cet enfant. */
    suspend fun startPairing(childId: String)

    /** Le parent confirme que les empreintes affichées sur les deux téléphones sont identiques. */
    fun confirmFingerprint(childId: String)

    /** Empreintes différentes ou invitation abandonnée. */
    fun cancelPairing(childId: String)

    /** Arrête l'accompagnement : l'enfant est prévenu et la protection s'arrête sur son téléphone. */
    fun removeChild(childId: String)

    fun updateSettings(childId: String, settings: MonitoringSettings)

    fun markSeen(alertId: String)

    /**
     * Demande le message déclencheur au téléphone de l'enfant (chiffré de bout en bout).
     * Le texte n'est JAMAIS stocké dans l'état : il ne vit que le temps de l'affichage.
     * null si le message n'est plus disponible (effacé après 30 jours).
     */
    suspend fun revealMessage(alertId: String): String?

    /** Envoie la demande pré-écrite « En discuter » à l'enfant. */
    fun sendChatRequest(alertId: String)
}
