package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity

/**
 * Modèle qui donne, pour une suite de jetons, une probabilité par catégorie.
 * Implémenté par [OnnxScoringModel] ; une fausse implémentation suffit pour les tests.
 */
fun interface ScoringModel {
    /** Probabilités dans l'ordre de [ModelTextClassifier.LABELS]. */
    fun score(tokenIds: IntArray): FloatArray
}

/**
 * Classifieur IA sur l'appareil : tokenise, interroge le modèle, puis traduit chaque
 * probabilité en gravité avec des seuils par catégorie.
 *
 * PROTOTYPE : le modèle fourni par `ml/export_onnx.py` n'est pas encore entraîné,
 * ses scores n'ont aucun sens. Ne pas le brancher dans `ChildApp` avant l'entraînement.
 */
class ModelTextClassifier(
    private val tokenizer: BpeTokenizer,
    private val model: ScoringModel,
    private val thresholds: Map<AlertCategory, Thresholds> = DEFAULT_THRESHOLDS,
    private val maxLength: Int = BpeTokenizer.DEFAULT_MAX_LENGTH,
) : TextClassifier {

    /** Probabilité minimale pour chaque gravité. Une probabilité sous [medium] ne produit rien. */
    data class Thresholds(val medium: Float, val high: Float, val critical: Float) {
        init {
            require(medium in 0f..1f && medium <= high && high <= critical && critical <= 1f) {
                "Seuils incohérents : $this"
            }
        }

        fun severityFor(probability: Float): Severity? = when {
            probability >= critical -> Severity.CRITICAL
            probability >= high -> Severity.HIGH
            probability >= medium -> Severity.MEDIUM
            else -> null
        }
    }

    override fun classify(text: String): List<Detection> {
        if (text.isBlank()) return emptyList()
        val probabilities = model.score(tokenizer.encode(text, maxLength))
        check(probabilities.size == LABELS.size) {
            "Le modèle renvoie ${probabilities.size} scores, ${LABELS.size} attendus"
        }
        return LABELS.mapIndexedNotNull { i, category ->
            val severity = thresholds.getValue(category).severityFor(probabilities[i]) ?: return@mapIndexedNotNull null
            Detection(category, severity, "$RULE_PREFIX${category.name.lowercase()}")
        }
    }

    companion object {
        const val RULE_PREFIX = "model:"

        /** Ordre des sorties du modèle, figé par `ml/export_onnx.py` (LABELS). */
        val LABELS: List<AlertCategory> = listOf(
            AlertCategory.SUICIDE_SELF_HARM,
            AlertCategory.HARASSMENT,
            AlertCategory.SEXUAL_GROOMING,
            AlertCategory.VIOLENCE_THREATS,
            AlertCategory.DRUGS_ALCOHOL,
        )

        /**
         * Seuils provisoires, à recalibrer sur le jeu de test une fois le modèle entraîné.
         * Suicide et grooming plus sensibles : on préfère une fausse alerte à une alerte manquée.
         */
        val DEFAULT_THRESHOLDS: Map<AlertCategory, Thresholds> = mapOf(
            AlertCategory.SUICIDE_SELF_HARM to Thresholds(medium = 0.3f, high = 0.5f, critical = 0.7f),
            AlertCategory.SEXUAL_GROOMING to Thresholds(medium = 0.3f, high = 0.5f, critical = 0.8f),
            AlertCategory.HARASSMENT to Thresholds(medium = 0.5f, high = 0.7f, critical = 0.9f),
            AlertCategory.VIOLENCE_THREATS to Thresholds(medium = 0.5f, high = 0.7f, critical = 0.9f),
            AlertCategory.DRUGS_ALCOHOL to Thresholds(medium = 0.5f, high = 0.75f, critical = 0.95f),
        )
    }
}
