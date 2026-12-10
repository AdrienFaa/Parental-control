package eu.parentalcontrol.server

import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DemoLoginTest {
    private val sent = mutableListOf<String>()
    private val store = RelayStore.inMemory()
    private val service = RelayService(
        store,
        RelayConfig(demoLogin = DemoLogin.parse("Test@MisterCharles.test:123456")),
        { email, _ -> sent += email },
        { },
    )
    private val identity = eu.parentalcontrol.core.crypto.DeviceKeys.generate().publicIdentity.toBase64()

    @AfterTest
    fun close() = store.close()

    @Test
    fun `le compte de démonstration accepte son code fixe sans envoyer d'e-mail`() {
        service.startLogin("test@mistercharles.test")
        service.startLogin("test@mistercharles.test") // pas de délai entre deux demandes
        service.verifyLogin("TEST@mistercharles.test", "123456", identity)
        assertEquals(emptyList(), sent)
    }

    @Test
    fun `le code fixe ne marche pour aucune autre adresse`() {
        service.startLogin("parent@example.eu")
        assertEquals(listOf("parent@example.eu"), sent)
        assertFailsWith<ApiError> { service.verifyLogin("parent@example.eu", "123456", identity) }
    }

    @Test
    fun `réglage absent ou invalide = pas de compte de démonstration`() {
        assertNull(DemoLogin.parse(null))
        assertNull(DemoLogin.parse("test@mistercharles.test"))
        assertNull(DemoLogin.parse("test@mistercharles.test:12ab56"))
        assertNull(RelayConfig.fromEnvironment(emptyMap()).demoLogin)
    }
}
