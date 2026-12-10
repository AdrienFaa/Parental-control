package eu.parentalcontrol.core.crypto

import eu.parentalcontrol.core.model.PrivacyPolicy
import java.time.Duration
import java.time.Instant

/**
 * Coffre du message déclencheur, sur l'appareil de l'enfant.
 *
 * Seul le message qui a provoqué une alerte y entre. L'implémentation Android
 * devra chiffrer au repos (clé dans l'Android Keystore) ; l'implémentation reste à écrire.
 */
interface EvidenceVault {
    fun store(alertId: String, message: String, storedAt: Instant)

    /** Renvoie le message s'il existe encore, sinon null (expiré ou supprimé). */
    fun read(alertId: String): String?

    fun delete(alertId: String)

    /** Supprime tout ce qui est plus ancien que [retention]. À appeler régulièrement. */
    fun purgeExpired(now: Instant, retention: Duration = PrivacyPolicy.EVIDENCE_RETENTION): Int
}

/** Version en mémoire, pour les tests et les prototypes uniquement (pas de chiffrement). */
class InMemoryEvidenceVault : EvidenceVault {
    private val entries = mutableMapOf<String, Pair<String, Instant>>()

    @Synchronized
    override fun store(alertId: String, message: String, storedAt: Instant) {
        entries[alertId] = message to storedAt
    }

    @Synchronized
    override fun read(alertId: String): String? = entries[alertId]?.first

    @Synchronized
    override fun delete(alertId: String) {
        entries.remove(alertId)
    }

    @Synchronized
    override fun purgeExpired(now: Instant, retention: Duration): Int {
        val limit = now.minus(retention)
        val expired = entries.filterValues { (_, storedAt) -> storedAt.isBefore(limit) }.keys
        expired.forEach(entries::remove)
        return expired.size
    }
}
