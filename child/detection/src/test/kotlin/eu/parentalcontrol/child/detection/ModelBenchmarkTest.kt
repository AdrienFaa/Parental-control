package eu.parentalcontrol.child.detection

import kotlin.test.Test
import kotlin.test.assertEquals

class ModelBenchmarkTest {
    @Test
    fun `calcule les percentiles a partir de l'horloge`() {
        var now = 0L
        var call = 0
        // Chaque appel au modèle « dure » 1, 2, 3… ms (les 3 appels de chauffe ne sont pas mesurés).
        val model = ScoringModel { call++; now += call * 1_000_000L; FloatArray(5) }
        val results = ModelBenchmark(TestTokenizers.tiny(), model) { now }
            .run(listOf("court" to "ab"), warmup = 3, iterations = 10)
        val r = results.single()
        assertEquals("court", r.label)
        assertEquals(3, r.tokens) // <bos> ▁ab <eos>
        assertEquals(8.0, r.p50Ms) // appels 4..13 -> 4..13 ms ; médiane basse = 8
        assertEquals(12.0, r.p90Ms)
        assertEquals(13.0, r.maxMs)
    }
}
