package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LazyTextClassifierTest {
    private val fromModel = Detection(AlertCategory.HARASSMENT, Severity.HIGH, "model")
    private val fromKeywords = Detection(AlertCategory.HARASSMENT, Severity.HIGH, "keywords")
    private val keywords = TextClassifier { listOf(fromKeywords) }

    @Test
    fun `charge le modele une seule fois au premier message`() {
        var loads = 0
        val lazy = LazyTextClassifier(keywords) { loads++; TextClassifier { listOf(fromModel) } }
        assertEquals(0, loads)
        assertEquals(listOf(fromModel), lazy.classify("a"))
        assertEquals(listOf(fromModel), lazy.classify("b"))
        assertEquals(1, loads)
        assertTrue(lazy.usingModel)
    }

    @Test
    fun `modele absent donne les mots-cles`() {
        val lazy = LazyTextClassifier(keywords) { null }
        assertEquals(listOf(fromKeywords), lazy.classify("a"))
        assertFalse(lazy.usingModel)
    }

    @Test
    fun `echec de chargement signale puis mots-cles`() {
        val errors = mutableListOf<Throwable>()
        var loads = 0
        val lazy = LazyTextClassifier(keywords, { errors += it }) { loads++; error("fichier corrompu") }
        assertEquals(listOf(fromKeywords), lazy.classify("a"))
        assertEquals(listOf(fromKeywords), lazy.classify("b"))
        assertEquals(1, errors.size)
        assertEquals(1, loads)
    }

    @Test
    fun `plusieurs fils en meme temps ne chargent le modele qu'une fois`() {
        val loads = java.util.concurrent.atomic.AtomicInteger()
        val lazy = LazyTextClassifier(keywords) {
            loads.incrementAndGet()
            Thread.sleep(50) // chargement lent
            TextClassifier { listOf(fromModel) }
        }
        val threads = (1..8).map { Thread { lazy.classify("x") }.apply { start() } }
        threads.forEach { it.join() }
        assertEquals(1, loads.get())
    }
}
