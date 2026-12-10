package eu.parentalcontrol.core.sync

import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StoredEvidenceVaultTest {
    @Test
    fun `garde le message, le relit après redémarrage et l'efface après 30 jours`() {
        val storage = InMemorySecureStorage()
        val now = Instant.parse("2026-12-10T00:00:00Z")
        StoredEvidenceVault(storage).store("a", "texte", now.minus(Duration.ofDays(31)))
        StoredEvidenceVault(storage).store("b", "autre", now)

        val reopened = StoredEvidenceVault(storage)
        assertEquals("texte", reopened.read("a"))
        assertEquals(1, reopened.purgeExpired(now))
        assertNull(reopened.read("a"))
        assertEquals("autre", reopened.read("b"))
    }
}
