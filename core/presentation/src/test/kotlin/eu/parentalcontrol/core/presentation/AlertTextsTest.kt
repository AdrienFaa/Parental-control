package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.SourceApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AlertTextsTest {
    @Test fun everyCategoryHasTexts() {
        AlertCategory.entries.forEach { c ->
            Direction.entries.forEach { d ->
                assert(AlertTexts.headline(c, "Théo", d).isNotBlank())
                assert(AlertTexts.summary(c, "Théo", d).isNotBlank())
            }
            assert(AlertTexts.helpLine(c).number.isNotBlank())
        }
    }

    @Test fun gentleWordingForDistress() {
        val s = AlertTexts.summary(AlertCategory.SUICIDE_SELF_HARM, "Théo", Direction.UNKNOWN)
        assertFalse(s.contains("en finir"))
        assertEquals("Mal-être", AlertTexts.nature(AlertCategory.SUICIDE_SELF_HARM))
        assertEquals("3114", AlertTexts.helpLine(AlertCategory.SUICIDE_SELF_HARM).number)
    }

    @Test fun origin() {
        assertEquals("Message reçu sur Snapchat", AlertTexts.origin(Direction.INCOMING, "Snapchat"))
        assertEquals("TikTok", AlertTexts.origin(Direction.UNKNOWN, "TikTok"))
    }

    @Test fun browserTexts() {
        AlertCategory.entries.forEach { c ->
            assertFalse(AlertTexts.summary(c, "Théo", Direction.OUTGOING, SourceApp.WEB).startsWith("Un message"))
            assert(AlertTexts.headline(c, "Théo", Direction.OUTGOING, SourceApp.WEB).isNotBlank())
        }
        assertEquals("Contenu sexuel", AlertTexts.title(AlertCategory.SEXUAL_GROOMING, SourceApp.WEB))
        assertEquals("Contact inquiétant", AlertTexts.title(AlertCategory.SEXUAL_GROOMING, SourceApp.WHATSAPP))
        assertEquals("Recherche dans un navigateur", AlertTexts.origin(Direction.OUTGOING, "Navigateur web", isBrowser = true))
    }

    @Test fun hateTopic() {
        assertEquals("Haine ou racisme", AlertTexts.title(AlertCategory.HATE_RACISM))
        assertEquals("3018", AlertTexts.helpLine(AlertCategory.HATE_RACISM).number)
    }
}
