package eu.parentalcontrol.server

import eu.parentalcontrol.core.sync.api.ClaimResponse
import eu.parentalcontrol.core.sync.api.DeviceDto
import eu.parentalcontrol.core.sync.api.DeviceRole
import eu.parentalcontrol.core.sync.api.DeviceStatus
import eu.parentalcontrol.core.sync.api.EnvelopeDto
import eu.parentalcontrol.core.sync.api.InviteResponse
import eu.parentalcontrol.core.sync.api.InviteStatus
import eu.parentalcontrol.core.sync.api.InviteStatusResponse
import eu.parentalcontrol.core.sync.api.OutgoingEnvelope
import eu.parentalcontrol.core.sync.api.RelayProtocol
import eu.parentalcontrol.core.sync.api.SessionResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

/** Erreur métier renvoyée telle quelle au client : [status] HTTP + message en français. */
class ApiError(val status: Int, message: String) : Exception(message)

/**
 * Règles du relais aveugle. Il ne déchiffre rien : il vérifie seulement qui a le droit d'écrire à qui
 * (appareils d'une même famille), garde les paquets jusqu'à leur lecture (30 jours au plus) et réveille
 * le destinataire.
 */
class RelayService(
    private val store: RelayStore,
    private val config: RelayConfig,
    private val mailer: LoginCodeMailer,
    private val push: PushNotifier,
    private val clock: () -> Instant = Instant::now,
) {
    private val log = LoggerFactory.getLogger("Relais")
    private val random = SecureRandom()
    private val mailboxSignals = ConcurrentHashMap<String, MutableStateFlow<Long>>()

    // --- Connexion du parent : e-mail + code à 6 chiffres, sans mot de passe ---

    fun startLogin(rawEmail: String) {
        val email = normalizeEmail(rawEmail)
        val now = clock()
        config.demoLogin?.takeIf { it.email == email }?.let { demo ->
            // Compte de démonstration : code fixe, pas d'e-mail.
            store.saveLoginCode(email, hashCode(email, demo.code), now.plus(config.loginCodeValidity), now)
            return
        }
        store.loginCode(email)?.let {
            if (it.lastSentAt.plusSeconds(LOGIN_RESEND_SECONDS).isAfter(now)) {
                throw ApiError(429, "Un code vient d'être envoyé. Réessayez dans une minute.")
            }
        }
        val code = sixDigits()
        store.saveLoginCode(email, hashCode(email, code), now.plus(config.loginCodeValidity), now)
        mailer.send(email, code)
    }

    fun verifyLogin(rawEmail: String, code: String, identity: String): SessionResponse {
        val email = normalizeEmail(rawEmail)
        validateIdentity(identity)
        val now = clock()
        val saved = store.loginCode(email) ?: throw ApiError(401, "Code expiré. Demandez un nouveau code.")
        if (saved.expiresAt <= now || saved.attempts >= config.maxLoginAttempts) {
            store.deleteLoginCode(email)
            throw ApiError(401, "Code expiré. Demandez un nouveau code.")
        }
        if (!MessageDigest.isEqual(saved.codeHash.encodeToByteArray(), hashCode(email, code.trim()).encodeToByteArray())) {
            store.incrementLoginAttempts(email)
            throw ApiError(401, "Code incorrect.")
        }
        store.deleteLoginCode(email)

        val accountId = store.findAccountByEmail(email) ?: UUID.randomUUID().toString().also {
            store.createAccount(it, email, now)
            log.info("Nouveau compte parent créé")
        }
        val token = newToken()
        // Même téléphone (mêmes clés) : on reprend l'appareil existant, les enfants restent reliés.
        val existing = store.findParentDevice(accountId, identity)
        val deviceId = if (existing != null) {
            store.rotateToken(existing.id, hashToken(token))
            existing.id
        } else {
            UUID.randomUUID().toString().also {
                store.createDevice(DeviceRow(it, accountId, DeviceRole.PARENT, identity, null, DeviceStatus.ACTIVE), hashToken(token), now)
            }
        }
        return SessionResponse(accountId, deviceId, token)
    }

    // --- Authentification des appareils ---

    fun authenticate(bearer: String?): DeviceRow {
        val token = bearer?.removePrefix("Bearer ")?.trim().orEmpty()
        if (token.isEmpty()) throw ApiError(401, "Jeton manquant")
        return store.deviceByToken(hashToken(token)) ?: throw ApiError(401, "Jeton invalide")
    }

    private fun DeviceRow.requireActive(): DeviceRow =
        apply { if (status != DeviceStatus.ACTIVE) throw ApiError(403, "Appareil en attente de confirmation du parent") }

    private fun DeviceRow.requireParent(): DeviceRow =
        apply { if (role != DeviceRole.PARENT) throw ApiError(403, "Réservé à l'appli Parent") }

    // --- Appairage d'un téléphone enfant ---

    fun createInvite(parent: DeviceRow): InviteResponse {
        parent.requireParent()
        val now = clock()
        if (store.countChildren(parent.accountId) >= config.maxChildrenPerAccount) {
            throw ApiError(409, "Nombre maximal d'enfants atteint")
        }
        var code: String
        do code = sixDigits() while (store.isCodeInUse(code, now))
        val invite = InviteRow(UUID.randomUUID().toString(), parent.accountId, parent.id, code, now.plus(config.inviteValidity), null, InviteStatus.WAITING)
        store.createInvite(invite)
        return InviteResponse(invite.id, code, invite.expiresAt.epochSecond)
    }

    fun claimInvite(code: String, identity: String): ClaimResponse {
        validateIdentity(identity)
        val now = clock()
        val invite = store.waitingInviteByCode(code.trim(), now) ?: throw ApiError(404, "Code inconnu ou expiré")
        val parent = store.device(invite.parentDeviceId) ?: throw ApiError(404, "Code inconnu ou expiré")
        val token = newToken()
        val child = DeviceRow(UUID.randomUUID().toString(), invite.accountId, DeviceRole.CHILD, identity, null, DeviceStatus.PENDING)
        if (!store.claimInvite(invite.id, child, hashToken(token), now)) throw ApiError(404, "Code inconnu ou expiré")
        notify(parent)
        return ClaimResponse(invite.id, child.id, token, parent.toDto())
    }

    fun inviteStatus(parent: DeviceRow, inviteId: String): InviteStatusResponse {
        val invite = ownInvite(parent, inviteId)
        val status = if (invite.expiresAt <= clock() && invite.status != InviteStatus.CONFIRMED) InviteStatus.EXPIRED else invite.status
        val child = invite.childDeviceId?.let(store::device)?.toDto()
        return InviteStatusResponse(status, child.takeIf { status == InviteStatus.CLAIMED })
    }

    fun confirmInvite(parent: DeviceRow, inviteId: String) {
        val invite = ownInvite(parent, inviteId)
        if (invite.expiresAt <= clock()) throw ApiError(410, "Appairage expiré. Recommencez.")
        if (!store.confirmInvite(invite.id)) throw ApiError(409, "Le téléphone de l'enfant n'a pas encore saisi le code")
        invite.childDeviceId?.let(store::device)?.let(::notify)
        log.info("Téléphone enfant relié à un compte")
    }

    private fun ownInvite(parent: DeviceRow, inviteId: String): InviteRow {
        parent.requireParent()
        val invite = store.invite(inviteId)
        if (invite == null || invite.accountId != parent.accountId) throw ApiError(404, "Invitation inconnue")
        return invite
    }

    // --- Appareils et compte ---

    fun me(device: DeviceRow) = device.toDto()

    /** Renvoie vrai si le relais envoie vraiment les signaux de réveil (FCM configuré). */
    fun setPushToken(device: DeviceRow, pushToken: String?): Boolean {
        require((pushToken?.length ?: 0) <= 4096) { "Jeton de push trop long" }
        store.setPushToken(device.id, pushToken?.takeIf { it.isNotBlank() })
        return push.isEnabled && !pushToken.isNullOrBlank()
    }

    fun removeDevice(parent: DeviceRow, deviceId: String) {
        parent.requireParent()
        val target = store.device(deviceId)
        if (target == null || target.accountId != parent.accountId) throw ApiError(404, "Appareil inconnu")
        store.deleteDevice(deviceId)
        signal(deviceId)
    }

    fun deleteAccount(parent: DeviceRow) {
        parent.requireParent()
        val devices = store.devices(parent.accountId)
        store.deleteAccount(parent.accountId)
        devices.forEach { signal(it.id) }
        log.info("Compte supprimé avec toutes ses données")
    }

    // --- Boîte aux lettres chiffrée ---

    fun send(sender: DeviceRow, messages: List<OutgoingEnvelope>): List<String> {
        sender.requireActive()
        if (messages.isEmpty() || messages.size > MAX_BATCH) throw ApiError(400, "Entre 1 et $MAX_BATCH messages par envoi")
        val now = clock()
        val recipients = messages.map { it.to }.distinct().associateWith { id ->
            val device = store.device(id)
            if (device == null || device.accountId != sender.accountId || device.id == sender.id || device.status != DeviceStatus.ACTIVE) {
                throw ApiError(404, "Destinataire inconnu")
            }
            device
        }
        val ids = messages.map { envelope ->
            val size = try {
                Base64.getDecoder().decode(envelope.payload).size
            } catch (e: IllegalArgumentException) {
                throw ApiError(400, "Paquet illisible")
            }
            if (size == 0 || size > RelayProtocol.MAX_PAYLOAD_BYTES) throw ApiError(413, "Paquet trop gros")
            if (store.countQueued(envelope.to) >= config.maxQueuedMessagesPerDevice) throw ApiError(429, "Boîte du destinataire pleine")
            UUID.randomUUID().toString().also {
                store.insertMessage(it, sender.accountId, sender.id, envelope.to, envelope.payload, now, now.plus(config.messageRetention))
            }
        }
        recipients.values.forEach(::notify)
        return ids
    }

    /** Renvoie les paquets en attente ; s'il n'y en a pas, attend jusqu'à [waitSeconds] qu'il en arrive un. */
    suspend fun inbox(device: DeviceRow, waitSeconds: Int): List<EnvelopeDto> {
        val signal = mailboxSignals.computeIfAbsent(device.id) { MutableStateFlow(0L) }
        val before = signal.value
        var rows = store.inbox(device.id, INBOX_LIMIT)
        if (rows.isEmpty() && waitSeconds > 0) {
            withTimeoutOrNull(waitSeconds.coerceAtMost(RelayProtocol.MAX_WAIT_SECONDS).seconds) { signal.first { it != before } }
            // L'appareil a pu être retiré pendant l'attente.
            if (store.device(device.id) == null) throw ApiError(401, "Appareil retiré")
            rows = store.inbox(device.id, INBOX_LIMIT)
        }
        return rows.map { EnvelopeDto(it.id, it.fromDevice, it.payload, it.createdAt.epochSecond) }
    }

    /** Accusé de lecture : les paquets sont effacés immédiatement. */
    fun ack(device: DeviceRow, ids: List<String>) {
        if (ids.size > INBOX_LIMIT) throw ApiError(400, "Trop d'identifiants")
        store.deleteMessages(device.id, ids)
    }

    fun purge(): Int = store.purge(clock())

    private fun notify(device: DeviceRow) {
        signal(device.id)
        device.pushToken?.let { runCatching { push.wake(it) } }
    }

    private fun signal(deviceId: String) {
        mailboxSignals[deviceId]?.let { it.value = it.value + 1 }
    }

    // --- Outils ---

    private fun DeviceRow.toDto() = DeviceDto(id, role, identity, status)

    private fun normalizeEmail(raw: String): String {
        val email = raw.trim().lowercase()
        if (email.length > 254 || !EMAIL.matches(email)) throw ApiError(400, "Adresse e-mail invalide")
        return email
    }

    private fun validateIdentity(identity: String) {
        val bytes = try {
            Base64.getDecoder().decode(identity)
        } catch (e: IllegalArgumentException) {
            throw ApiError(400, "Clé publique illisible")
        }
        if (bytes.size !in 16..8192) throw ApiError(400, "Clé publique invalide")
    }

    private fun sixDigits() = "%06d".format(random.nextInt(1_000_000))

    private fun newToken(): String = ByteArray(32).also(random::nextBytes).let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }

    private fun hashCode(email: String, code: String) = sha256("login|$email|$code")

    private fun hashToken(token: String) = sha256("token|$token")

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val LOGIN_RESEND_SECONDS = 30L
        const val MAX_BATCH = 20
        const val INBOX_LIMIT = 100
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
