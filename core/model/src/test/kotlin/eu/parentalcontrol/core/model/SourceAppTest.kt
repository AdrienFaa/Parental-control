package eu.parentalcontrol.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull

class SourceAppTest {
    @Test
    fun `retrouve l'appli à partir du nom de paquet`() {
        assertEquals(SourceApp.WHATSAPP, SourceApp.fromPackage("com.whatsapp"))
    }

    @Test
    fun `ignore une appli non surveillée`() {
        assertNull(SourceApp.fromPackage("com.google.android.apps.messaging"))
        assertNull(SourceApp.fromPackage(null))
    }

    @Test
    fun `regroupe les navigateurs sous WEB`() {
        listOf("com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.microsoft.emmx", "com.opera.browser", "com.brave.browser")
            .forEach { assertEquals(SourceApp.WEB, SourceApp.fromPackage(it)) }
        assertTrue(SourceApp.WEB.isBrowser)
        assertFalse(SourceApp.WHATSAPP.isBrowser)
    }
}
