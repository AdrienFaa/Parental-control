package eu.parentalcontrol.server

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLDecoder
import java.security.KeyPairGenerator
import java.security.Signature
import java.time.Instant
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FcmPushNotifierTest {
    private val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val pem = "-----BEGIN PRIVATE KEY-----\n" +
        Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(keys.private.encoded) + "\n-----END PRIVATE KEY-----\n"
    private val accountJson = """
        {"type":"service_account","project_id":"mistercharles-test","private_key_id":"abc",
         "private_key":${Json.encodeToString(kotlinx.serialization.json.JsonPrimitive(pem))},
         "client_email":"relais@mistercharles-test.iam.gserviceaccount.com",
         "token_uri":"https://oauth2.googleapis.com/token"}
    """.trimIndent()

    private class Call(val url: String, val body: String, val bearer: String?)

    private fun notifier(
        calls: MutableList<Call>,
        invalid: MutableList<String> = mutableListOf(),
        sendStatus: Int = 200,
        sendBody: String = "{}",
        now: () -> Instant = { Instant.parse("2026-12-10T16:00:00Z") },
    ) = FcmPushNotifier(
        account = FcmServiceAccount.parse(accountJson),
        onInvalidToken = { invalid += it },
        http = HttpPoster { url, _, body, bearer ->
            calls += Call(url, body, bearer)
            if ("oauth2" in url) 200 to """{"access_token":"ya29.jeton","expires_in":3599,"token_type":"Bearer"}"""
            else sendStatus to sendBody
        },
        executor = { it.run() },
        clock = now,
    )

    @Test
    fun `le message envoyé à Google ne contient aucun contenu`() {
        val calls = mutableListOf<Call>()
        notifier(calls).wake("jeton-appareil")

        val send = calls.single { "fcm.googleapis.com" in it.url }
        assertEquals("https://fcm.googleapis.com/v1/projects/mistercharles-test/messages:send", send.url)
        assertEquals("ya29.jeton", send.bearer)
        val message = Json.parseToJsonElement(send.body).jsonObject["message"]!!.jsonObject
        assertEquals(setOf("token", "data", "android"), message.keys)
        assertEquals("jeton-appareil", message["token"]!!.jsonPrimitive.content)
        assertEquals(mapOf("w" to "1"), message["data"]!!.jsonObject.mapValues { it.value.jsonPrimitive.content })
        val android = message["android"]!!.jsonObject
        assertEquals("HIGH", android["priority"]!!.jsonPrimitive.content)
        assertTrue("notification" !in message.keys && "notification" !in android.keys)
    }

    @Test
    fun `le jeton Google est signé avec la clé du compte de service et réutilisé`() {
        val calls = mutableListOf<Call>()
        val n = notifier(calls)
        n.wake("a")
        n.wake("b")

        val tokenCalls = calls.filter { "oauth2" in it.url }
        assertEquals(1, tokenCalls.size, "un seul jeton OAuth pour deux signaux")
        val assertion = tokenCalls.single().body.split('&').first { it.startsWith("assertion=") }
            .removePrefix("assertion=").let { URLDecoder.decode(it, Charsets.UTF_8) }
        val (header, claims, signature) = assertion.split('.')
        val ok = Signature.getInstance("SHA256withRSA").run {
            initVerify(keys.public)
            update("$header.$claims".encodeToByteArray())
            verify(Base64.getUrlDecoder().decode(signature))
        }
        assertTrue(ok, "signature RS256 valide")
        val payload = Json.parseToJsonElement(Base64.getUrlDecoder().decode(claims).decodeToString()).jsonObject
        assertEquals(FcmPushNotifier.SCOPE, payload["scope"]!!.jsonPrimitive.content)
        assertEquals("relais@mistercharles-test.iam.gserviceaccount.com", payload["iss"]!!.jsonPrimitive.content)
    }

    @Test
    fun `le jeton OAuth est renouvelé avant son expiration`() {
        val calls = mutableListOf<Call>()
        var now = Instant.parse("2026-12-10T16:00:00Z")
        val n = notifier(calls, now = { now })
        n.wake("a")
        now = now.plusSeconds(3400)
        n.wake("b")
        assertEquals(2, calls.count { "oauth2" in it.url })
    }

    @Test
    fun `un jeton d'appareil périmé est oublié`() {
        val invalid = mutableListOf<String>()
        notifier(mutableListOf(), invalid, sendStatus = 404, sendBody = """{"error":{"status":"NOT_FOUND","details":[{"errorCode":"UNREGISTERED"}]}}""")
            .wake("ancien")
        assertEquals(listOf("ancien"), invalid)
    }

    @Test
    fun `une autre erreur de Google ne fait pas oublier le jeton`() {
        val invalid = mutableListOf<String>()
        notifier(mutableListOf(), invalid, sendStatus = 503).wake("bon")
        assertEquals(emptyList(), invalid)
    }

    @Test
    fun `la configuration ne montre jamais la clé`() {
        val config = RelayConfig.fromEnvironment(
            mapOf("RELAY_FCM_SERVICE_ACCOUNT_B64" to Base64.getEncoder().encodeToString(accountJson.encodeToByteArray())),
        )
        assertEquals(accountJson, config.fcmServiceAccountJson)
        assertTrue("PRIVATE" !in config.toString())
        assertTrue("PRIVATE" !in FcmServiceAccount.parse(accountJson).toString())
    }
}
