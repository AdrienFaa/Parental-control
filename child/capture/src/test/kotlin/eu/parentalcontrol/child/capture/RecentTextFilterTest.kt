package eu.parentalcontrol.child.capture

import eu.parentalcontrol.core.model.SourceApp
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecentTextFilterTest {

    @Test
    fun `un texte deja vu n'est pas reanalyse`() {
        val filter = RecentTextFilter()
        assertTrue(filter.isNew(SourceApp.WHATSAPP, "salut ça va"))
        assertFalse(filter.isNew(SourceApp.WHATSAPP, "salut ça va"))
    }

    @Test
    fun `meme texte dans une autre appli est analyse`() {
        val filter = RecentTextFilter()
        assertTrue(filter.isNew(SourceApp.WHATSAPP, "salut ça va"))
        assertTrue(filter.isNew(SourceApp.SNAPCHAT, "salut ça va"))
    }

    @Test
    fun `textes differents au meme hashCode restent distincts`() {
        // "Aa" et "BB" ont le même String.hashCode.
        val filter = RecentTextFilter()
        assertTrue(filter.isNew(SourceApp.WHATSAPP, "Aa"))
        assertTrue(filter.isNew(SourceApp.WHATSAPP, "BB"))
    }

    @Test
    fun `les plus anciens sont oublies au dela de la capacite`() {
        val filter = RecentTextFilter(capacity = 2)
        filter.isNew(SourceApp.WHATSAPP, "un")
        filter.isNew(SourceApp.WHATSAPP, "deux")
        filter.isNew(SourceApp.WHATSAPP, "trois")
        assertTrue(filter.isNew(SourceApp.WHATSAPP, "un"))
    }

    @Test
    fun `un texte revu souvent reste en memoire`() {
        val filter = RecentTextFilter(capacity = 2)
        filter.isNew(SourceApp.WHATSAPP, "un")
        filter.isNew(SourceApp.WHATSAPP, "deux")
        filter.isNew(SourceApp.WHATSAPP, "un") // revu : redevient récent
        filter.isNew(SourceApp.WHATSAPP, "trois") // oublie « deux »
        assertFalse(filter.isNew(SourceApp.WHATSAPP, "un"))
    }
}
