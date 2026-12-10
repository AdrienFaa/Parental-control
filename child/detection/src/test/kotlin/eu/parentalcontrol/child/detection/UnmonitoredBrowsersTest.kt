package eu.parentalcontrol.child.detection

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnmonitoredBrowsersTest {
    private val chrome = InstalledBrowser("com.android.chrome", "Chrome")
    private val tor = InstalledBrowser("org.torproject.torbrowser", "Tor Browser")
    private val ddg = InstalledBrowser("com.duckduckgo.mobile.android", "DuckDuckGo")

    @Test
    fun `signale les navigateurs non lus, pas ceux que l'appli lit`() {
        assertEquals(listOf(ddg, tor), UnmonitoredBrowsers.toReport(listOf(chrome, tor, ddg, tor), emptySet(), "eu.parentalcontrol.child"))
    }

    @Test
    fun `ne signale qu'une fois et ignore l'appli elle-même`() {
        assertTrue(UnmonitoredBrowsers.toReport(listOf(tor), setOf(tor.packageName), "x").isEmpty())
        assertTrue(UnmonitoredBrowsers.toReport(listOf(InstalledBrowser("x", "Moi")), emptySet(), "x").isEmpty())
    }
}
