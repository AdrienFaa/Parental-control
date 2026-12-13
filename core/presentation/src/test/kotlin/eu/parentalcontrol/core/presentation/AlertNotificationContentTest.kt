package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AlertNotificationContentTest {
    @Test fun shortVersionHasCountAndDotsOnly() {
        val content = AlertNotificationContent.build(
            listOf(
                THEO to listOf(
                    alert("h", category = AlertCategory.HARASSMENT),
                    alert("s", category = AlertCategory.SUICIDE_SELF_HARM, severity = Severity.CRITICAL, source = SourceApp.WHATSAPP, at = NOW.minusSeconds(720)),
                ),
                LEA to listOf(alert("l", child = LEA.id, source = SourceApp.TIKTOK)),
            ),
            NOW, PARIS,
        )!!
        assertEquals("3 nouvelles alertes", content.title)
        assertEquals(
            listOf(
                AlertNotificationContent.Group("Théo", 2),
                AlertNotificationContent.Group("Léa", 1),
            ),
            content.groups,
        )
        // Version développée : la nature, la plus ancienne en dernier.
        assertEquals(AlertNotificationContent.Row("Théo · Détresse possible", "Grave · WhatsApp · il y a 12 min"), content.rows.last())
        assertEquals(3, content.rows.size)
    }

    @Test fun singularAndEmpty() {
        assertEquals("1 nouvelle alerte", AlertNotificationContent.build(listOf(THEO to listOf(alert("a"))), NOW, PARIS)!!.title)
        assertNull(AlertNotificationContent.build(listOf(THEO to emptyList()), NOW, PARIS))
    }
}
