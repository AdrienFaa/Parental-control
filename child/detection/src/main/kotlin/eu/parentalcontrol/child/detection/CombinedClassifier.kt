package eu.parentalcontrol.child.detection

/**
 * Réunit les détections de plusieurs analyseurs : l'IA et les mots-clés se complètent.
 * Les expressions explicites (« me couper les veines ») déclenchent ainsi une alerte même si l'IA les rate.
 */
class CombinedClassifier(private val classifiers: List<TextClassifier>) : TextClassifier {
    constructor(vararg classifiers: TextClassifier) : this(classifiers.toList())

    override fun classify(text: String): List<Detection> = classifiers.flatMap { it.classify(text) }
}
