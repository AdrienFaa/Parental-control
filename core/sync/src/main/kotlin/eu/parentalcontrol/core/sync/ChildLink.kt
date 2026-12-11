package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.crypto.EvidenceVault
import eu.parentalcontrol.core.crypto.PairingFingerprint
import eu.parentalcontrol.core.crypto.PublicIdentity
import eu.parentalcontrol.core.crypto.TinkEndToEndCipher
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.sync.api.ClaimRequest
import eu.parentalcontrol.core.sync.api.DeviceStatus
import eu.parentalcontrol.core.sync.api.OutgoingEnvelope
import kotlinx.serialization.Serializable
import java.time.Instant

/** État de la liaison, vu de l'enfant. */
sealed interface ChildPairing {
    data object NotPaired : ChildPairing

    /** Code accepté : montrer [fingerprint] au parent, qui confirme sur son téléphone. */
    data class WaitingForParent(val fingerprint: String) : ChildPairing

    data object Paired : ChildPairing
}

sealed interface ChildEvent {
    /** Le parent envoie une demande pré-écrite : l'enfant choisit une réponse ([ChildLink.replyToChat]). */
    data class ChatRequested(val requestId: String, val promptId: String, val at: Instant) : ChildEvent

    /** Le parent a retiré ce téléphone de la famille (ou a supprimé son compte). */
    data object Unpaired : ChildEvent

    /** Prénom et réglages choisis par le parent (catégories et applis surveillées, noms des constantes). */
    data class ProfileUpdated(val firstName: String, val categories: List<String>, val apps: List<String>) : ChildEvent

    /** Un parent a demandé à voir le message déclencheur de cette alerte : il lui a été envoyé (transparence). */
    data class EvidenceShared(val alertId: String, val sent: Boolean) : ChildEvent
}

/** Le code n'existe pas, a expiré ou a déjà servi. */
class InvalidPairingCodeException(message: String) : Exception(message)

/**
 * Logique de l'appli Enfant : appairage, envoi des alertes (sans texte), réponse automatique
 * aux demandes « Voir le message » et réponses aux demandes pré-écrites.
 *
 * Les alertes partent d'une file d'attente chiffrée : si le réseau manque, elles repartent au prochain [sync].
 * Bloquant (appels réseau) : sur Android, à appeler hors du thread principal.
 */
