package eu.parentalcontrol.server

import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Limite simple par clé (adresse IP) et par minute, contre l'essai de codes en rafale.
 * En mémoire : suffisant pour un seul serveur.
 */
class RateLimiter(private val maxPerMinute: Int, private val clock: () -> Instant = Instant::now) {
    private val windows = ConcurrentHashMap<String, Pair<Long, Int>>()

    fun tryAcquire(key: String): Boolean {
        val minute = clock().epochSecond / 60
        val (_, count) = windows.compute(key) { _, current ->
            if (current == null || current.first != minute) minute to 1 else current.first to current.second + 1
        }!!
        if (windows.size > 10_000) windows.entries.removeIf { it.value.first != minute }
        return count <= maxPerMinute
    }
}
