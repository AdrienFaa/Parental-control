package eu.parentalcontrol.core.crypto

import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InMemoryEvidenceVaultTest {
    @Test
    fun `purge les messages plus vieux que la durée de conservation`() {
        val vault = InMemoryEvidenceVault()
        val now = Instant.parse("2026-12-10T00:00:00Z")
        vault.store("ancien", "a", now.minus(Duration.ofDays(31)))
        vault.store("recent", "b", now.minus(Duration.ofDays(2)))

        assertEquals(1, vault.purgeExpired(now))
        assertNull(vault.read("ancien"))
        assertEquals("b", vault.read("recent"))
    }
}
