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
 * Analyse un texte capté et décide s'il faut alerter.
 * Le MVP n'alerte que pour les problèmes graves : seuil par défaut [Severity.HIGH].
 */
class DetectionPipeline(
    private val classifier: TextClassifier,
    private val minSeverity: Severity = Severity.HIGH,
) {
    fun evaluate(captured: CapturedText): AlertCandidate? {
        val best = classifier.classify(captured.text)
            .filter { it.severity >= minSeverity }
            .maxByOrNull { it.severity }
            ?: return null
        return AlertCandidate(best.category, best.severity, captured.source, captured.capturedAt, best.ruleId)
    }
}
