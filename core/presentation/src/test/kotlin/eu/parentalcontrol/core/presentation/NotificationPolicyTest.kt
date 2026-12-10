package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.NotificationMode
import eu.parentalcontrol.core.model.Severity
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class NotificationPolicyTest {
    private val watch = alert("w")
    private val critical = alert("c", severity = Severity.CRITICAL)
    private val noon = LocalTime.NOON
    private val night = LocalTime.of(23, 30)

    @Test fun criticalAlwaysImmediate() {
        val digestQuiet = MonitoringSettings(notificationMode = NotificationMode.EVENING_DIGEST, quietNights = true)
        assertEquals(Delivery.ALERT_NOW, NotificationPolicy.delivery(critical, digestQuiet, night))
    }

    @Test fun watchFollowsSettings() {
        assertEquals(Delivery.ALERT_NOW, NotificationPolicy.delivery(watch, MonitoringSettings(), noon))
        assertEquals(Delivery.SILENT_NOW, NotificationPolicy.delivery(watch, MonitoringSettings(), night))
        assertEquals(Delivery.ALERT_NOW, NotificationPolicy.delivery(watch, MonitoringSettings(quietNights = false), night))
        assertEquals(Delivery.EVENING_DIGEST, NotificationPolicy.delivery(watch, MonitoringSettings(notificationMode = NotificationMode.EVENING_DIGEST), noon))
    }

    @Test fun disabledTopicNeverNotifies() {
        val off = MonitoringSettings().withCategory(AlertCategory.HARASSMENT, false)
        assertEquals(Delivery.NONE, NotificationPolicy.delivery(critical, off, noon))
    }

    @Test fun quietWindow() {
        assert(NotificationPolicy.isQuiet(LocalTime.of(22, 0)))
        assert(NotificationPolicy.isQuiet(LocalTime.of(6, 59)))
        assert(!NotificationPolicy.isQuiet(LocalTime.of(7, 0)))
    }
}
