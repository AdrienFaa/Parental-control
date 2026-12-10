package eu.parentalcontrol.server

import eu.parentalcontrol.core.sync.api.DeviceRole
import eu.parentalcontrol.core.sync.api.DeviceStatus
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RelayStoreTest {
    @Test
    fun `la purge efface les paquets de plus de 30 jours`() {
        RelayStore.inMemory().use { store ->
            val now = Instant.parse("2026-12-10T00:00:00Z")
            store.createAccount("acc", "p@example.eu", now)
            store.createDevice(DeviceRow("dev", "acc", DeviceRole.PARENT, "id", null, DeviceStatus.ACTIVE), "hash", now)
            store.insertMessage("old", "acc", "x", "dev", "AA==", now.minus(Duration.ofDays(31)), now.minus(Duration.ofDays(1)))
            store.insertMessage("new", "acc", "x", "dev", "AA==", now, now.plus(Duration.ofDays(30)))

            assertEquals(1, store.purge(now))
            assertEquals(listOf("new"), store.inbox("dev", 10).map { it.id })
        }
    }

    @Test
    fun `un enfant jamais confirmé est effacé à l'expiration de l'invitation`() {
        RelayStore.inMemory().use { store ->
            val now = Instant.parse("2026-12-10T00:00:00Z")
            store.createAccount("acc", "p@example.eu", now)
            store.createInvite(InviteRow("inv", "acc", "parent", "123456", now.plusSeconds(600), null, eu.parentalcontrol.core.sync.api.InviteStatus.WAITING))
            store.claimInvite("inv", DeviceRow("child", "acc", DeviceRole.CHILD, "id", null, DeviceStatus.PENDING), "h", now)

            store.purge(now.plusSeconds(601))
            assertTrue(store.devices("acc").isEmpty())
        }
    }
}
