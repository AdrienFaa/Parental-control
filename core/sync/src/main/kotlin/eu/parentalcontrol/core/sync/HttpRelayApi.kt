package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.model.ActivityStats
import eu.parentalcontrol.core.sync.api.AckRequest
import eu.parentalcontrol.core.sync.api.ClaimRequest
import eu.parentalcontrol.core.sync.api.ClaimResponse
import eu.parentalcontrol.core.sync.api.DeviceDto
import eu.parentalcontrol.core.sync.api.ErrorResponse
import eu.parentalcontrol.core.sync.api.InboxResponse
import eu.parentalcontrol.core.sync.api.InviteResponse
import eu.parentalcontrol.core.sync.api.InviteStatusResponse
import eu.parentalcontrol.core.sync.api.LoginStartRequest
import eu.parentalcontrol.core.sync.api.LoginVerifyRequest
import eu.parentalcontrol.core.sync.api.OutgoingEnvelope
import eu.parentalcontrol.core.sync.api.PushTokenRequest
import eu.parentalcontrol.core.sync.api.PushTokenResponse
import eu.parentalcontrol.core.sync.api.RelayProtocol
import eu.parentalcontrol.core.sync.api.SendRequest
import eu.parentalcontrol.core.sync.api.SendResponse
import eu.parentalcontrol.core.sync.api.SessionResponse
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.serializer
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder

/**
 * Client HTTP du relais, sans dépendance (HttpURLConnection marche sur Android comme sur un PC).
 *
 * [baseUrl] : en local depuis l'émulateur Android, `http://10.0.2.2:8080` (10.0.2.2 = le PC hôte).
 * En production : une adresse HTTPS hébergée en UE.
 */
class HttpRelayApi(baseUrl: String) : RelayApi {
    private val base = baseUrl.trimEnd('/') + RelayProtocol.VERSION_PREFIX
    private val json = RelayProtocol.json

    override fun startLogin(email: String) {
        call<Unit>("POST", "/auth/start", null, body(LoginStartRequest(email)))
    }

    override fun verifyLogin(request: LoginVerifyRequest): SessionResponse =
        call("POST", "/auth/verify", null, body(request))

    override fun createInvite(token: String): InviteResponse = call("POST", "/pairing/invites", token)

    override fun inviteStatus(token: String, inviteId: String): InviteStatusResponse =
        call("GET", "/pairing/invites/${enc(inviteId)}", token)

    override fun confirmInvite(token: String, inviteId: String) {
        call<Unit>("POST", "/pairing/invites/${enc(inviteId)}/confirm", token)
    }

    override fun claimInvite(request: ClaimRequest): ClaimResponse = call("POST", "/pairing/claim", null, body(request))

    override fun me(token: String): DeviceDto = call("GET", "/devices/me", token)

    override fun removeDevice(token: String, deviceId: String) {
        call<Unit>("DELETE", "/devices/${enc(deviceId)}", token)
    }

    override fun setPushToken(token: String, pushToken: String?): Boolean =
        call<PushTokenResponse>("PUT", "/devices/me/push", token, body(PushTokenRequest(pushToken))).pushEnabled

    override fun deleteAccount(token: String) {
        call<Unit>("DELETE", "/account", token)
    }

    override fun send(token: String, messages: List<OutgoingEnvelope>): List<String> =
        call<SendResponse>("POST", "/messages", token, body(SendRequest(messages))).ids

    override fun inbox(token: String, waitSeconds: Int): InboxResponse =
        call("GET", "/messages?wait=${waitSeconds.coerceIn(0, RelayProtocol.MAX_WAIT_SECONDS)}", token, readTimeoutSeconds = waitSeconds + 15)

    override fun ack(token: String, ids: List<String>) {
        if (ids.isNotEmpty()) call<Unit>("POST", "/messages/ack", token, body(AckRequest(ids)))
    }

    private inline fun <reified T> body(value: T): String = json.encodeToString(serializer<T>(), value)

    private inline fun <reified T> call(
        method: String,
        path: String,
        token: String?,
        body: String? = null,
        readTimeoutSeconds: Int = 20,
    ): T = request(method, path, token, body, readTimeoutSeconds, serializer<T>())

    private fun <T> request(
        method: String,
        path: String,
        token: String?,
        body: String?,
        readTimeoutSeconds: Int,
        deserializer: KSerializer<T>,
    ): T {
        // Compteur du test batterie (nombre de requêtes seulement, rien sur leur contenu).
        ActivityStats.increment(ActivityStats.Counter.RELAY_REQUESTS)
        val connection = try {
            URI(base + path).toURL().openConnection() as HttpURLConnection
        } catch (e: IOException) {
            throw RelayException(0, "Serveur injoignable", e)
        }
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = readTimeoutSeconds * 1000
            connection.setRequestProperty("Accept", "application/json")
            // Identifie un client non-navigateur (certains tunnels affichent sinon une page d'avertissement).
            connection.setRequestProperty("User-Agent", "parental-control-app/1")
            token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.encodeToByteArray()) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { it.readBytes().decodeToString() }.orEmpty()
            if (status !in 200..299) {
                val reason = runCatching { json.decodeFromString(ErrorResponse.serializer(), text).error }.getOrNull()
                throw RelayException(status, reason ?: "Erreur du serveur ($status)")
            }
            @Suppress("UNCHECKED_CAST")
            return when {
                deserializer == Unit.serializer() -> Unit as T
                // Réponse vide (ancien relais, 204) : valeurs par défaut.
                text.isBlank() -> json.decodeFromString(deserializer, "{}")
                else -> json.decodeFromString(deserializer, text)
            }
        } catch (e: IOException) {
            throw RelayException(0, "Serveur injoignable", e)
        } finally {
            connection.disconnect()
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
}
