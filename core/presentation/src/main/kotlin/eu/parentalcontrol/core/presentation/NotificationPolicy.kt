package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.MonitoringSettings

/** Comment une nouvelle alerte est signalée au parent. */
enum class Delivery {
    /** Notification avec son et vibration. */
    ALERT_NOW,

    /** Sujet ou appli désactivés dans les réglages : pas de notification. */
    NONE,
}

/**
 * Un seul niveau d'alerte, « Grave » (Adrien, 13/12/2026) : toute alerte acceptée par les réglages
 * est notifiée tout de suite, avec son, de jour comme de nuit.
 */
object NotificationPolicy {
    fun delivery(alert: Alert, settings: MonitoringSettings): Delivery =
        if (settings.accepts(alert)) Delivery.ALERT_NOW else Delivery.NONE
}
