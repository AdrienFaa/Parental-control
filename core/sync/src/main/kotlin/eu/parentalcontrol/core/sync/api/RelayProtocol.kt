package eu.parentalcontrol.core.sync.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Format des échanges HTTP avec le relais, partagé par les applis et le serveur.
 *
 * Le relais est « aveugle » : il ne voit que des identifiants aléatoires, des clés publiques et des
 * paquets chiffrés de bout en bout ([EnvelopeDto.payload]). Aucun nom d'enfant, aucun type d'alerte.
 * Les binaires (identités, paquets) circulent en base64.
 */
object RelayProtocol {
    const val VERSION_PREFIX = "/v1"

    /** Durée maximale d'une requête « attendre un message » (long polling), en secondes. */
    const val MAX_WAIT_SECONDS = 30

    /** Taille maximale d'un paquet chiffré, en octets (avant base64). */
    const val MAX_PAYLOAD_BYTES = 64 * 1024

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
}

enum class DeviceRole { PARENT, CHILD }

enum class DeviceStatus { PENDING, ACTIVE }

enum class InviteStatus { WAITING, CLAIMED, CONFIRMED, EXPIRED }

@Serializable
data class LoginStartRequest(val email: String)

@Serializable
data class LoginVerifyRequest(val email: String, val code: String, val identity: String)

@Serializable
data class SessionResponse(val accountId: String, val deviceId: String, val token: String)

@Serializable
data class InviteResponse(val inviteId: String, val code: String, val expiresAtEpochSeconds: Long)

@Serializable
data class ClaimRequest(val code: String, val identity: String)

@Serializable
data class DeviceDto(val deviceId: String, val role: DeviceRole, val identity: String, val status: DeviceStatus)

@Serializable
data class ClaimResponse(val inviteId: String, val deviceId: String, val token: String, val parent: DeviceDto)

@Serializable
data class InviteStatusResponse(val status: InviteStatus, val child: DeviceDto? = null)

@Serializable
data class DeviceListResponse(val devices: List<DeviceDto>)

@Serializable
data class PushTokenRequest(val pushToken: String?)

/** [pushEnabled] : le relais envoie bien les signaux de réveil (FCM configuré côté serveur). */
@Serializable
data class PushTokenResponse(val pushEnabled: Boolean = false)

@Serializable
data class OutgoingEnvelope(val to: String, val payload: String)

@Serializable
data class SendRequest(val messages: List<OutgoingEnvelope>)

@Serializable
data class SendResponse(val ids: List<String>)

@Serializable
data class EnvelopeDto(val id: String, val from: String, val payload: String, val sentAtEpochSeconds: Long)

@Serializable
data class InboxResponse(val messages: List<EnvelopeDto>)

@Serializable
data class AckRequest(val ids: List<String>)

@Serializable
data class ErrorResponse(val error: String)
