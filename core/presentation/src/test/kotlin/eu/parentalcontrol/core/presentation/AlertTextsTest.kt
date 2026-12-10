package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Direction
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
}
