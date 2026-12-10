package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.crypto.DeviceKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PairingCodeTest {
    @Test
    fun `accepte le code saisi avec ou sans espaces`() {
        assertEquals(PairingCode("123456", null), PairingCode.parse("123 456"))
        assertEquals(PairingCode("123456", null), PairingCode.parse(" 123-456 "))
    }

    @Test
    fun `lit le QR code et vérifie la clé du parent`() {
        val identity = DeviceKeys.generate().publicIdentity
        val parsed = PairingCode.parse(PairingCode.qrPayload("654321", identity))!!
        assertEquals("654321", parsed.code)
        assertTrue(PairingCode.matches(parsed.parentKeyDigest!!, identity))
    }

    @Test
    fun `refuse les codes illisibles`() {
        assertNull(PairingCode.parse("12345"))
        assertNull(PairingCode.parse("abcdef"))
        assertNull(PairingCode.parse("pcpair:1:123456"))
    }
}
