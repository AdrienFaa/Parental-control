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

    /** Un paquet est lu quand toutes ses alertes le sont. */
    fun isSeen(bundle: AlertBundle) = bundle.alerts.all { isSeen(it.id) }

    /** Alertes de l'enfant regroupées en paquets (même sujet, 30 min), du plus récent au plus ancien. */
    fun bundles(childId: String, settings: MonitoringSettings): List<AlertBundle> = AlertBundles.group(forChild(childId, settings))

    fun unreadBundles(childId: String, settings: MonitoringSettings): List<AlertBundle> =
        bundles(childId, settings).filterNot { isSeen(it) }

    fun visibleBundles(childId: String, settings: MonitoringSettings, filter: AlertFilter): List<AlertBundle> = when (filter) {
        AlertFilter.ALL -> bundles(childId, settings)
        AlertFilter.UNREAD -> unreadBundles(childId, settings)
    }

    /** Le paquet qui contient cette alerte (paquets calculés avec les réglages de l'enfant). */
    fun bundleOf(alertId: String, settings: MonitoringSettings): AlertBundle? {
        val alert = alerts.firstOrNull { it.id == alertId } ?: return null
        return bundles(alert.childId, settings).firstOrNull { b -> b.alerts.any { it.id == alertId } }
    }
}
