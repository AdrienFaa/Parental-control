package eu.parentalcontrol.core.model

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MonitoringSettingsTest {
    private fun alert(severity: Severity) = Alert("a", "c", AlertCategory.DRUGS_ALCOHOL, severity, SourceApp.TIKTOK, Instant.EPOCH, true)

    @Test fun defaultsAcceptWatchAndCritical() {
        assertTrue(MonitoringSettings().accepts(alert(Severity.HIGH)))
        assertFalse(MonitoringSettings().accepts(alert(Severity.MEDIUM)))
    }

    @Test fun criticalOnly() {
        val s = MonitoringSettings(sensitivity = Sensitivity.CRITICAL_ONLY)
        assertFalse(s.accepts(alert(Severity.HIGH)))
        assertTrue(s.accepts(alert(Severity.CRITICAL)))
    }

    @Test fun toggles() {
        val s = MonitoringSettings().withApp(SourceApp.TIKTOK, false)
        assertFalse(s.accepts(alert(Severity.CRITICAL)))
        assertTrue(s.withApp(SourceApp.TIKTOK, true).accepts(alert(Severity.CRITICAL)))
        assertFalse(MonitoringSettings().withCategory(AlertCategory.DRUGS_ALCOHOL, false).accepts(alert(Severity.CRITICAL)))
    }

    @Test
    fun `l'alerte navigateur non surveillé ne dépend pas des applis cochées`() {
        val a = Alert("a", "c", AlertCategory.UNMONITORED_BROWSER, Severity.HIGH, SourceApp.OTHER_BROWSER, Instant.EPOCH, false, appName = "Tor Browser")
        assertTrue(MonitoringSettings(apps = emptySet()).accepts(a))
        assertFalse(MonitoringSettings().withCategory(AlertCategory.UNMONITORED_BROWSER, false).accepts(a))
    }

    @Test
    fun `chaque navigateur et YouTube se désactivent séparément`() {
        val s = MonitoringSettings().withApp(SourceApp.YOUTUBE, false).withApp(SourceApp.FIREFOX, false)
        assertFalse(SourceApp.YOUTUBE in s.apps)
        assertTrue(SourceApp.CHROME in s.apps)
        assertFalse(SourceApp.OTHER_BROWSER in MonitoringSettings().apps)
    }
}
