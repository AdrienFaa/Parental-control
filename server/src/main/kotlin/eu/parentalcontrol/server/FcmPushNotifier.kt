package eu.parentalcontrol.server

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Compte de service Firebase (fichier JSON téléchargé dans la console Firebase). Secret : il ne doit
 * jamais être commité ni journalisé. Sur Scaleway, il arrive par le secret GitHub FCM_SERVICE_ACCOUNT_JSON.
 */
@Serializable
data class FcmServiceAccount(
    @SerialName("project_id") val projectId: String,
    @SerialName("client_email") val clientEmail: String,
    @SerialName("private_key") val privateKeyPem: String,
    @SerialName("token_uri") val tokenUri: String = "https://oauth2.googleapis.com/token",
) {
    override fun toString() = "FcmServiceAccount(projectId=$projectId)"

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun parse(text: String): FcmServiceAccount = json.decodeFromString(serializer(), text)
    }
}

/** Appel HTTP minimal (remplaçable dans les tests). Renvoie le code HTTP et le corps de la réponse. */
fun interface HttpPoster {
    fun post(url: String, contentType: String, body: String, bearer: String?): Pair<Int, String>
}

class JdkHttpPoster : HttpPoster {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    override fun post(url: String, contentType: String, body: String, bearer: String?): Pair<Int, String> {
        val request = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", contentType)
            .apply { if (bearer != null) header("Authorization", "Bearer $bearer") }
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        return response.statusCode() to response.body()
    }
}

/**
 * Signal de réveil par Firebase Cloud Messaging (API HTTP v1).
 *
 * Le message ne contient **aucun contenu** : seulement `{"w":"1"}`, en priorité haute pour réveiller le
 * téléphone en veille. L'appli va ensuite chercher ses paquets chiffrés sur le relais et affiche elle-même
 * la notification. Google ne voit donc que le jeton de l'appareil et l'heure du signal.
 *
 * L'envoi est asynchrone : il ne retarde jamais la réponse du relais. Un jeton refusé par Google
 * (appli désinstallée) est oublié via [onInvalidToken].
 */
class FcmPushNotifier(
    private val account: FcmServiceAccount,
    private val onInvalidToken: (String) -> Unit,
    private val http: HttpPoster = JdkHttpPoster(),
    private val executor: Executor = Executors.newFixedThreadPool(2) { r -> Thread(r, "fcm").apply { isDaemon = true } },
    private val clock: () -> Instant = Instant::now,
) : PushNotifier {
    private val log = LoggerFactory.getLogger("Push")
    private val privateKey: PrivateKey = parsePrivateKey(account.privateKeyPem)
    private var accessToken: String? = null
    private var accessTokenExpiresAt: Instant = Instant.EPOCH

    override fun wake(pushToken: String) {
        executor.execute {
            try {
                send(pushToken)
            } catch (e: Exception) {
                // Seulement le type d'erreur : ni jeton ni réponse complète dans les journaux.
                log.warn("Signal de réveil non envoyé : {}", e.javaClass.simpleName)
            }
        }
    }

    internal fun send(pushToken: String) {
        val (status, body) = http.post(
            "https://fcm.googleapis.com/v1/projects/${account.projectId}/messages:send",
            "application/json; charset=UTF-8",
            wakeMessage(pushToken),
            accessToken(),
        )
        when {
            status in 200..299 -> Unit
            status == 404 || (status == 400 && "UNREGISTERED" in body) || (status == 400 && "registration token" in body) -> {
                log.info("Jeton de notification périmé, oublié")
                onInvalidToken(pushToken)
            }
            status == 401 -> {
                invalidateAccessToken()
                log.warn("Signal de réveil refusé par Google (401)")
            }
            else -> log.warn("Signal de réveil refusé par Google ({})", status)
        }
    }

    @Synchronized
    private fun invalidateAccessToken() {
        accessToken = null
    }

    /** Jeton OAuth2 (1 h) obtenu en échange d'un JWT signé avec la clé du compte de service. */
    @Synchronized
    internal fun accessToken(): String {
        val now = clock()
        accessToken?.let { if (now.isBefore(accessTokenExpiresAt)) return it }
        val form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", Charsets.UTF_8) +
            "&assertion=" + URLEncoder.encode(signedJwt(now), Charsets.UTF_8)
        val (status, body) = http.post(account.tokenUri, "application/x-www-form-urlencoded", form, null)
        if (status !in 200..299) throw IllegalStateException("Jeton Google refusé ($status)")
        val response = Json.parseToJsonElement(body).jsonObject
        val token = response["access_token"]!!.jsonPrimitive.content
        val expiresIn = response["expires_in"]?.jsonPrimitive?.content?.toLongOrNull() ?: 3600
        accessToken = token
        // Renouvelé 5 minutes avant l'expiration.
        accessTokenExpiresAt = now.plusSeconds((expiresIn - 300).coerceAtLeast(60))
        return token
    }

    internal fun signedJwt(now: Instant): String {
        val header = """{"alg":"RS256","typ":"JWT"}"""
        val claims = buildJsonObject {
            put("iss", account.clientEmail)
            put("scope", SCOPE)
            put("aud", account.tokenUri)
            put("iat", now.epochSecond)
            put("exp", now.epochSecond + 3600)
        }.toString()
        val unsigned = b64(header.encodeToByteArray()) + "." + b64(claims.encodeToByteArray())
        val signature = Signature.getInstance("SHA256withRSA").run {
            initSign(privateKey)
            update(unsigned.encodeToByteArray())
            sign()
        }
        return unsigned + "." + b64(signature)
    }

    companion object {
        const val SCOPE = "https://www.googleapis.com/auth/firebase.messaging"

        /** Message FCM sans contenu : données `w=1`, priorité haute, regroupé et valable 1 jour. */
        fun wakeMessage(pushToken: String): String = buildJsonObject {
            putJsonObject("message") {
                put("token", pushToken)
                putJsonObject("data") { put("w", "1") }
                putJsonObject("android") {
                    put("priority", "HIGH")
                    put("ttl", "86400s")
                    // Plusieurs signaux en attente n'en font qu'un : le téléphone relira tout d'un coup.
                    put("collapse_key", "wake")
                }
            }
        }.toString()

        private fun b64(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

        private fun parsePrivateKey(pem: String): PrivateKey {
            val der = Base64.getMimeDecoder().decode(
                pem.replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", "").trim(),
            )
            return KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(der))
        }
    }
}