class ChildLink(
    private val api: RelayApi,
    storage: SecureStorage,
    private val evidence: EvidenceVault,
    private val clock: () -> Instant = Instant::now,
) {
    private val store = LinkStore(storage)
    private val keys by lazy { store.deviceKeys() }

    fun pairing(): ChildPairing {
        if (store.token == null) return ChildPairing.NotPaired
        return store.raw(FINGERPRINT)?.let { ChildPairing.WaitingForParent(it) } ?: ChildPairing.Paired
    }

    /**
     * Saisie du code à 6 chiffres, ou contenu du QR code. Renvoie le nombre de vérification à montrer au parent.
     * Avec le QR, la clé du parent renvoyée par le serveur est vérifiée ici : une substitution est refusée.
     */
    fun claim(rawCode: String): String {
        val code = PairingCode.parse(rawCode) ?: throw InvalidPairingCodeException("Code illisible")
        val response = try {
            api.claimInvite(ClaimRequest(code.code, keys.publicIdentity.toBase64()))
        } catch (e: RelayException) {
            if (e.status == 404 || e.status == 410) throw InvalidPairingCodeException("Code inconnu ou expiré")
            throw e
        }
        val parentIdentity = PublicIdentity.fromBase64(response.parent.identity)
        if (code.parentKeyDigest != null && !PairingCode.matches(code.parentKeyDigest, parentIdentity)) {
            throw SecurityException("La clé reçue ne correspond pas au QR code du parent")
        }
        val fingerprint = PairingFingerprint.of(keys.publicIdentity, parentIdentity)
        store.writeList(PARENTS, TrustedDevice.serializer(), listOf(TrustedDevice(response.parent.deviceId, response.parent.identity)))
        store.deviceId = response.deviceId
        store.token = response.token
        store.raw(FINGERPRINT, fingerprint)
        return fingerprint
    }

    /** Interroge le serveur pour savoir si le parent a confirmé. */
    fun refreshPairing(): ChildPairing {
        val token = store.token ?: return ChildPairing.NotPaired
        val me = try {
            api.me(token)
        } catch (e: RelayException) {
            if (e.isUnauthorized) return unpair()
            throw e
        }
        if (me.status == DeviceStatus.ACTIVE) store.raw(FINGERPRINT, null)
        return pairing()
    }

    /** Met l'alerte en file d'attente puis tente l'envoi. Ne contient ni texte, ni nom de contact. */
    fun publishAlert(alert: Alert) {
        enqueue(
            FamilyMessage.AlertNotice(
                alertId = alert.id,
                category = alert.category.wireName,
                severity = alert.severity.name,
                source = alert.source.name,
                detectedAtEpochSeconds = alert.detectedAt.epochSecond,
                evidenceAvailable = alert.evidenceAvailable,
                direction = alert.direction.name,
                appName = alert.appName,
            ),
        )
        runCatching { flushOutbox() }
    }

    /** Prévient le(s) parent(s) : accord de l'enfant et état de la protection. */
    fun sendStatus(consentGiven: Boolean?, protectionActive: Boolean) {
        enqueue(FamilyMessage.ChildStatus(consentGiven, protectionActive, clock().epochSecond))
        runCatching { flushOutbox() }
    }

    fun replyToChat(requestId: String, replyIndex: Int) {
        enqueue(FamilyMessage.ChatReply(requestId, replyIndex, clock().epochSecond))
        store.writeList(CHATS, PendingChat.serializer(), pendingChats().filterNot { it.requestId == requestId })
        runCatching { flushOutbox() }
    }

    /** Demandes pré-écrites reçues et pas encore répondues. */
    fun pendingChatRequests(): List<ChildEvent.ChatRequested> =
        pendingChats().map { ChildEvent.ChatRequested(it.requestId, it.promptId, Instant.ofEpochSecond(it.atEpochSeconds)) }

    /**
     * Envoie la file d'attente, puis traite les messages des parents. À appeler en boucle tant que l'appli tourne.
     * Purge aussi les messages déclencheurs de plus de 30 jours.
     */
    fun sync(waitSeconds: Int = 0): List<ChildEvent> {
        evidence.purgeExpired(clock())
        if (pairing() != ChildPairing.Paired) {
            if (refreshPairing() != ChildPairing.Paired) {
                return if (store.token == null) listOf(ChildEvent.Unpaired) else emptyList()
            }
        }
        try {
            flushOutbox()
            val inbox = api.inbox(token(), waitSeconds)
            val parents = parents().associateBy { it.deviceId }
            val events = mutableListOf<ChildEvent>()
            for (envelope in inbox.messages) {
                val parent = parents[envelope.from] ?: continue
                val message = try {
                    codec().open(envelope.payload, envelope.from, PublicIdentity.fromBase64(parent.identity))
                } catch (e: SecurityException) {
                    continue
                } catch (e: IllegalArgumentException) {
                    continue
                }
                when (message) {
                    // Le parent a demandé à voir le message : on le renvoie chiffré pour lui seul.
                    is FamilyMessage.EvidenceRequest -> {
                        val text = evidence.read(message.alertId)
                        sendTo(parent, FamilyMessage.EvidenceResponse(message.alertId, text))
                        events += ChildEvent.EvidenceShared(message.alertId, sent = text != null)
                    }
                    is FamilyMessage.ProfileUpdate -> events += ChildEvent.ProfileUpdated(message.firstName, message.categories, message.apps)
                    is FamilyMessage.ChatRequest -> {
                        val others = pendingChats().filterNot { it.requestId == message.requestId }
                        store.writeList(CHATS, PendingChat.serializer(), others + PendingChat(message.requestId, message.promptId, message.sentAtEpochSeconds))
                        events += ChildEvent.ChatRequested(message.requestId, message.promptId, Instant.ofEpochSecond(message.sentAtEpochSeconds))
                    }
                    is FamilyMessage.AlertNotice, is FamilyMessage.EvidenceResponse, is FamilyMessage.ChatReply,
                    is FamilyMessage.ChildStatus -> Unit
                }
            }
            api.ack(token(), inbox.messages.map { it.id })
            return events
        } catch (e: RelayException) {
            if (e.isUnauthorized) {
                unpair()
                return listOf(ChildEvent.Unpaired)
            }
            throw e
        }
    }

    private fun unpair(): ChildPairing {
        store.clear(PARENTS, FINGERPRINT, OUTBOX, CHATS)
        return ChildPairing.NotPaired
    }

    private fun enqueue(message: FamilyMessage) {
        val outbox = store.readList(OUTBOX, FamilyMessage.serializer())
        // File bornée : au-delà, on garde les plus récents.
        store.writeList(OUTBOX, FamilyMessage.serializer(), (outbox + message).takeLast(MAX_OUTBOX))
    }

    @Synchronized
    private fun flushOutbox() {
        if (pairing() != ChildPairing.Paired) return
        val outbox = store.readList(OUTBOX, FamilyMessage.serializer())
        if (outbox.isEmpty()) return
        val envelopes = outbox.flatMap { message ->
            parents().map { parent -> OutgoingEnvelope(parent.deviceId, codec().seal(message, parent.deviceId, PublicIdentity.fromBase64(parent.identity))) }
        }
        api.send(token(), envelopes)
        store.writeList(OUTBOX, FamilyMessage.serializer(), emptyList())
    }

    private fun sendTo(parent: TrustedDevice, message: FamilyMessage) {
        api.send(token(), listOf(OutgoingEnvelope(parent.deviceId, codec().seal(message, parent.deviceId, PublicIdentity.fromBase64(parent.identity)))))
    }

    private fun parents() = store.readList(PARENTS, TrustedDevice.serializer())

    private fun pendingChats() = store.readList(CHATS, PendingChat.serializer())

    private fun codec() = FamilyCodec(TinkEndToEndCipher(keys), requireNotNull(store.deviceId) { "Non appairé" })

    /**
     * Enregistre auprès du relais le jeton de notification Google (FCM) de ce téléphone, null pour l'oublier.
     * Renvoie vrai si le relais envoie bien les signaux de réveil (sinon, garder l'attente en direct).
     */
    fun registerPushToken(pushToken: String?): Boolean = api.setPushToken(token(), pushToken)

    private fun token(): String = store.token ?: throw RelayException(401, "Non appairé")

    @Serializable
    private data class PendingChat(val requestId: String, val promptId: String, val atEpochSeconds: Long)

    private companion object {
        const val PARENTS = "child_parents"
        const val FINGERPRINT = "child_fingerprint"
        const val OUTBOX = "child_outbox"
        const val CHATS = "child_pending_chats"
        const val MAX_OUTBOX = 200
    }
}
