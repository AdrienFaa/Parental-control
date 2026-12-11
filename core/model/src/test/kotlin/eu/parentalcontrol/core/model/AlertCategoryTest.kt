package eu.parentalcontrol.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Séparation Drogues / Alcool (Adrien, 11/12/2026) : les anciennes et nouvelles versions se comprennent. */
class AlertCategoryTest {
    @Test fun drugsKeepTheirOldWireName() {
        assertEquals("DRUGS_ALCOHOL", AlertCategory.DRUGS.wireName)
        assertEquals("ALCOHOL", AlertCategory.ALCOHOL.wireName)
        AlertCategory.entries.forEach { assertEquals(it, AlertCategory.fromWireName(it.wireName)) }
    }

    @Test fun oldChildAlertIsShownAsDrugs() = assertEquals(AlertCategory.DRUGS, AlertCategory.fromWireName("DRUGS_ALCOHOL"))

    @Test fun unknownCategoryIsIgnored() = assertNull(AlertCategory.fromWireName("SOMETHING_NEW"))

    @Test fun oldSettingsWithDrugsAlcoholCheckBoth() {
        val old = listOf("HARASSMENT", "DRUGS_ALCOHOL")
        assertEquals(setOf(AlertCategory.HARASSMENT, AlertCategory.DRUGS, AlertCategory.ALCOHOL), AlertCategory.decodeSettings(old))
        assertEquals(setOf(AlertCategory.HARASSMENT), AlertCategory.decodeSettings(listOf("HARASSMENT")))
    }

    @Test fun newSettingsRoundTrip() {
        val sets = listOf(
            AlertCategory.entries.toSet(),
            AlertCategory.entries.toSet() - AlertCategory.ALCOHOL,
            AlertCategory.entries.toSet() - AlertCategory.DRUGS,
            emptySet(),
        )
        sets.forEach { assertEquals(it, AlertCategory.decodeSettings(AlertCategory.encodeSettings(it))) }
    }

    @Test fun oldChildStillReadsDrugsFromNewParent() {
        // Une appli Enfant d'avant la séparation ne garde que les noms qu'elle connaît.
        val oldNames = setOf("SUICIDE_SELF_HARM", "HARASSMENT", "SEXUAL_GROOMING", "VIOLENCE_THREATS", "HATE_RACISM", "UNMONITORED_BROWSER", "DRUGS_ALCOHOL")
        val sent = AlertCategory.encodeSettings(AlertCategory.entries.toSet())
        assertEquals(oldNames, sent.filter { it in oldNames }.toSet())
    }

    @Test fun alcoholCheckedByDefault() = assert(AlertCategory.ALCOHOL in MonitoringSettings().categories)
}
