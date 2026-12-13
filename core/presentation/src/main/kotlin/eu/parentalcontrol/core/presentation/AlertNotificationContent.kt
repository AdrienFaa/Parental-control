package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.ChildProfile
import eu.parentalcontrol.core.model.Severity
import java.time.Instant
import java.time.ZoneId

/** Couleur d'un point : orange pour « Grave », gris pour « À surveiller ». */
enum class DotTone { PROBLEM, WATCH }

fun Severity.dotTone(): DotTone = if (this >= Severity.CRITICAL) DotTone.PROBLEM else DotTone.WATCH

/**
 * Contenu de la notification d'alertes du parent (décision d'Adrien du 10/12/2026) :
 * - courte (écran verrouillé) : le nombre d'alertes et une ligne de points par enfant, AUCUNE nature ;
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
    data class Group(val childName: String, val dots: List<DotTone>)
    data class Row(val tone: DotTone, val nature: String, val meta: String)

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
            val groups = bundled.map { (child, bundles) ->
                // Les points graves d'abord : on voit l'urgence sans lire.
                Group(child.firstName, bundles.sortedByDescending { it.severity }.map { it.severity.dotTone() })
            }
            val rows = bundled
                .flatMap { (child, bundles) -> bundles.map { child to it } }
                .sortedWith(compareByDescending<Pair<ChildProfile, AlertBundle>> { it.second.severity }.thenByDescending { it.second.latest.detectedAt })
                .map { (child, bundle) ->
                    val alert = bundle.representative
                    // Paquet : le nombre d'alertes remplace la liste des applis, pour tenir sur une ligne.
                    val what = if (bundle.size > 1) AlertTexts.count(bundle.size) else alert.source.labelFr
                    Row(
                        tone = bundle.severity.dotTone(),
                        nature = "${child.firstName} · ${AlertTexts.nature(alert.category, alert.source)}",
                        meta = "${bundle.severity.labelFr} · $what · ${RelativeTime.format(bundle.latest.detectedAt, now, zone)}",
                    )
                }
            return AlertNotificationContent(title, groups, rows)
        }
    }
}
