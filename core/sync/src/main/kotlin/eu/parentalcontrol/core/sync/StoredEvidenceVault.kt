package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.crypto.EvidenceVault
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant

/**
 * Coffre du message déclencheur, rangé dans un [SecureStorage] : sur Android, chiffré au repos par une clé
 * de l'Android Keystore (voir KeystoreSecureStorage). Survit au redémarrage du téléphone, effacé après 30 jours.
 */
class StoredEvidenceVault(storage: SecureStorage, private val maxEntries: Int = 500) : EvidenceVault {
    private val store = LinkStore(storage)

    @Serializable
    private class Entry(val alertId: String, val text: String, val storedAtEpochSeconds: Long)

    @Synchronized
    override fun store(alertId: String, message: String, storedAt: Instant) {
        val entries = entries().filterNot { it.alertId == alertId } + Entry(alertId, message, storedAt.epochSecond)
        save(entries.takeLast(maxEntries))
    }

    @Synchronized
    override fun read(alertId: String): String? = entries().firstOrNull { it.alertId == alertId }?.text

    @Synchronized
    override fun delete(alertId: String) = save(entries().filterNot { it.alertId == alertId })

    @Synchronized
    override fun purgeExpired(now: Instant, retention: Duration): Int {
        val limit = now.minus(retention).epochSecond
        val entries = entries()
        val kept = entries.filter { it.storedAtEpochSeconds >= limit }
        if (kept.size != entries.size) save(kept)
        return entries.size - kept.size
    }

    private fun entries() = store.readList(KEY, Entry.serializer())

    private fun save(entries: List<Entry>) = store.writeList(KEY, Entry.serializer(), entries)

    private companion object {
        const val KEY = "evidence_vault"
    }
}
