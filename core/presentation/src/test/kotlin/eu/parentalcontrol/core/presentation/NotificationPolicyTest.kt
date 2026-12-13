package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.Severity
import kotlin.test.Test
import kotlin.test.assertEquals

class NotificationPolicyTest {
    private val critical = alert("c", severity = Severity.CRITICAL)

    @Test fun everyAlertIsImmediate() {
        assertEquals(Delivery.ALERT_NOW, NotificationPolicy.delivery(critical, MonitoringSettings()))
    }

    @Test
    fun `une ancienne alerte « À surveiller » n'est plus notifiée`() {
        assertEquals(Delivery.NONE, NotificationPolicy.delivery(alert("w", severity = Severity.HIGH), MonitoringSettings()))
    }

    @Test fun disabledTopicNeverNotifies() {
        val off = MonitoringSettings().withCategory(AlertCategory.HARASSMENT, false)
        assertEquals(Delivery.NONE, NotificationPolicy.delivery(critical, off))
    }
}
