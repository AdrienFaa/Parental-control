package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.NotificationMode
import eu.parentalcontrol.core.model.Severity
import java.time.LocalTime

/** Comment une nouvelle alerte est signalée au parent. */
enum class Delivery {
    /** Notification avec son et vibration. */
    ALERT_NOW,

    /** Notification sans bruit (« Pas de bruit la nuit »). */
    SILENT_NOW,

    /** Regroupée dans le résumé du soir (20 h). */
    EVENING_DIGEST,

    /** Sujet, appli ou gravité désactivés dans les réglages : pas de notification. */
    NONE,
}

object NotificationPolicy {
    val QUIET_START: LocalTime = LocalTime.of(22, 0)
    val QUIET_END: LocalTime = LocalTime.of(7, 0)

    /** Les alertes graves sont toujours immédiates et sonores. */
    fun delivery(alert: Alert, settings: MonitoringSettings, localTime: LocalTime): Delivery = when {
        !settings.accepts(alert) -> Delivery.NONE
        alert.severity >= Severity.CRITICAL -> Delivery.ALERT_NOW
        settings.notificationMode == NotificationMode.EVENING_DIGEST -> Delivery.EVENING_DIGEST
        settings.quietNights && isQuiet(localTime) -> Delivery.SILENT_NOW
        else -> Delivery.ALERT_NOW
    }

    fun isQuiet(t: LocalTime): Boolean = !t.isBefore(QUIET_START) || t.isBefore(QUIET_END)
}
