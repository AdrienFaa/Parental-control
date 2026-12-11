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
                AlertNotificationContent.Group("Théo", listOf(DotTone.PROBLEM, DotTone.WATCH)),
                AlertNotificationContent.Group("Léa", listOf(DotTone.WATCH)),
            ),
            content.groups,
        )
        // Version développée : la nature, la grave en premier.
        assertEquals(AlertNotificationContent.Row(DotTone.PROBLEM, "Théo · Détresse possible", "Grave · WhatsApp · il y a 12 min"), content.rows.first())
        assertEquals(3, content.rows.size)
    }

    @Test fun singularAndEmpty() {
        assertEquals("1 nouvelle alerte", AlertNotificationContent.build(listOf(THEO to listOf(alert("a"))), NOW, PARIS)!!.title)
        assertNull(AlertNotificationContent.build(listOf(THEO to emptyList()), NOW, PARIS))
    }
}
