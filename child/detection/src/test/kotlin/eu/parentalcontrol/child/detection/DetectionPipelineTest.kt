package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.CapturedText
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class DetectionPipelineTest {
    private val now = Instant.parse("2026-12-10T10:00:00Z")
    private fun captured(text: String) = CapturedText(SourceApp.WHATSAPP, text, now)

    @Test
    fun `garde la détection la plus grave`() {
        val pipeline = DetectionPipeline(KeywordClassifier())
        val candidate = pipeline.evaluate(captured("je vais te frapper, je vais te tuer"))!!
        assertEquals(AlertCategory.VIOLENCE_THREATS, candidate.category)
        assertEquals(Severity.CRITICAL, candidate.severity)
        assertEquals(SourceApp.WHATSAPP, candidate.source)
    }

    @Test
    fun `ignore ce qui est sous le seuil`() {
        val pipeline = DetectionPipeline(KeywordClassifier(), minSeverity = Severity.HIGH)
        assertNull(pipeline.evaluate(captured("tu veux un joint ?")))
    }

    @Test
    fun `toString de CapturedText ne révèle pas le texte`() {
        assertFalse(captured("message secret").toString().contains("secret"))
    }
}
