package eu.parentalcontrol.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourceAppTest {
    @Test
    fun `retrouve l'appli à partir du nom de paquet`() {
        assertEquals(SourceApp.WHATSAPP, SourceApp.fromPackage("com.whatsapp"))
        assertEquals(SourceApp.YOUTUBE, SourceApp.fromPackage("com.google.android.youtube"))
    }

    @Test
    fun `ignore une appli non surveillée`() {
        assertNull(SourceApp.fromPackage("com.google.android.apps.messaging"))
        assertNull(SourceApp.fromPackage("org.torproject.torbrowser"))
        assertNull(SourceApp.fromPackage(null))
    }

    @Test
    fun `un navigateur par entrée, chacun désactivable`() {
        mapOf(
            "com.android.chrome" to SourceApp.CHROME, "com.sec.android.app.sbrowser" to SourceApp.SAMSUNG_INTERNET,
            "org.mozilla.firefox" to SourceApp.FIREFOX, "com.microsoft.emmx" to SourceApp.EDGE,
            "com.opera.browser" to SourceApp.OPERA, "com.brave.browser" to SourceApp.BRAVE,
        ).forEach { (pkg, app) ->
            assertEquals(app, SourceApp.fromPackage(pkg))
            assertTrue(app.isBrowser && app.isSearch && app.isMonitored)
        }
        assertTrue(SourceApp.YOUTUBE.isSearch)
        assertFalse(SourceApp.YOUTUBE.isBrowser)
        assertFalse(SourceApp.WHATSAPP.isSearch)
    }

    @Test
    fun `l'autre navigateur n'est pas proposé dans les réglages`() {
        assertFalse(SourceApp.OTHER_BROWSER.isMonitored)
        assertFalse(SourceApp.OTHER_BROWSER in SourceApp.monitored)
        assertEquals(11, SourceApp.monitored.size)
    }

    @Test
    fun `l'ancien réglage WEB devient la liste des navigateurs lus`() {
        val apps = SourceApp.parseNames(listOf("WHATSAPP", "WEB", "INCONNU"))
        assertEquals(setOf(SourceApp.WHATSAPP, SourceApp.CHROME, SourceApp.SAMSUNG_INTERNET, SourceApp.FIREFOX, SourceApp.EDGE, SourceApp.OPERA, SourceApp.BRAVE), apps)
    }
}
