package eu.parentalcontrol.child.detection

/**
 * Mesure la latence tokenisation + modèle sur des messages fictifs de longueurs typiques.
 * Utilisé par l'écran de mesure de l'appli Enfant (build debug) ; aucun vrai message.
 */
class ModelBenchmark(
    private val tokenizer: BpeTokenizer,
    private val model: ScoringModel,
    private val clock: () -> Long = System::nanoTime,
) {
    data class Result(val label: String, val tokens: Int, val p50Ms: Double, val p90Ms: Double, val maxMs: Double)

    fun run(samples: List<Pair<String, String>> = DEFAULT_SAMPLES, warmup: Int = 3, iterations: Int = 30): List<Result> {
        require(iterations > 0)
        return samples.map { (label, text) ->
            repeat(warmup) { model.score(tokenizer.encode(text)) }
            var tokens = 0
            val timings = DoubleArray(iterations) {
                val start = clock()
                val ids = tokenizer.encode(text)
                model.score(ids)
                tokens = ids.size
                (clock() - start) / 1_000_000.0
            }.sorted()
            Result(label, tokens, percentile(timings, 0.5), percentile(timings, 0.9), timings.last())
        }
    }

    private fun percentile(sorted: List<Double>, q: Double): Double =
        sorted[((sorted.size - 1) * q).toInt()]

    companion object {
        val DEFAULT_SAMPLES: List<Pair<String, String>> = listOf(
            "Message court" to "t'es où ? on se rejoint au parc",
            "Message moyen" to "Franchement la journée était trop longue, le prof de maths nous a encore " +
                "donné un contrôle surprise et j'ai rien compris, tu peux m'aider ce soir ?",
            "Message long" to List(4) {
                "Bon je te raconte, hier soir on était chez Lucas pour regarder le match, " +
                    "et après on a parlé du voyage scolaire en Espagne qui arrive bientôt. "
            }.joinToString(""),
        )
    }
}
