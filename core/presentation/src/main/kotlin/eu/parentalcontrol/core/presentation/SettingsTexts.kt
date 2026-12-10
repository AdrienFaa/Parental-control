package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.NotificationMode
import eu.parentalcontrol.core.model.Sensitivity
import eu.parentalcontrol.core.model.SourceApp

/** Résumés affichés à droite des lignes de Réglages. */
object SettingsTexts {
    fun topics(s: MonitoringSettings) = "${s.categories.size} sur ${AlertCategory.entries.size}"
    fun apps(s: MonitoringSettings) = "${s.apps.size} sur ${SourceApp.entries.size}"
    fun sensitivity(s: MonitoringSettings) = when (s.sensitivity) {
        Sensitivity.CRITICAL_AND_WATCH -> "Toutes"
        Sensitivity.CRITICAL_ONLY -> "Graves"
    }
    fun notifications(s: MonitoringSettings) = when (s.notificationMode) {
        NotificationMode.IMMEDIATE -> "Immédiate"
        NotificationMode.EVENING_DIGEST -> "Résumé 20 h"
    }

    /** « WhatsApp, Instagram, Snapchat, TikTok » dans l'ordre de l'énumération. */
    fun appList(apps: Set<SourceApp>): String =
        SourceApp.entries.filter { it in apps }.joinToString(", ") { it.labelFr }.ifEmpty { "Aucune" }
}
