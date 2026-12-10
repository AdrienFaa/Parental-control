package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.sync.api.ClaimRequest
import eu.parentalcontrol.core.sync.api.ClaimResponse
import eu.parentalcontrol.core.sync.api.DeviceDto
import eu.parentalcontrol.core.sync.api.InboxResponse
import eu.parentalcontrol.core.sync.api.InviteResponse
import eu.parentalcontrol.core.sync.api.InviteStatusResponse
import eu.parentalcontrol.core.sync.api.LoginVerifyRequest
import eu.parentalcontrol.core.sync.api.OutgoingEnvelope
import eu.parentalcontrol.core.sync.api.SessionResponse

/**
 * Appels au relais. Bloquants : sur Android, à appeler hors du thread principal.
 * [token] est le jeton de session de l'appareil, reçu à la connexion (parent) ou à l'appairage (enfant).
 */
interface RelayApi {
    fun startLogin(email: String)
    fun verifyLogin(request: LoginVerifyRequest): SessionResponse

    fun createInvite(token: String): InviteResponse
    fun inviteStatus(token: String, inviteId: String): InviteStatusResponse
    fun confirmInvite(token: String, inviteId: String)
    fun claimInvite(request: ClaimRequest): ClaimResponse

    fun me(token: String): DeviceDto
    fun removeDevice(token: String, deviceId: String)
    /** Enregistre le jeton FCM de l'appareil (null = l'oublier). Vrai si le relais envoie bien les signaux. */
    fun setPushToken(token: String, pushToken: String?): Boolean
    fun deleteAccount(token: String)

    fun send(token: String, messages: List<OutgoingEnvelope>): List<String>

    /** Attend au plus [waitSeconds] qu'un message arrive (0 = réponse immédiate). */
    fun inbox(token: String, waitSeconds: Int = 0): InboxResponse
    fun ack(token: String, ids: List<String>)
}

/** Erreur renvoyée par le relais. [status] = code HTTP (0 si le serveur est injoignable). */
open class RelayException(val status: Int, message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Jeton refusé : appareil retiré de la famille ou compte supprimé. */
    val isUnauthorized get() = status == 401
    val isNetwork get() = status == 0
}
