package eu.parentalcontrol.core.model

import java.time.Instant
import java.util.concurrent.atomic.AtomicLong

/**
 * Compteurs d'activité de l'appli Enfant, pour vérifier qu'elle ne consomme pas trop de batterie
 * (écran debug « Tester l'IA », test batterie de `docs/test-batterie.md`).
 *
 * Uniquement des nombres : jamais de texte, d'appli précise ni d'heure de message. Gardés en mémoire,
 * remis à zéro quand Android redémarre l'appli. Rien n'est envoyé.
 */
object ActivityStats {

    enum class Counter(val labelFr: String) {
        EVENTS("Événements d'accessibilité reçus"),
        EVENTS_SKIPPED("Événements ignorés (écran éteint, appli désactivée)"),
        SCREEN_READS("Lectures d'écran"),
        TEXTS_ALREADY_SEEN("Textes déjà vus (non réanalysés)"),
        TEXTS_TOO_SHORT("Textes ignorés (trop courts, sans mots)"),
        TEXTS_ANALYZED("Textes analysés"),
        ANALYSIS_MS("Temps total d'analyse (ms)"),
        MODEL_LOADS("Chargements du modèle IA"),
        RELAY_REQUESTS("Requêtes au serveur"),
        ALERTS("Alertes envoyées"),
    }

    private val values = Counter.entries.associateWith { AtomicLong() }

    @Volatile var since: Instant = Instant.now()
        private set

    fun increment(counter: Counter, by: Long = 1) {
        values.getValue(counter).addAndGet(by)
    }

    operator fun get(counter: Counter): Long = values.getValue(counter).get()

    fun snapshot(): Map<Counter, Long> = Counter.entries.associateWith { get(it) }

    fun reset() {
        values.values.forEach { it.set(0) }
        since = Instant.now()
    }
}
