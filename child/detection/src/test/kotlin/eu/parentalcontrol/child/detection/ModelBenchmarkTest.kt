package eu.parentalcontrol.child.detection

import kotlin.test.Test
import kotlin.test.assertEquals

class ModelBenchmarkTest {
    @Test
    fun `calcule les percentiles a partir de l'horloge`() {
        var now = 0L
        var call = 0
        // Chaque analyse « dure » 1, 2, 3… ms (les 3 analyses de chauffe ne sont pas mesurées).
        val classifier = TextClassifier { call++; now += call * 1_000_000L; emptyList() }
        val r = ModelBenchmark(classifier) { now }.run(listOf("court" to "ab"), warmup = 3, iterations = 10).single()
        assertEquals("court", r.label)
        assertEquals(8.0, r.p50Ms) // analyses 4..13 -> 4..13 ms ; médiane basse = 8
        assertEquals(12.0, r.p90Ms)
        assertEquals(13.0, r.maxMs)
    }
}
