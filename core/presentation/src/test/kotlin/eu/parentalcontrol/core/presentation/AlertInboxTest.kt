package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.Sensitivity
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import kotlin.test.Test
import kotlin.test.assertEquals

class AlertInboxTest {
    private val inbox = AlertInbox(
        listOf(
            alert("old", at = NOW.minusSeconds(7200)),
            alert("new", severity = Severity.CRITICAL, category = AlertCategory.SUICIDE_SELF_HARM, at = NOW.minusSeconds(60)),
            alert("lea", child = LEA.id),
        ),
    )
    private val all = MonitoringSettings()

    @Test fun perChildNewestFirst() {
        assertEquals(listOf("new", "old"), inbox.forChild(THEO.id, all).map { it.id })
        assertEquals(listOf("lea"), inbox.forChild(LEA.id, all).map { it.id })
    }

    @Test fun unreadFilter() {
        val read = inbox.markSeen("new")
        assertEquals(listOf("old"), read.visible(THEO.id, all, AlertFilter.UNREAD).map { it.id })
        assertEquals(2, read.visible(THEO.id, all, AlertFilter.ALL).size)
    }

    @Test fun settingsHideTopicsAppsAndWatchLevel() {
        assertEquals(listOf("new"), inbox.forChild(THEO.id, all.copy(sensitivity = Sensitivity.CRITICAL_ONLY)).map { it.id })
        assertEquals(listOf("new"), inbox.forChild(THEO.id, all.withCategory(AlertCategory.HARASSMENT, false)).map { it.id })
        assertEquals(emptyList(), inbox.forChild(THEO.id, all.withApp(SourceApp.INSTAGRAM, false)).map { it.id })
    }
}
