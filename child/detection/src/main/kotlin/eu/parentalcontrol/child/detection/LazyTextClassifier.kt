package eu.parentalcontrol.child.detection

/**
 * Charge le classifieur principal (le modèle IA, lent à charger) au premier message analysé,
 * sur le thread d'analyse. S'il est absent ou ne se charge pas, utilise [fallback] (mots-clés).
 * Le chargement n'est tenté qu'une fois.
 */
class LazyTextClassifier(
    private val fallback: TextClassifier,
    private val onLoadFailure: (Throwable) -> Unit = {},
    private val loader: () -> TextClassifier?,
) : TextClassifier {

    @Volatile private var resolved: TextClassifier? = null

    /** Vrai une fois le modèle IA chargé avec succès (faux tant qu'on utilise les mots-clés). */
    val usingModel: Boolean get() = resolved.let { it != null && it !== fallback }

    override fun classify(text: String): List<Detection> = resolve().classify(text)

    private fun resolve(): TextClassifier = resolved ?: synchronized(this) {
        resolved ?: (
            try {
                loader() ?: fallback
            } catch (e: Exception) {
                onLoadFailure(e)
                fallback
            } catch (e: OutOfMemoryError) {
                onLoadFailure(e)
                fallback
            }
            ).also { resolved = it }
    }
}
