package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import java.time.Duration
import java.time.Instant

/**
 * Paquet d'alertes (décision d'Adrien du 13/12/2026) : les alertes d'un même enfant sur un même sujet,
 * repérées dans les [AlertBundles.WINDOW] qui suivent la première, forment une seule alerte pour le parent.
 * Une seule sonnerie par paquet ; chaque message reste consultable au cas par cas.
 *
 * [alerts] va de la plus récente à la plus ancienne.
 */
data class AlertBundle(val alerts: List<Alert>) {
    init {
        require(alerts.isNotEmpty())
    }

    /** La première alerte du paquet : son identifiant sert d'identifiant au paquet. */
    val first: Alert get() = alerts.last()
    val latest: Alert get() = alerts.first()
    val id: String get() = first.id
    val childId: String get() = first.childId
    val category: AlertCategory get() = first.category
    val severity: Severity get() = alerts.maxOf { it.severity }
    val size: Int get() = alerts.size

    /** Applis concernées, sans doublon, de la plus récente à la plus ancienne. */
    val sources: List<SourceApp> get() = alerts.map { it.source }.distinct()

    /** Alerte qui représente le paquet dans les textes : la plus grave, puis la plus récente. */
    val representative: Alert get() = alerts.maxWith(compareBy<Alert> { it.severity }.thenBy { it.detectedAt })
}

object AlertBundles {
    /** Durée d'un paquet, comptée depuis sa première alerte. Au-delà, une nouvelle alerte sonne de nouveau. */
    val WINDOW: Duration = Duration.ofMinutes(30)

    /**
     * Même enfant, même sujet. Une recherche et un message ne se mélangent pas : leur titre diffère
     * (« Contenu sexuel » pour une recherche, « Contact inquiétant » pour un message).
     */
    private fun key(alert: Alert) = Triple(alert.childId, alert.category, alert.source.isSearch)

    /** Regroupe les alertes en paquets, du paquet le plus récent au plus ancien. */
    fun group(alerts: List<Alert>, window: Duration = WINDOW): List<AlertBundle> {
        val open = mutableMapOf<Triple<String, AlertCategory, Boolean>, Pair<Instant, MutableList<Alert>>>()
        val bundles = mutableListOf<MutableList<Alert>>()
        alerts.sortedWith(compareBy<Alert> { it.detectedAt }.thenBy { it.id }).forEach { alert ->
            val key = key(alert)
            val current = open[key]
            if (current != null && alert.detectedAt < current.first + window) {
                current.second += alert
            } else {
                val list = mutableListOf(alert)
                bundles += list
                open[key] = alert.detectedAt to list
            }
        }
        return bundles
            .map { AlertBundle(it.reversed()) }
            .sortedWith(compareByDescending<AlertBundle> { it.latest.detectedAt }.thenByDescending { it.id })
    }

    /** true si cette alerte ouvre un nouveau paquet (et doit donc sonner), false si elle s'ajoute à un paquet. */
    fun opensBundle(alert: Alert, all: List<Alert>, window: Duration = WINDOW): Boolean =
        group(all.filter { key(it) == key(alert) && it.id != alert.id } + alert, window)
            .any { it.id == alert.id }

    /**
     * true si cette alerte est plus grave que toutes celles déjà dans son paquet : une alerte Grave qui
     * arrive après une alerte moins grave du même sujet doit sonner (les graves sont toujours sonores).
     */
    fun raisesSeverity(alert: Alert, all: List<Alert>, window: Duration = WINDOW): Boolean {
        val bundle = group(all.filter { key(it) == key(alert) && it.id != alert.id } + alert, window)
            .first { b -> b.alerts.any { it.id == alert.id } }
        return bundle.alerts.filter { it.id != alert.id }.all { it.severity < alert.severity }
    }

    /** Annonce des alertes d'une synchro : sonnerie, ou mise à jour sans bruit de la notification. */
    enum class Announce { RING, SILENT_UPDATE }

    /**
     * Comment annoncer les alertes arrivées à une synchro : le téléphone ne sonne que si une alerte
     * ouvre un nouveau paquet ou en augmente la gravité ; une alerte qui s'ajoute à un paquet met la
     * notification à jour sans bruit.
     *
     * [fresh] : les nouvelles alertes et leur [Delivery] ([NotificationPolicy]) ; [all] : toutes les alertes
     * connues, nouvelles comprises. null s'il n'y a rien à montrer.
     */
    fun announce(fresh: List<Pair<Alert, Delivery>>, all: List<Alert>): Announce? {
        val shown = fresh.filter { it.second == Delivery.ALERT_NOW }.map { it.first }
        if (shown.isEmpty()) return null
        return if (shown.any { opensBundle(it, all) || raisesSeverity(it, all) }) Announce.RING else Announce.SILENT_UPDATE
    }
}
