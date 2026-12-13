package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import java.time.Instant
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.SourceApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AlertTextsTest {
    @Test fun everyCategoryHasTexts() {
        AlertCategory.entries.forEach { c ->
            Direction.entries.forEach { d ->
                assert(AlertTexts.headline(c, "Théo", d).isNotBlank())
                assert(AlertTexts.summary(c, "Théo", d).isNotBlank())
            }
            if (c.fromText) assert(AlertTexts.helpLine(c)!!.number.isNotBlank())
        }
    }

    @Test fun gentleWordingForDistress() {
        val s = AlertTexts.summary(AlertCategory.SUICIDE_SELF_HARM, "Théo", Direction.UNKNOWN)
        assertFalse(s.contains("en finir"))
        assertEquals("Détresse possible", AlertTexts.nature(AlertCategory.SUICIDE_SELF_HARM))
        assertEquals("3114", AlertTexts.helpLine(AlertCategory.SUICIDE_SELF_HARM)?.number)
    }

    @Test fun origin() {
        assertEquals("Message reçu sur Snapchat", AlertTexts.origin(Direction.INCOMING, "Snapchat"))
        assertEquals("TikTok", AlertTexts.origin(Direction.UNKNOWN, "TikTok"))
    }

    @Test fun browserTexts() {
        AlertCategory.entries.filter { it.fromText }.forEach { c ->
            assertFalse(AlertTexts.summary(c, "Théo", Direction.OUTGOING, SourceApp.CHROME).startsWith("Un message"))
            assertFalse(AlertTexts.summary(c, "Théo", Direction.OUTGOING, SourceApp.YOUTUBE).startsWith("Un message"))
            assert(AlertTexts.headline(c, "Théo", Direction.OUTGOING, SourceApp.CHROME).isNotBlank())
        }
        assertEquals("Contenu sexuel", AlertTexts.title(AlertCategory.SEXUAL_GROOMING, SourceApp.CHROME))
        assertEquals("Contact inquiétant", AlertTexts.title(AlertCategory.SEXUAL_GROOMING, SourceApp.WHATSAPP))
        assertEquals("Recherche dans YouTube", AlertTexts.origin(alert(SourceApp.YOUTUBE, AlertCategory.SEXUAL_GROOMING)))
        assertEquals("Recherche dans Chrome", AlertTexts.origin(alert(SourceApp.CHROME, AlertCategory.SEXUAL_GROOMING)))
    }

    @Test fun hateTopic() {
        assertEquals("Haine ou racisme", AlertTexts.title(AlertCategory.HATE_RACISM))
        assertEquals("3018", AlertTexts.helpLine(AlertCategory.HATE_RACISM)?.number)
    }

    private fun alert(source: SourceApp, category: AlertCategory, appName: String? = null) =
        Alert("a", "c", category, Severity.CRITICAL, source, Instant.EPOCH, evidenceAvailable = false, appName = appName)

    @Test fun unmonitoredBrowser() {
        val a = alert(SourceApp.OTHER_BROWSER, AlertCategory.UNMONITORED_BROWSER, "Tor Browser")
        assertEquals("Théo a installé Tor Browser, que MisterCharles ne lit pas", AlertTexts.headline(a, "Théo"))
        assert(AlertTexts.summary(a, "Théo").contains("Tor Browser"))
        assertEquals("Appli installée sur le téléphone", AlertTexts.origin(a))
        assertEquals("Navigateur non surveillé", AlertTexts.title(AlertCategory.UNMONITORED_BROWSER))
        assertNull(AlertTexts.helpLine(AlertCategory.UNMONITORED_BROWSER))
        assert(ChatTexts.parentRequest(a).contains("Tor Browser"))
    }
}
