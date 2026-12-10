package eu.parentalcontrol.core.model

import java.time.Duration
import java.time.Instant

/**
 * Alerte envoyée au parent. Par défaut elle ne contient AUCUN texte du message :
 * seulement catégorie, gravité, appli et heure. Le message déclencheur reste sur
 * l'appareil de l'enfant et n'est transmis (chiffré de bout en bout) que si le parent le demande.
 */
data class Alert(
    val id: String,
    val childId: String,
    val category: AlertCategory,
    val severity: Severity,
    val source: SourceApp,
    val detectedAt: Instant,
    /** true tant que le message déclencheur est encore disponible sur l'appareil de l'enfant. */
    val evidenceAvailable: Boolean,
)

object PrivacyPolicy {
    /** Durée de conservation du message déclencheur (décidé avec Adrien : ~30 jours). */
    val EVIDENCE_RETENTION: Duration = Duration.ofDays(30)
}
