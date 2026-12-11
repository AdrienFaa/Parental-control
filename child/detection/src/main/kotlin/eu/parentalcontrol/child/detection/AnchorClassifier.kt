package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Détection sans données d'entraînement : chaque message est transformé en vecteur par un modèle
 * d'embedding, puis comparé à des phrases de référence (« ancres ») écrites pour chaque catégorie
 * et pour les conversations normales (`ml/anchors_fr.tsv`).
 *
 * marge(catégorie) = moyenne des [AnchorSet.topK] meilleures similarités avec les ancres de la catégorie
 *                    − meilleure similarité avec une ancre « normale ».
 * On retient la catégorie de plus forte marge ; la gravité dépend des seuils de [AnchorSet].
 * La même formule est appliquée en Python par `ml/export_embedding.py` (vérifié par les tests golden).
 *
 * Qualité attendue (jeu v0, optimiste) : environ 1 message à risque sur 2 détecté, grooming et drogues
 * plus faibles. Voir `ml/README.md`.
 */
class AnchorClassifier(
    private val tokenizer: BpeTokenizer,
    private val embedder: ScoringModel,
    private val anchors: AnchorSet,
    private val maxLength: Int = BpeTokenizer.DEFAULT_MAX_LENGTH,
) : TextClassifier {

    override fun classify(text: String): List<Detection> {
        if (text.isBlank()) return emptyList()
        val margins = margins(text)
        var best = 0
        for (i in margins.indices) if (margins[i] > margins[best]) best = i
        val severity = anchors.severityFor(margins[best]) ?: return emptyList()
        val category = AnchorSet.CATEGORIES[best]
        return listOf(Detection(category, severity, "$RULE_PREFIX${category.name.lowercase()}"))
    }

    /** Marge par catégorie, dans l'ordre de [AnchorSet.CATEGORIES]. */
    fun margins(text: String): FloatArray {
        val vector = embedder.score(tokenizer.encode(text, maxLength))
        require(vector.size == anchors.dimension) {
            "Le modèle renvoie des vecteurs de taille ${vector.size}, ${anchors.dimension} attendue"
        }
        val normal = anchors.normal.maxOf { dot(it, vector) }
        return FloatArray(AnchorSet.CATEGORIES.size) { i ->
            val sims = anchors.byCategory.getValue(AnchorSet.CATEGORIES[i]).map { dot(it, vector) }.sortedDescending()
            sims.take(anchors.topK).average().toFloat() - normal
        }
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }

    companion object {
        const val RULE_PREFIX = "anchors:"
    }
}

/** Vecteurs des ancres et seuils, lus depuis `anchors.bin` (produit par `ml/export_embedding.py`). */
class AnchorSet(
    val dimension: Int,
    val topK: Int,
    val mediumThreshold: Float,
    val highThreshold: Float,
    val criticalThreshold: Float,
    val byCategory: Map<AlertCategory, List<FloatArray>>,
    val normal: List<FloatArray>,
) {
    init {
        require(topK >= 1) { "topK doit valoir au moins 1" }
        require(mediumThreshold <= highThreshold && highThreshold <= criticalThreshold) { "Seuils incohérents" }
        require(normal.isNotEmpty()) { "Il faut au moins une ancre de conversation normale" }
        CATEGORIES.forEach { require(!byCategory[it].isNullOrEmpty()) { "Aucune ancre pour $it" } }
        (byCategory.values.flatten() + normal).forEach { require(it.size == dimension) { "Vecteur de mauvaise taille" } }
    }

    fun severityFor(margin: Float): Severity? = when {
        margin >= criticalThreshold -> Severity.CRITICAL
        margin >= highThreshold -> Severity.HIGH
        margin >= mediumThreshold -> Severity.MEDIUM
        else -> null
    }

    companion object {
        /** Ordre des catégories, identique à `CATEGORIES` dans `ml/export_embedding.py`. */
        val CATEGORIES: List<AlertCategory> = listOf(
            AlertCategory.SUICIDE_SELF_HARM,
            AlertCategory.HARASSMENT,
            AlertCategory.SEXUAL_GROOMING,
            AlertCategory.VIOLENCE_THREATS,
            AlertCategory.DRUGS,
            AlertCategory.HATE_RACISM,
            AlertCategory.ALCOHOL,
        )
        private const val MAGIC = 0x5043414E // "PCAN"
        private const val NORMAL = "NONE"

        fun load(input: InputStream): AnchorSet {
            val data = DataInputStream(BufferedInputStream(input))
            if (data.readInt() != MAGIC) throw IOException("anchors.bin invalide (signature)")
            val version = data.readInt()
            if (version != 1) throw IOException("anchors.bin : version $version non prise en charge")
            val dimension = data.readInt()
            val topK = data.readInt()
            data.readFloat() // réservé
            val medium = data.readFloat()
            val high = data.readFloat()
            val critical = data.readFloat()
            val groups = HashMap<String, List<FloatArray>>()
            repeat(data.readInt()) {
                val label = data.readUTF()
                groups[label] = List(data.readInt()) { FloatArray(dimension) { data.readFloat() } }
            }
            val byCategory = CATEGORIES.associateWith { cat ->
                groups[cat.name] ?: groups[cat.wireName] ?: throw IOException("anchors.bin : catégorie ${cat.name} absente")
            }
            val normal = groups[NORMAL] ?: throw IOException("anchors.bin : ancres NONE absentes")
            return AnchorSet(dimension, topK, medium, high, critical, byCategory, normal)
        }
    }
}
