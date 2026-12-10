package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ModelTextClassifierTest {

    private val tokenizer = TestTokenizers.tiny()

    private fun classifierReturning(vararg probabilities: Float, seen: MutableList<IntArray>? = null) =
        ModelTextClassifier(tokenizer, { ids -> seen?.add(ids); probabilities })

    @Test
    fun `scores faibles ne donnent aucune detection`() {
        val classifier = classifierReturning(0.1f, 0.1f, 0.1f, 0.1f, 0.1f)
        assertTrue(classifier.classify("abc").isEmpty())
    }

    @Test
    fun `chaque categorie a ses propres seuils`() {
        // Suicide à 0.55 : HIGH (seuil 0.5). Harcèlement à 0.55 : MEDIUM (seuil HIGH à 0.7).
        val detections = classifierReturning(0.55f, 0.55f, 0f, 0.95f, 0f).classify("abc")
        assertEquals(
            listOf(
                Detection(AlertCategory.SUICIDE_SELF_HARM, Severity.HIGH, "model:suicide_self_harm"),
                Detection(AlertCategory.HARASSMENT, Severity.MEDIUM, "model:harassment"),
                Detection(AlertCategory.VIOLENCE_THREATS, Severity.CRITICAL, "model:violence_threats"),
            ),
            detections,
        )
    }

    @Test
    fun `le modele recoit le texte tokenise`() {
        val seen = mutableListOf<IntArray>()
        classifierReturning(0f, 0f, 0f, 0f, 0f, seen = seen).classify("ab")
        assertEquals(listOf(TestTokenizers.BOS, TestTokenizers.META_AB, TestTokenizers.EOS), seen.single().toList())
    }

    @Test
    fun `texte vide n'appelle pas le modele`() {
        val seen = mutableListOf<IntArray>()
        assertTrue(classifierReturning(1f, 1f, 1f, 1f, 1f, seen = seen).classify("   ").isEmpty())
        assertTrue(seen.isEmpty())
    }

    @Test
    fun `nombre de scores inattendu est une erreur`() {
        assertFailsWith<IllegalStateException> { classifierReturning(0.9f).classify("abc") }
    }

    @Test
    fun `seuils incoherents refuses`() {
        assertFailsWith<IllegalArgumentException> { ModelTextClassifier.Thresholds(0.8f, 0.5f, 0.9f) }
    }

    @Test
    fun `s'integre au pipeline existant`() {
        val pipeline = DetectionPipeline(classifierReturning(0.9f, 0f, 0f, 0f, 0f))
        val candidate = pipeline.evaluate(
            eu.parentalcontrol.core.model.CapturedText(
                eu.parentalcontrol.core.model.SourceApp.WHATSAPP, "abc", java.time.Instant.EPOCH,
            ),
        )
        assertEquals(AlertCategory.SUICIDE_SELF_HARM, candidate?.category)
        assertEquals(Severity.CRITICAL, candidate?.severity)
    }
}
