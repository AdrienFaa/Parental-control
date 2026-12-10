package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import kotlin.test.Test
import kotlin.test.assertEquals

class CombinedClassifierTest {
    @Test
    fun `les mots-clés complètent l'IA quand elle ne voit rien`() {
        val silentModel = TextClassifier { emptyList() }
        val combined = CombinedClassifier(silentModel, KeywordClassifier())
        val result = combined.classify("je veux me couper les veines")
        assertEquals(listOf(AlertCategory.SUICIDE_SELF_HARM), result.map { it.category })
        assertEquals(Severity.CRITICAL, result.single().severity)
    }

    @Test
    fun `les détections des deux analyseurs sont réunies`() {
        val model = TextClassifier { listOf(Detection(AlertCategory.HARASSMENT, Severity.HIGH, "model")) }
        assertEquals(2, CombinedClassifier(model, KeywordClassifier()).classify("envie de crever").size)
    }
}
