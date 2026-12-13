package eu.parentalcontrol.child.detection

import java.security.MessageDigest
import java.time.Duration
import java.time.Instant

/**
 * Doublons (décision d'Adrien du 13/12/2026) : une même recherche tapée plusieurs fois, ou un même message
 * revu dans une autre appli, ne donne qu'une alerte pendant [window]. Même sujet + même texte (casse et
 * espaces ignorés) = doublon.
 *
 * Ne garde que des empreintes (SHA-256 tronqué) et des heures, jamais le texte : rien n'est lisible en mémoire.
 * Complète le filtre de la capture, qui écarte déjà un écran
 * réaffiché à l'identique ; ce filtre écarte une alerte répétée (ex. adresse différente, même recherche).
 */
class RepeatedFindingFilter(
    private val window: Duration = Duration.ofMinutes(30),
    private val capacity: Int = 500,
) {
    private val lastSeen = LinkedHashMap<Long, Instant>()

    /** true si cette trouvaille est la première du genre dans la fenêtre ; elle est alors retenue. */
    @Synchronized
    fun isNew(finding: Finding): Boolean {
        val at = finding.candidate.detectedAt
        val key = fingerprint(finding.candidate.category.name, finding.evidence)
        val previous = lastSeen[key]
        if (previous != null && Duration.between(previous, at) < window) return false
        lastSeen.remove(key)
        lastSeen[key] = at
        while (lastSeen.size > capacity) lastSeen.remove(lastSeen.keys.first())
        return true
    }

    private fun fingerprint(category: String, evidence: String): Long {
        val normalized = evidence.trim().lowercase().replace(Regex("\\s+"), " ")
        val digest = MessageDigest.getInstance("SHA-256").digest("$category\u0000$normalized".toByteArray())
        return digest.take(8).fold(0L) { acc, b -> (acc shl 8) or (b.toLong() and 0xFF) }
    }
}
