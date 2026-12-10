package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.MonitoringSettings

enum class AlertFilter { ALL, UNREAD }

/**
 * Boîte d'alertes du parent, tous enfants confondus : filtre par enfant, « à lire », réglages.
 * Les alertes sont triées de la plus récente à la plus ancienne.
 */
data class AlertInbox(
    val alerts: List<Alert>,
    val seen: Set<String> = emptySet(),
) {
    fun isSeen(alertId: String) = alertId in seen

    fun forChild(childId: String, settings: MonitoringSettings): List<Alert> =
        alerts.filter { it.childId == childId && settings.accepts(it) }.sortedByDescending { it.detectedAt }

    fun unread(childId: String, settings: MonitoringSettings): List<Alert> =
        forChild(childId, settings).filterNot { isSeen(it.id) }

    fun visible(childId: String, settings: MonitoringSettings, filter: AlertFilter): List<Alert> = when (filter) {
        AlertFilter.ALL -> forChild(childId, settings)
        AlertFilter.UNREAD -> unread(childId, settings)
    }

    fun markSeen(alertId: String) = copy(seen = seen + alertId)
}
