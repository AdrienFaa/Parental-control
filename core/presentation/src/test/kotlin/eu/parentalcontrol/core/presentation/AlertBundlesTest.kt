package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlertBundlesTest {
    private fun min(m: Long) = NOW.minusSeconds(m * 60)

    @Test fun sameChildSameTopicWithinThirtyMinutesMakesOneBundle() {
        val bundles = AlertBundles.group(
            listOf(
                alert("a", at = min(40)),
                alert("b", at = min(25), source = SourceApp.WHATSAPP),
                alert("c", at = min(15)),
            ),
        )
        assertEquals(1, bundles.size)
        val b = bundles.single()
        assertEquals("a", b.id)
        assertEquals(listOf("c", "b", "a"), b.alerts.map { it.id })
        assertEquals(listOf(SourceApp.INSTAGRAM, SourceApp.WHATSAPP), b.sources)
        assertEquals(3, b.size)
    }

    @Test fun windowCountsFromTheFirstAlert() {
        val bundles = AlertBundles.group(listOf(alert("a", at = min(60)), alert("b", at = min(40)), alert("c", at = min(20))))
        // c arrive 40 min après a : nouveau paquet, même si b est à 20 min.
        assertEquals(listOf(listOf("c"), listOf("b", "a")), bundles.map { b -> b.alerts.map { it.id } })
    }

    @Test fun otherChildOrTopicOrSearchMakesAnotherBundle() {
        val bundles = AlertBundles.group(
            listOf(
                alert("theo", at = min(10)),
                alert("lea", child = LEA.id, at = min(9)),
                alert("violence", category = AlertCategory.VIOLENCE_THREATS, at = min(8)),
                alert("chat", category = AlertCategory.SEXUAL_GROOMING, at = min(7)),
                alert("search", category = AlertCategory.SEXUAL_GROOMING, source = SourceApp.CHROME, at = min(6)),
            ),
        )
        assertEquals(listOf("search", "chat", "violence", "lea", "theo"), bundles.map { it.id })
    }

    @Test fun bundleSeverityIsTheHighest() {
        val b = AlertBundles.group(listOf(alert("a", severity = Severity.HIGH, at = min(10)), alert("b", severity = Severity.CRITICAL, at = min(5)), alert("c", severity = Severity.HIGH, at = min(1)))).single()
        assertEquals(Severity.CRITICAL, b.severity)
        assertEquals("b", b.representative.id)
    }

    @Test fun opensBundle() {
        val first = alert("a", at = min(20))
        val next = alert("b", at = min(5))
        assertTrue(AlertBundles.opensBundle(first, listOf(first)))
        assertFalse(AlertBundles.opensBundle(next, listOf(first, next)))
        assertTrue(AlertBundles.opensBundle(next, listOf(next)))
    }

    @Test fun inboxBundlesAndUnread() {
        val inbox = AlertInbox(listOf(alert("a", at = min(20)), alert("b", at = min(5)), alert("old", at = min(120))))
        val all = MonitoringSettings()
        assertEquals(listOf(listOf("b", "a"), listOf("old")), inbox.bundles(THEO.id, all).map { b -> b.alerts.map { it.id } })
        // Le paquet reste « à lire » tant qu'un de ses messages n'est pas vu.
        val partly = inbox.markSeen("a").markSeen("old")
        assertEquals(listOf("a"), partly.unreadBundles(THEO.id, all).map { it.id })
        assertTrue(partly.markSeen("b").unreadBundles(THEO.id, all).isEmpty())
        assertEquals("a", inbox.bundleOf("b", all)?.id)
    }

    @Test fun notificationShowsOneLinePerBundle() {
        val content = AlertNotificationContent.build(
            listOf(
                THEO to listOf(
                    alert("s1", category = AlertCategory.SUICIDE_SELF_HARM, severity = Severity.CRITICAL, source = SourceApp.WHATSAPP, at = min(20)),
                    alert("s2", category = AlertCategory.SUICIDE_SELF_HARM, severity = Severity.CRITICAL, source = SourceApp.WHATSAPP, at = min(10)),
                    alert("s3", category = AlertCategory.SUICIDE_SELF_HARM, severity = Severity.CRITICAL, source = SourceApp.INSTAGRAM, at = min(3)),
                ),
            ),
            NOW, PARIS,
        )!!
        assertEquals("3 nouvelles alertes", content.title)
        assertEquals(listOf(AlertNotificationContent.Group("Théo", 1)), content.groups)
        assertEquals(
            listOf(AlertNotificationContent.Row("Théo · Détresse possible", "3 alertes · il y a 3 min")),
            content.rows,
        )
    }

    @Test fun firstAlertOfABundleRingsThenUpdatesSilently() {
        val first = alert("1", severity = Severity.CRITICAL, category = AlertCategory.SUICIDE_SELF_HARM, at = min(10))
        assertEquals(AlertBundles.Announce.RING, AlertBundles.announce(listOf(first to Delivery.ALERT_NOW), listOf(first)))
        val second = alert("2", severity = Severity.CRITICAL, category = AlertCategory.SUICIDE_SELF_HARM, at = NOW)
        assertEquals(AlertBundles.Announce.SILENT_UPDATE, AlertBundles.announce(listOf(second to Delivery.ALERT_NOW), listOf(first, second)))
        // Un autre sujet ouvre un nouveau paquet : ça sonne.
        val other = alert("3", severity = Severity.CRITICAL, category = AlertCategory.VIOLENCE_THREATS, at = NOW)
        assertEquals(AlertBundles.Announce.RING, AlertBundles.announce(listOf(other to Delivery.ALERT_NOW), listOf(first, second, other)))
    }

    @Test fun afterThirtyMinutesItRingsAgain() {
        val first = alert("1", at = min(31))
        val later = alert("2", at = NOW)
        assertEquals(AlertBundles.Announce.RING, AlertBundles.announce(listOf(later to Delivery.ALERT_NOW), listOf(first, later)))
    }

    @Test fun silentOrNothing() {
        val a = alert("1")
        assertEquals(AlertBundles.Announce.RING, AlertBundles.announce(listOf(a to Delivery.ALERT_NOW), listOf(a)))
        assertNull(AlertBundles.announce(listOf(a to Delivery.NONE), listOf(a)))
        assertNull(AlertBundles.announce(emptyList(), listOf(a)))
    }

    @Test fun bundleTexts() {
        val messages = AlertBundles.group(listOf(alert("a", at = min(10)), alert("b", at = min(5)))).single()
        assertEquals("2 messages repérés", AlertTexts.bundleContents(messages))
        assertEquals("Message 1", AlertTexts.bundleItem(messages.first, 1))
        val search = AlertBundles.group(listOf(alert("s", source = SourceApp.CHROME))).single()
        assertEquals("1 recherche repérée", AlertTexts.bundleContents(search))
        assertEquals("Recherche 2", AlertTexts.bundleItem(search.first, 2))
        assertEquals("4 alertes", AlertTexts.count(4))
        assertEquals("1 alerte", AlertTexts.count(1))
    }

    @Test fun graveAfterLessSevereSameTopicStillRings() {
        val watch = alert("w", severity = Severity.HIGH, category = AlertCategory.SUICIDE_SELF_HARM, at = min(10))
        val grave = alert("g", severity = Severity.CRITICAL, category = AlertCategory.SUICIDE_SELF_HARM, at = NOW)
        assertEquals(AlertBundles.Announce.RING, AlertBundles.announce(listOf(grave to Delivery.ALERT_NOW), listOf(watch, grave)))
        // Une 2e alerte grave du même paquet reste silencieuse.
        val grave2 = alert("g2", severity = Severity.CRITICAL, category = AlertCategory.SUICIDE_SELF_HARM, at = NOW.plusSeconds(60))
        assertEquals(AlertBundles.Announce.SILENT_UPDATE, AlertBundles.announce(listOf(grave2 to Delivery.ALERT_NOW), listOf(watch, grave, grave2)))
    }
}
