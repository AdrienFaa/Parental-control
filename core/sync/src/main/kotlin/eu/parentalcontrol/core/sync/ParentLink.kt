package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.crypto.PairingFingerprint
import eu.parentalcontrol.core.crypto.PublicIdentity
import eu.parentalcontrol.core.crypto.TinkEndToEndCipher
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.PrivacyPolicy
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.sync.api.InviteStatus
import eu.parentalcontrol.core.sync.api.LoginVerifyRequest
import eu.parentalcontrol.core.sync.api.OutgoingEnvelope
import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.UUID

/** Ce qui arrive au parent lors d'une synchronisation. */
sealed interface ParentEvent {
    data class AlertReceived(val alert: Alert) : ParentEvent

    /** Réponse à « Voir le message ». [text] = null si le message a expiré sur le téléphone de l'enfant. */
    class EvidenceReceived(val childDeviceId: String, val alertId: String, val text: String?) : ParentEvent {
        override fun toString() = "EvidenceReceived(alertId=$alertId)"
    }

    data class ChatReplied(val childDeviceId: String, val requestId: String, val replyIndex: Int, val at: Instant) : ParentEvent

    /** Accord de l'enfant et état de la protection sur son téléphone. */
    data class ChildStatusReceived(val childDeviceId: String, val consentGiven: Boolean?, val protectionActive: Boolean, val at: Instant) : ParentEvent
}

/** Avancement de l'appairage, vu du parent. */
sealed interface PairingProgress {
    /** Le code est affiché, en attente de saisie sur le téléphone de l'enfant. */
    data class Waiting(val invite: PairingInvite) : PairingProgress

    /** L'enfant a saisi le code : comparer [fingerprint] avec le nombre affiché sur son téléphone. */
    data class ReadyToConfirm(val fingerprint: String) : PairingProgress

    data object Expired : PairingProgress
    data object None : PairingProgress
}

/**
 * Logique de l'appli Parent : connexion par code e-mail, appairage des enfants, réception des alertes,
 * « Voir le message » et demandes pré-écrites. Sans Android : testée de bout en bout contre le vrai serveur.
 *
 * Bloquant (appels réseau) : sur Android, à appeler hors du thread principal.
 */
