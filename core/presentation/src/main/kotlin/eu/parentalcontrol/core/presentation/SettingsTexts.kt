package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.CaptureMode
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.NotificationMode
import eu.parentalcontrol.core.model.Sensitivity
import eu.parentalcontrol.core.model.SourceApp

/** Résumés affichés à droite des lignes de Réglages. */
object SettingsTexts {
    fun topics(s: MonitoringSettings) = "${s.categories.size} sur ${AlertCategory.entries.size}"
    fun apps(s: MonitoringSettings) = "${s.apps.count { it.isMonitored }} sur ${SourceApp.monitored.size}"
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
