package eu.parentalcontrol.child.detection

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WebSearchExtractorTest {
    private fun extract(s: String) = WebSearchExtractor.extract(s)

    @Test
    fun `lit la recherche Google dans une adresse complète`() {
        val s = extract("https://www.google.com/search?q=comment+se+faire+du+mal&sca_esv=123&client=ms-android")!!
        assertEquals("comment se faire du mal", s.query)
        assertEquals("google.com", s.host)
    }

    @Test
    fun `décode les accents et les caractères encodés`() {
        assertEquals("vidéo été", extract("https://www.bing.com/search?q=vid%C3%A9o%20%C3%A9t%C3%A9")!!.query)
    }

    @Test
    fun `lit une adresse raccourcie sans https`() {
        val s = extract("google.fr/search?q=free+porn")!!
        assertEquals("free porn", s.query)
        assertEquals("google.fr", s.host)
    }

    @Test
    fun `reconnaît les autres moteurs et YouTube`() {
        assertEquals("abc", extract("https://duckduckgo.com/?q=abc&t=h_")!!.query)
        assertEquals("abc", extract("https://search.yahoo.com/search?p=abc")!!.query)
        assertEquals("abc", extract("https://m.youtube.com/results?search_query=abc")!!.query)
        assertEquals("abc", extract("https://www.qwant.com/?q=abc&t=web")!!.query)
        assertEquals("abc", extract("https://www.ecosia.org/search?method=index&q=abc")!!.query)
    }

    @Test
    fun `un site sans recherche ne garde que le nom du site`() {
        val s = extract("https://fr.wikipedia.org/wiki/Paris")!!
        assertNull(s.query)
        assertEquals("fr.wikipedia.org", s.host)
        assertEquals("Site : fr.wikipedia.org", s.evidence())
        assertEquals("lemonde.fr", extract("lemonde.fr")!!.host)
    }

    @Test
    fun `Chrome peut afficher directement les termes cherchés`() {
        val s = extract("comment acheter de la coke")!!
        assertEquals("comment acheter de la coke", s.query)
        assertNull(s.host)
        assertEquals("Recherche : comment acheter de la coke", s.evidence())
        assertEquals("porn", extract("porn")!!.query)
    }

    @Test
    fun `ignore les pages internes et les barres vides`() {
        assertNull(extract(""))
        assertNull(extract("   "))
        assertNull(extract("chrome://newtab/"))
        assertNull(extract("about:blank"))
    }

    @Test
    fun `toString ne montre pas la recherche`() {
        assertEquals(false, extract("https://google.com/search?q=secret")!!.toString().contains("secret"))
    }
}
