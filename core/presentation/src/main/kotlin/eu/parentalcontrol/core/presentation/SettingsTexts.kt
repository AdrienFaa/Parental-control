package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.CaptureMode
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.NotificationMode
import eu.parentalcontrol.core.model.Sensitivity
import eu.parentalcontrol.core.model.SourceApp

/**
 * Une ligne de Réglages > Applis surveillées : une appli seule, ou tous les navigateurs ensemble.
 * Les navigateurs sont regroupés sur une ligne (Adrien, 13/12/2026) : six lignes de navigateurs rendaient la liste
 * trop longue (Brave, en bas, passait inaperçu). Le modèle garde une entrée par navigateur (compatibilité réseau).
 */
data class AppToggle(val label: String, val description: String, val apps: List<SourceApp>) {
    /** Allumé si au moins une appli du groupe est lue : couper l'interrupteur coupe alors tout le groupe. */
    fun isOn(settings: MonitoringSettings): Boolean = apps.any { it in settings.apps }
    fun apply(settings: MonitoringSettings, enabled: Boolean): MonitoringSettings = settings.withApps(apps, enabled)
}

/** Résumés affichés à droite des lignes de Réglages. */
object SettingsTexts {
    fun topics(s: MonitoringSettings) = "${s.categories.size} sur ${AlertCategory.entries.size}"
    fun apps(s: MonitoringSettings) = "${appToggles.count { it.isOn(s) }} sur ${appToggles.size}"

    /** Lignes de Réglages > Applis surveillées (et du guide de réglage), dans l'ordre de l'énumération. */
    val appToggles: List<AppToggle> = buildList {
        val browsers = SourceApp.monitored.filter { it.captureMode == CaptureMode.ADDRESS_BAR }
        SourceApp.monitored.forEach { app ->
            when {
                app.captureMode != CaptureMode.ADDRESS_BAR -> add(AppToggle(app.labelFr, appDescription(app), listOf(app)))
                app == browsers.first() -> add(
                    AppToggle("Navigateurs", "${browsers.joinToString(", ") { it.labelFr }}. Recherches et sites ouverts, navigation privée comprise", browsers),
                )
            }
        }
    }
    fun sensitivity(s: MonitoringSettings) = when (s.sensitivity) {
        Sensitivity.CRITICAL_AND_WATCH -> "Toutes"
        Sensitivity.CRITICAL_ONLY -> "Graves"
    }
    fun notifications(s: MonitoringSettings) = when (s.notificationMode) {
        NotificationMode.IMMEDIATE -> "Immédiate"
        NotificationMode.EVENING_DIGEST -> "Résumé 20 h"
    }

    /** Sous-titre d'une appli dans Réglages > Applis surveillées. */
    fun appDescription(app: SourceApp): String = when (app.captureMode) {
        CaptureMode.ADDRESS_BAR -> "Recherches et sites ouverts, navigation privée comprise"
        CaptureMode.SEARCH_BOX -> "Recherches"
        else -> "Messages privés et commentaires"
    }

    /** « WhatsApp, Instagram, Snapchat, TikTok » dans l'ordre de l'énumération. */
    fun appList(apps: Set<SourceApp>): String =
        SourceApp.monitored.filter { it in apps }.joinToString(", ") { it.labelFr }.ifEmpty { "Aucune" }

    /** Messageries seulement (sans les navigateurs), pour « Les textes des messages dans … ». */
    fun messagingAppList(apps: Set<SourceApp>): String =
        SourceApp.monitored.filter { it in apps && it.captureMode == CaptureMode.MESSAGES }.joinToString(", ") { it.labelFr }.ifEmpty { "Aucune" }

    /** Navigateurs et YouTube activés (recherches lues), ou null s'il n'y en a aucun. */
    fun searchAppList(apps: Set<SourceApp>): String? =
        SourceApp.monitored.filter { it in apps && it.isSearch }.joinToString(", ") { it.labelFr }.ifEmpty { null }
}