class ParentLink(
    private val api: RelayApi,
    storage: SecureStorage,
    private val clock: () -> Instant = Instant::now,
) {
    private val store = LinkStore(storage)
    private val keys by lazy { store.deviceKeys() }
    private fun codec() = FamilyCodec(TinkEndToEndCipher(keys), requireNotNull(store.deviceId) { "Non connecté" })

    val isLoggedIn: Boolean get() = store.token != null

    /** Envoie un code à 6 chiffres par e-mail (en local : affiché dans la console du serveur). */
    fun startLogin(email: String) = api.startLogin(email.trim())

    fun verifyLogin(email: String, code: String) {
        val session = api.verifyLogin(LoginVerifyRequest(email.trim(), code.trim(), keys.publicIdentity.toBase64()))
        store.deviceId = session.deviceId
        store.token = session.token
    }

    // --- Enfants et appairage ---

    fun children(): List<TrustedDevice> = store.readList(CHILDREN, TrustedDevice.serializer())

    /** Crée un code d'appairage pour un nouvel enfant. [childName] reste sur ce téléphone, jamais envoyé au serveur. */
    fun createInvite(childName: String): PairingInvite {
        val response = api.createInvite(token())
        val invite = PairingInvite(
            inviteId = response.inviteId,
            code = response.code,
            expiresAtEpochSeconds = response.expiresAtEpochSeconds,
            qrPayload = PairingCode.qrPayload(response.code, keys.publicIdentity),
        )
        store.writeValue(PENDING, PendingInvite.serializer(), PendingInvite(invite.inviteId, invite.code, invite.expiresAtEpochSeconds, invite.qrPayload, childName.trim()))
        return invite
    }

    fun pairingProgress(): PairingProgress {
        val pending = store.readValue(PENDING, PendingInvite.serializer()) ?: return PairingProgress.None
        val status = api.inviteStatus(token(), pending.inviteId)
        return when (status.status) {
            InviteStatus.WAITING -> PairingProgress.Waiting(pending.toInvite())
            InviteStatus.CLAIMED -> {
                val child = requireNotNull(status.child) { "Appairage incomplet" }
                store.writeValue(PENDING, PendingInvite.serializer(), pending.copy(childDeviceId = child.deviceId, childIdentity = child.identity))
                PairingProgress.ReadyToConfirm(PairingFingerprint.of(keys.publicIdentity, PublicIdentity.fromBase64(child.identity)))
            }
            InviteStatus.CONFIRMED, InviteStatus.EXPIRED -> {
                store.writeValue(PENDING, PendingInvite.serializer(), null)
                PairingProgress.Expired
            }
        }
    }

    /** À appeler quand le parent a vérifié que le nombre est identique sur les deux téléphones. */
    fun confirmPairing(): TrustedDevice {
        val pending = requireNotNull(store.readValue(PENDING, PendingInvite.serializer())) { "Aucun appairage en cours" }
        val childId = requireNotNull(pending.childDeviceId) { "L'enfant n'a pas encore saisi le code" }
        api.confirmInvite(token(), pending.inviteId)
        val child = TrustedDevice(childId, requireNotNull(pending.childIdentity), pending.childName)
        store.writeList(CHILDREN, TrustedDevice.serializer(), children().filterNot { it.deviceId == childId } + child)
        store.writeValue(PENDING, PendingInvite.serializer(), null)
        return child
    }

    /** Abandonne l'appairage en cours (nombres différents, ou le parent annule). Le serveur l'oublie à expiration. */
    fun cancelPairing() = store.writeValue(PENDING, PendingInvite.serializer(), null)

    fun removeChild(childDeviceId: String) {
        api.removeDevice(token(), childDeviceId)
        store.writeList(CHILDREN, TrustedDevice.serializer(), children().filterNot { it.deviceId == childDeviceId })
        store.writeList(ALERTS, StoredAlert.serializer(), storedAlerts().filterNot { it.childDeviceId == childDeviceId })
    }

    // --- Alertes et échanges ---

    /** Alertes reçues, les plus récentes d'abord. Gardées 30 jours sur ce téléphone. */
    fun alerts(): List<Alert> = storedAlerts().mapNotNull { it.toAlert() }.sortedByDescending { it.detectedAt }

    /** « Voir le message » : demande chiffrée au téléphone de l'enfant. La réponse arrive par [sync]. */
    fun requestEvidence(childDeviceId: String, alertId: String) =
        sendTo(childDeviceId, FamilyMessage.EvidenceRequest(alertId))

    /** Envoie le prénom et les réglages au téléphone de l'enfant (chiffrés), pour qu'il voie ce qui est surveillé. */
    fun sendProfile(childDeviceId: String, firstName: String, categories: List<String>, apps: List<String>) =
        sendTo(childDeviceId, FamilyMessage.ProfileUpdate(firstName, categories, apps))

    /**
     * Envoie une demande pré-écrite. Renvoie son identifiant, repris dans la réponse de l'enfant.
     * [requestId] : par exemple l'identifiant de l'alerte concernée.
     */
    fun sendChatRequest(childDeviceId: String, promptId: String, requestId: String = UUID.randomUUID().toString()): String {
        sendTo(childDeviceId, FamilyMessage.ChatRequest(requestId, promptId, clock().epochSecond))
        return requestId
    }

    /**
     * Récupère et traite les messages en attente. [waitSeconds] > 0 attend qu'un message arrive (appli ouverte).
     * Les messages qui ne viennent pas d'un enfant appairé, ou mal signés, sont ignorés.
     */
    fun sync(waitSeconds: Int = 0): List<ParentEvent> {
        val inbox = api.inbox(token(), waitSeconds)
        val children = children().associateBy { it.deviceId }
        val events = mutableListOf<ParentEvent>()
        val newAlerts = mutableListOf<StoredAlert>()
        for (envelope in inbox.messages) {
            val child = children[envelope.from] ?: continue
            val message = try {
                codec().open(envelope.payload, envelope.from, PublicIdentity.fromBase64(child.identity))
            } catch (e: SecurityException) {
                continue
            } catch (e: IllegalArgumentException) {
                continue
            }
            when (message) {
                is FamilyMessage.AlertNotice -> {
                    val stored = StoredAlert.from(child.deviceId, message)
                    stored.toAlert()?.let {
                        newAlerts += stored
                        events += ParentEvent.AlertReceived(it)
                    }
                }
                is FamilyMessage.EvidenceResponse -> events += ParentEvent.EvidenceReceived(child.deviceId, message.alertId, message.text)
                is FamilyMessage.ChatReply -> events += ParentEvent.ChatReplied(
                    child.deviceId, message.requestId, message.replyIndex, Instant.ofEpochSecond(message.sentAtEpochSeconds),
                )
                is FamilyMessage.ChildStatus -> events += ParentEvent.ChildStatusReceived(
                    child.deviceId, message.consentGiven, message.protectionActive, Instant.ofEpochSecond(message.atEpochSeconds),
                )
                // Messages destinés à un enfant : jamais attendus ici.
                is FamilyMessage.EvidenceRequest, is FamilyMessage.ChatRequest, is FamilyMessage.ProfileUpdate -> Unit
            }
        }
        if (newAlerts.isNotEmpty()) saveAlerts(storedAlerts() + newAlerts)
        api.ack(token(), inbox.messages.map { it.id })
        purgeOldAlerts()
        return events
    }

    fun logout() {
        store.clear(CHILDREN, ALERTS, PENDING)
    }

    /** Supprime le compte et tout ce que le serveur garde (droit à l'effacement), puis vide ce téléphone. */
    fun deleteAccount() {
        api.deleteAccount(token())
        logout()
    }

    private fun sendTo(childDeviceId: String, message: FamilyMessage) {
        val child = requireNotNull(children().firstOrNull { it.deviceId == childDeviceId }) { "Enfant inconnu" }
        val payload = codec().seal(message, child.deviceId, PublicIdentity.fromBase64(child.identity))
        api.send(token(), listOf(OutgoingEnvelope(child.deviceId, payload)))
    }

    private fun storedAlerts() = store.readList(ALERTS, StoredAlert.serializer())

    private fun saveAlerts(alerts: List<StoredAlert>) =
        store.writeList(ALERTS, StoredAlert.serializer(), alerts.distinctBy { it.alertId })

    private fun purgeOldAlerts() {
        val limit = clock().minus(PrivacyPolicy.EVIDENCE_RETENTION).epochSecond
        val alerts = storedAlerts()
        val kept = alerts.filter { it.detectedAtEpochSeconds >= limit }
        if (kept.size != alerts.size) saveAlerts(kept)
    }

    /**
     * Enregistre auprès du relais le jeton de notification Google (FCM) de ce téléphone, null pour l'oublier.
     * Renvoie vrai si le relais envoie bien les signaux de réveil (sinon, garder l'attente en direct).
     */
    fun registerPushToken(pushToken: String?): Boolean = api.setPushToken(token(), pushToken)

    private fun token(): String = store.token ?: throw RelayException(401, "Non connecté")

    @Serializable
    private data class PendingInvite(
        val inviteId: String,
        val code: String,
        val expiresAtEpochSeconds: Long,
        val qrPayload: String,
        val childName: String,
        val childDeviceId: String? = null,
        val childIdentity: String? = null,
    ) {
        fun toInvite() = PairingInvite(inviteId, code, expiresAtEpochSeconds, qrPayload)
    }

    @Serializable
    private data class StoredAlert(
        val alertId: String,
        val childDeviceId: String,
        val category: String,
        val severity: String,
        val source: String,
        val detectedAtEpochSeconds: Long,
        val evidenceAvailable: Boolean,
        val direction: String = "UNKNOWN",
        val appName: String? = null,
    ) {
        /** null si l'alerte vient d'une version plus récente de l'appli Enfant (catégorie inconnue ici). */
        fun toAlert(): Alert? = runCatching {
            Alert(
                id = alertId,
                childId = childDeviceId,
                category = AlertCategory.fromWireName(category) ?: return null,
                severity = Severity.valueOf(severity),
                source = SourceApp.fromName(source) ?: return null,
                detectedAt = Instant.ofEpochSecond(detectedAtEpochSeconds),
                evidenceAvailable = evidenceAvailable,
                direction = runCatching { Direction.valueOf(direction) }.getOrDefault(Direction.UNKNOWN),
                appName = appName,
            )
        }.getOrNull()

        companion object {
            fun from(childDeviceId: String, n: FamilyMessage.AlertNotice) =
                StoredAlert(n.alertId, childDeviceId, n.category, n.severity, n.source, n.detectedAtEpochSeconds, n.evidenceAvailable, n.direction, n.appName)
        }
    }

    private companion object {
        const val CHILDREN = "parent_children"
        const val ALERTS = "parent_alerts"
        const val PENDING = "parent_pending_invite"
    }
}
