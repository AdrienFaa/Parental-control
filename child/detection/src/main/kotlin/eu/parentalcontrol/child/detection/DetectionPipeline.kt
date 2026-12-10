package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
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
 * Le MVP n'alerte que pour les problèmes graves : seuil par défaut [Severity.HIGH].
 *
 * Messages : le texte passe par [classifier]. Navigateurs : le texte capté est la barre d'adresse
 * après validation ; on en tire la recherche et le site ([WebSearchExtractor]) avant de les analyser
 * ([WebSearchClassifier]).
 */
class DetectionPipeline(
    private val classifier: TextClassifier,
    private val minSeverity: Severity = Severity.HIGH,
) {
    private val webClassifier = WebSearchClassifier(classifier)

    fun analyze(captured: CapturedText): Finding? {
        if (!captured.source.isBrowser) {
            return evaluate(captured)?.let { Finding(it, captured.text) }
        }
        val search = WebSearchExtractor.extract(captured.text) ?: return null
        val candidate = pick(webClassifier.classify(search), captured) ?: return null
        return Finding(candidate, search.evidence())
    }

    /** Analyse d'un message (sans traitement propre aux navigateurs). */
    fun evaluate(captured: CapturedText): AlertCandidate? = pick(classifier.classify(captured.text), captured)

    private fun pick(detections: List<Detection>, captured: CapturedText): AlertCandidate? {
        val best = detections
            .filter { it.severity >= minSeverity }
            .maxByOrNull { it.severity }
            ?: return null
        return AlertCandidate(best.category, best.severity, captured.source, captured.capturedAt, best.ruleId)
    }
}
