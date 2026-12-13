package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KeywordClassifierTest {
    private val classifier = KeywordClassifier()

    @Test
    fun `détecte une expression malgré accents, majuscules et ponctuation`() {
        val result = classifier.classify("J'ai PLUS envie de vivre...")
        assertEquals(listOf(AlertCategory.SUICIDE_SELF_HARM), result.map { it.category })
        assertEquals(Severity.CRITICAL, result.single().severity)
    }

    @Test
    fun `formulations familières de détresse testées par Adrien`() {
        for (text in listOf("Envie de crever", "je veux me couper les veines")) {
            val result = classifier.classify(text).single()
            assertEquals(AlertCategory.SUICIDE_SELF_HARM, result.category, text)
            assertEquals(Severity.CRITICAL, result.severity, text)
        }
    }

    @Test
    fun `drogues, alcool et insultes racistes explicites sont Graves`() {
        mapOf(
            "t'as de la cocaïne ?" to AlertCategory.DRUGS,
            "il a pris de l'ecstasy" to AlertCategory.DRUGS,
            "elle a fini en coma éthylique" to AlertCategory.ALCOHOL,
            "sale noir" to AlertCategory.HATE_RACISM,
        ).forEach { (text, category) ->
            val result = classifier.classify(text).single()
            assertEquals(category, result.category, text)
            assertEquals(Severity.CRITICAL, result.severity, text)
        }
    }

    @Test
    fun `gère les apostrophes et les tirets`() {
        assertEquals(AlertCategory.HARASSMENT, classifier.classify("suicide-toi").single().category)
        assertEquals(AlertCategory.SEXUAL_GROOMING, classifier.classify("C'est notre secret ok").single().category)
    }

    @Test
    fun `ne détecte pas un mot à l'intérieur d'un autre`() {
        assertTrue(classifier.classify("on se voit en vraiment pas longtemps").isEmpty())
    }

    @Test
    fun `texte anodin sans détection`() {
        assertTrue(classifier.classify("On se retrouve au ciné à 18h ?").isEmpty())
    }

    @Test
    fun `repère les propos racistes`() {
        val d = KeywordClassifier().classify("Sale arabe, rentre dans ton pays")
        assertTrue(d.all { it.category == AlertCategory.HATE_RACISM })
        assertTrue(d.isNotEmpty())
    }
}
