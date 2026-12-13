package eu.parentalcontrol.server

import kotlin.test.Test
import kotlin.test.assertEquals

class ClientAddressTest {
    @Test
    fun `sans proxy, l'en-tete est ignore`() {
        assertEquals("10.0.0.5", clientAddress("10.0.0.5", "1.2.3.4", behindProxy = false))
    }

    @Test
    fun `derriere Caddy, l'adresse reelle est la derniere`() {
        assertEquals("203.0.113.9", clientAddress("172.18.0.3", "203.0.113.9", behindProxy = true))
        // Valeur inventée par le client placée avant : ignorée.
        assertEquals("203.0.113.9", clientAddress("172.18.0.3", "6.6.6.6, 203.0.113.9", behindProxy = true))
    }

    @Test
    fun `derriere Caddy sans en-tete, repli sur l'adresse de connexion`() {
        assertEquals("172.18.0.3", clientAddress("172.18.0.3", null, behindProxy = true))
        assertEquals("172.18.0.3", clientAddress("172.18.0.3", " ", behindProxy = true))
    }
}
