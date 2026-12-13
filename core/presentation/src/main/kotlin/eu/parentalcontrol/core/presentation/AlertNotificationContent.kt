package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.ChildProfile
import java.time.Instant
import java.time.ZoneId

/**
 * Contenu de la notification d'alertes du parent (décision d'Adrien du 10/12/2026) :
 * - courte (écran verrouillé) : le nombre d'alertes et une ligne de points orange par enfant
 *   (un point par paquet, sans niveau de gravité), AUCUNE nature ;
 * - développée (téléphone déverrouillé) : une ligne par paquet d'alertes avec sa nature, l'appli et l'heure.
 *
 * Paquets (13/12/2026) : les alertes d'un même sujet en 30 minutes ne font qu'un point et qu'une ligne
 * (« Détresse possible · 4 alertes »), pour que la notification reste lisible.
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
            val bundled = withAlerts.map { (child, alerts) -> child to AlertBundles.group(alerts) }
            // Un point par paquet ([Group.alertCount] compte les paquets) : la ligne de points reste courte.
            val groups = bundled.map { (child, bundles) -> Group(child.firstName, bundles.size) }
            val rows = bundled
                .flatMap { (child, bundles) -> bundles.map { child to it } }
                .sortedByDescending { it.second.latest.detectedAt }
                .map { (child, bundle) ->
                    val alert = bundle.representative
                    // Paquet : le nombre d'alertes remplace l'appli, pour tenir sur une ligne.
                    val what = if (bundle.size > 1) AlertTexts.count(bundle.size) else alert.source.labelFr
                    Row(
                        nature = "${child.firstName} · ${AlertTexts.nature(alert.category, alert.source)}",
                        meta = "$what · ${RelativeTime.format(bundle.latest.detectedAt, now, zone)}",
                    )
                }
            return AlertNotificationContent(title, groups, rows)
        }
    }
}
