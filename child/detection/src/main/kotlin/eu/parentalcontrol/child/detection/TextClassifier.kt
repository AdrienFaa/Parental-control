package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity

/** Résultat d'analyse d'un texte. Ne contient jamais le texte analysé. */
data class Detection(
    val category: AlertCategory,
    val severity: Severity,
    /** Identifiant de la règle ou du modèle à l'origine de la détection (pour le débogage). */
    val ruleId: String,
)

/**
 * Point d'extension pour l'IA sur l'appareil. Le MVP démarre avec [KeywordClassifier] ;
 * le modèle définitif (choix en cours) devra implémenter cette même interface
 * et tourner entièrement hors ligne.
 */
fun interface TextClassifier {
    fun classify(text: String): List<Detection>
}
