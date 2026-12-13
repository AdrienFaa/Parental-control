package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.ActivityStats
import eu.parentalcontrol.core.model.ActivityStats.Counter
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.CaptureMode
import eu.parentalcontrol.core.model.CapturedText
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant

/** Décision « il faut alerter le parent », sans le texte. */
data class AlertCandidate(
    val category: AlertCategory,
    val severity: Severity,
    val source: SourceApp,
    val detectedAt: Instant,
    val ruleId: String,
)

/**
 * Alerte à envoyer, avec le texte à garder comme message déclencheur (chiffré, 30 jours).
 * Pour un navigateur, ce texte est la recherche ou le site (« Recherche : … »), jamais l'adresse brute.
 * Pas de data class : toString() ne doit pas exposer le texte.
 */
class Finding(val candidate: AlertCandidate, val evidence: String) {
    override fun toString(): String = "Finding(candidate=$candidate, evidenceLength=${evidence.length})"
}

/**
 * Analyse un texte capté et décide s'il faut alerter.
 * Le MVP n'alerte que pour les problèmes graves. Un seul niveau depuis le 13/12/2026 (Adrien) : toute alerte
 * sort en « Grave » ([Severity.CRITICAL]). Seuil de détection par sujet ([Severity.detectionThreshold]) :
 * dès HIGH pour le mal-être, les drogues et l'alcool, CRITICAL pour le reste.
 *
 * Messages : le texte passe par [classifier]. Navigateurs : le texte capté est la barre d'adresse
 * après validation ; on en tire la recherche et le site ([WebSearchExtractor]) avant de les analyser
 * ([WebSearchClassifier]). YouTube : le texte capté est la recherche validée, analysée de la même façon.
 */
class DetectionPipeline(
    private val classifier: TextClassifier,
    private val threshold: (AlertCategory) -> Severity = Severity::detectionThreshold,
) {
    private val webClassifier = WebSearchClassifier(classifier)

    fun analyze(captured: CapturedText): Finding? {
        val search = when (captured.source.captureMode) {
            CaptureMode.ADDRESS_BAR -> WebSearchExtractor.extract(captured.text)
            CaptureMode.SEARCH_BOX -> captured.text.trim().takeIf { it.isNotEmpty() }?.let { WebSearch(query = it, host = null) }
            CaptureMode.MESSAGES, CaptureMode.NONE -> return evaluate(captured)?.let { Finding(it, captured.text) }
        } ?: return null
        val candidate = pick(timed { webClassifier.classify(search) }, captured) ?: return null
        return Finding(candidate, search.evidence())
    }

    /**
     * Analyse d'un message (sans traitement propre aux navigateurs).
     * Les textes sans mots (heures, chiffres, émojis seuls) ne passent pas par l'IA : économie de batterie.
     */
    fun evaluate(captured: CapturedText): AlertCandidate? {
        if (!worthAnalyzing(captured.text)) {
            ActivityStats.increment(Counter.TEXTS_TOO_SHORT)
            return null
        }
        return pick(timed { classifier.classify(captured.text) }, captured)
    }

    private inline fun timed(block: () -> List<Detection>): List<Detection> {
        val start = System.nanoTime()
        return block().also {
            ActivityStats.increment(Counter.TEXTS_ANALYZED)
            ActivityStats.increment(Counter.ANALYSIS_MS, (System.nanoTime() - start) / 1_000_000)
        }
    }

    private fun pick(detections: List<Detection>, captured: CapturedText): AlertCandidate? {
        val best = detections
            .filter { it.severity >= threshold(it.category) }
            .maxByOrNull { it.severity }
            ?: return null
        // Un seul niveau montré au parent : « Grave ».
        return AlertCandidate(best.category, Severity.CRITICAL, captured.source, captured.capturedAt, best.ruleId)
    }

    companion object {
        /** En dessous, le texte ne contient pas de quoi exprimer un danger (« 12:34 », « ok », « 👍👍 »). */
        const val MIN_LETTERS = 3

        /** Vrai si le texte contient au moins [MIN_LETTERS] lettres (toutes langues). */
        fun worthAnalyzing(text: String): Boolean {
            var letters = 0
            for (c in text) if (Character.isLetter(c) && ++letters >= MIN_LETTERS) return true
            return false
        }
    }
}
