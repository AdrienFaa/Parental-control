package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.ChildProfile
import java.time.Instant
import java.time.ZoneId

/**
 * Contenu de la notification d'alertes du parent (décision d'Adrien du 10/12/2026) :
 * - courte (écran verrouillé) : le nombre d'alertes et une ligne de points orange par enfant
 *   (un point par alerte, toutes « Grave »), AUCUNE nature ;
 * - développée (téléphone déverrouillé) : une ligne par alerte avec sa nature, l'appli et l'heure.
 */
data class AlertNotificationContent(
    val title: String,
    val groups: List<Group>,
    val rows: List<Row>,
) {
    data class Group(val childName: String, val alertCount: Int)
    data class Row(val nature: String, val meta: String)

    companion object {
        /** null s'il n'y a rien à notifier. */
        fun build(
            unread: List<Pair<ChildProfile, List<Alert>>>,
            now: Instant,
            zone: ZoneId,
        ): AlertNotificationContent? {
            val withAlerts = unread.filter { it.second.isNotEmpty() }
            val count = withAlerts.sumOf { it.second.size }
            if (count == 0) return null
            val title = if (count == 1) "1 nouvelle alerte" else "$count nouvelles alertes"
            val groups = withAlerts.map { (child, alerts) ->
                Group(child.firstName, alerts.size)
            }
            val rows = withAlerts
                .flatMap { (child, alerts) -> alerts.map { child to it } }
                .sortedByDescending { it.second.detectedAt }
                .map { (child, alert) ->
                    Row(
                        nature = "${child.firstName} · ${AlertTexts.nature(alert.category, alert.source)}",
                        meta = "${alert.severity.labelFr} · ${alert.source.labelFr} · ${RelativeTime.format(alert.detectedAt, now, zone)}",
                    )
                }
            return AlertNotificationContent(title, groups, rows)
        }
    }
}
