package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RepeatedFindingFilterTest {
    private val t0 = Instant.parse("2026-12-13T14:00:00Z")

    private fun finding(
        evidence: String,
        minutes: Long = 0,
        category: AlertCategory = AlertCategory.SEXUAL_GROOMING,
        source: SourceApp = SourceApp.CHROME,
    ) = Finding(AlertCandidate(category, Severity.CRITICAL, source, t0.plusSeconds(minutes * 60), "test"), evidence)

    @Test fun `la meme recherche tapee plusieurs fois ne compte qu'une fois`() {
        val filter = RepeatedFindingFilter()
        assertTrue(filter.isNew(finding("Recherche : abc")))
        assertFalse(filter.isNew(finding("Recherche : abc", minutes = 5)))
        assertFalse(filter.isNew(finding("  recherche :   ABC ", minutes = 10)))
        // Même texte vu dans une autre appli : toujours un doublon.
        assertFalse(filter.isNew(finding("Recherche : abc", minutes = 12, source = SourceApp.YOUTUBE)))
    }

    @Test fun `un autre texte ou un autre sujet compte`() {
        val filter = RepeatedFindingFilter()
        assertTrue(filter.isNew(finding("Recherche : abc")))
        assertTrue(filter.isNew(finding("Recherche : abd")))
        assertTrue(filter.isNew(finding("Recherche : abc", category = AlertCategory.VIOLENCE_THREATS)))
    }

    @Test fun `apres 30 minutes la meme recherche alerte de nouveau`() {
        val filter = RepeatedFindingFilter()
        assertTrue(filter.isNew(finding("Recherche : abc")))
        assertFalse(filter.isNew(finding("Recherche : abc", minutes = 29)))
        assertTrue(filter.isNew(finding("Recherche : abc", minutes = 31)))
    }

    @Test fun `capacite bornee`() {
        val filter = RepeatedFindingFilter(capacity = 2)
        filter.isNew(finding("un"))
        filter.isNew(finding("deux"))
        filter.isNew(finding("trois"))
        assertTrue(filter.isNew(finding("un", minutes = 1)))
    }
}
