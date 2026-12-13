package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WebSearchClassifierTest {
    private val classifier = WebSearchClassifier(KeywordClassifier())

    private fun query(q: String) = WebSearch(query = q, host = null)
    private fun site(host: String) = WebSearch(query = null, host = host)

    @Test
    fun `repère les recherches pornographiques courtes, en anglais ou en français`() {
        listOf(
            "porn", "PORNO", "free porn videos", "pornhub", "xxx", "xvideos", "xnxx", "nudes", "sex video",
            "onlyfans leak", "hentai", "rule34", "film x gratuit", "vidéo sexe", "femme nue", "jacquie et michel",
            "milf", "big boobs",
        ).forEach { q ->
            val d = classifier.classify(query(q))
            assertEquals(listOf(AlertCategory.SEXUAL_GROOMING), d.map { it.category }.distinct(), q)
            assertEquals(Severity.CRITICAL, d.maxOf { it.severity }, q)
        }
    }

    @Test
    fun `laisse passer les recherches ordinaires et l'éducation sexuelle`() {
        listOf(
            "météo pornic", "exposé sur les volcans", "éducation sexuelle", "sexe des anges", "rouge à lèvres nude",
            "maison à vendre", "match psg", "comment faire une pizza", "x men film",
        ).forEach { q -> assertTrue(classifier.classify(query(q)).isEmpty(), q) }
    }

    @Test
    fun `repère les sites pornographiques`() {
        listOf("pornhub.com", "fr.pornhub.com", "xvideos.com", "xhamster.desi", "fr.xhamster.com", "sex.com", "example.xxx", "freeporn.net", "onlyfans.com")
            .forEach { h -> assertTrue(classifier.isAdultHost(h), h) }
        listOf("google.com", "lemonde.fr", "pornic.fr", "wikipedia.org", "sexualite.ch", "essex.ac.uk")
            .forEach { h -> assertFalse(classifier.isAdultHost(h), h) }
    }

    @Test
    fun `les autres sujets graves passent par le classifieur des messages`() {
        val d = classifier.classify(query("pourquoi j'ai envie de mourir"))
        assertEquals(AlertCategory.SUICIDE_SELF_HARM, d.single().category)
        assertEquals(Severity.CRITICAL, d.single().severity)
    }

    @Test
    fun `le nom du site ne passe pas par le classifieur des messages`() {
        assertTrue(classifier.classify(site("cocaine-anonymous.org")).isEmpty())
    }
}
