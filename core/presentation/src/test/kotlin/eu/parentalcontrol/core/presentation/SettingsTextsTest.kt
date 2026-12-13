package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.CaptureMode
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.SourceApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsTextsTest {
    private val browsers = SourceApp.monitored.filter { it.captureMode == CaptureMode.ADDRESS_BAR }
    private val browserRow get() = SettingsTexts.appToggles.single { it.label == "Navigateurs" }

    @Test fun `every app read by the child app can be switched off by the parent`() {
        assertEquals(SourceApp.monitored.toSet(), SettingsTexts.appToggles.flatMap { it.apps }.toSet())
        assertEquals(SourceApp.monitored.size, SettingsTexts.appToggles.sumOf { it.apps.size })
    }

    @Test fun `browsers are grouped on one row that names them all, Brave included`() {
        assertEquals(
            listOf("WhatsApp", "Instagram", "Snapchat", "TikTok", "YouTube", "Navigateurs"),
            SettingsTexts.appToggles.map { it.label },
        )
        assertEquals(browsers, browserRow.apps)
        assertTrue("Brave" in browserRow.description)
        browsers.forEach { assertTrue(it.labelFr in browserRow.description) }
    }

    @Test fun `browser row switches all browsers together`() {
        val off = browserRow.apply(MonitoringSettings(), false)
        assertTrue(browsers.none { it in off.apps })
        assertTrue(SourceApp.WHATSAPP in off.apps)
        assertFalse(browserRow.isOn(off))
        assertEquals("5 sur 6", SettingsTexts.apps(off))

        val on = browserRow.apply(off, true)
        assertEquals(MonitoringSettings().apps, on.apps)
        assertEquals("6 sur 6", SettingsTexts.apps(on))
    }

    @Test fun `older settings with only some browsers still show the row as on`() {
        val partial = MonitoringSettings(apps = setOf(SourceApp.BRAVE))
        assertTrue(browserRow.isOn(partial))
        assertTrue(browsers.none { it in browserRow.apply(partial, false).apps })
    }
}
