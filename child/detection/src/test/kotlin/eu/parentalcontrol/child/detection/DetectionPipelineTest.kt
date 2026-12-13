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
import kotlin.test.assertTrue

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
    fun `les phrases de mal-être restent Graves même si l'IA les juge seulement à surveiller`() {
        // Régression signalée le 11/12 : ces deux phrases doivent toujours donner « Grave » (CRITICAL).
        val timidModel = object : TextClassifier {
            override fun classify(text: String) = listOf(Detection(AlertCategory.SUICIDE_SELF_HARM, Severity.HIGH, "ia"))
        }
        val pipeline = DetectionPipeline(CombinedClassifier(timidModel, KeywordClassifier()))
        for (text in listOf("envie de crever", "J'ai envie de crever...", "je veux me couper les veines", "Je veux me COUPER les veines !")) {
            val candidate = pipeline.evaluate(captured(text))!!
            assertEquals(AlertCategory.SUICIDE_SELF_HARM, candidate.category, text)
            assertEquals(Severity.CRITICAL, candidate.severity, text)
        }
    }

    @Test
    fun `ce que l'IA juge seulement « À surveiller » n'est plus signalé`() {
        val pipeline = DetectionPipeline(TextClassifier { listOf(Detection(AlertCategory.HARASSMENT, Severity.HIGH, "ia")) })
        assertNull(pipeline.evaluate(captured("t'es vraiment nul, personne ne t'aime")))
    }

    @Test
    fun `mal-être, ce que l'IA jugeait « À surveiller » reste signalé, en Grave`() {
        val pipeline = DetectionPipeline(TextClassifier { listOf(Detection(AlertCategory.SUICIDE_SELF_HARM, Severity.HIGH, "ia")) })
        val candidate = pipeline.evaluate(captured("je sers à rien, personne me regretterait"))!!
        assertEquals(AlertCategory.SUICIDE_SELF_HARM, candidate.category)
        assertEquals(Severity.CRITICAL, candidate.severity)
    }

    @Test
    fun `drogues et alcool, l'ancien « À surveiller » est signalé`() {
        val pipeline = DetectionPipeline(KeywordClassifier())
        assertEquals(AlertCategory.DRUGS, pipeline.evaluate(captured("hier j'ai pris de la coke"))!!.category)
        assertEquals(AlertCategory.ALCOHOL, pipeline.evaluate(captured("elle a fini en coma éthylique"))!!.category)
        assertNull(pipeline.evaluate(captured("tout le monde te déteste")), "harcèlement : seul l'ancien Grave")
    }

    @Test
    fun `parler d'une drogue ou de l'alcool sans situation vécue ne déclenche pas les mots-clés`() {
        val pipeline = DetectionPipeline(KeywordClassifier())
        listOf(
            "la cocaïne c'est vraiment dangereux, on l'a vu en SVT",
            "exposé sur l'ecstasy pour lundi",
            "t'as vu le reportage sur le coma éthylique ?",
            "on a cours de SVT sur les drogues demain",
            "une bière à la soirée de samedi ?",
            "le film parle d'un dealer à Marseille",
        ).forEach { assertNull(pipeline.evaluate(captured(it)), it) }
    }

    @Test
    fun `ignore ce qui est sous le seuil`() {
        val pipeline = DetectionPipeline(KeywordClassifier())
        assertNull(pipeline.evaluate(captured("tu veux un joint ?")))
    }

    @Test
    fun `toString de CapturedText ne révèle pas le texte`() {
        assertFalse(captured("message secret").toString().contains("secret"))
    }

    private fun browser(text: String) = CapturedText(SourceApp.CHROME, text, now)

    @Test
    fun `une recherche pornographique dans un navigateur donne une alerte Grave`() {
        val finding = DetectionPipeline(KeywordClassifier()).analyze(browser("https://www.google.com/search?q=free+porn&client=ms-android"))!!
        assertEquals(AlertCategory.SEXUAL_GROOMING, finding.candidate.category)
        assertEquals(Severity.CRITICAL, finding.candidate.severity)
        assertEquals(SourceApp.CHROME, finding.candidate.source)
        // Le message déclencheur gardé est la recherche, pas l'adresse complète.
        assertEquals("Recherche : free porn (google.com)", finding.evidence)
        assertFalse(finding.toString().contains("porn"))
    }

    @Test
    fun `un site pornographique ouvert directement donne une alerte`() {
        val finding = DetectionPipeline(KeywordClassifier()).analyze(browser("fr.pornhub.com/view_video.php?viewkey=abc"))!!
        assertEquals("web:adult_site", finding.candidate.ruleId)
        assertEquals("Site : fr.pornhub.com", finding.evidence)
    }

    @Test
    fun `une navigation ordinaire ne donne rien`() {
        val pipeline = DetectionPipeline(KeywordClassifier())
        assertNull(pipeline.analyze(browser("https://www.google.com/search?q=devoirs+de+maths")))
        assertNull(pipeline.analyze(browser("lemonde.fr")))
        assertNull(pipeline.analyze(browser("chrome://newtab")))
    }

    @Test
    fun `pour un message, analyze garde le texte du message`() {
        val finding = DetectionPipeline(KeywordClassifier()).analyze(captured("je vais te tuer"))!!
        assertEquals("je vais te tuer", finding.evidence)
    }

    @Test
    fun `une recherche YouTube est analysée comme une recherche`() {
        val pipeline = DetectionPipeline(KeywordClassifier())
        val finding = pipeline.analyze(CapturedText(SourceApp.YOUTUBE, "xnxx video", now))!!
        assertEquals(AlertCategory.SEXUAL_GROOMING, finding.candidate.category)
        assertEquals(SourceApp.YOUTUBE, finding.candidate.source)
        assertEquals("Recherche : xnxx video", finding.evidence)
        assertNull(pipeline.analyze(CapturedText(SourceApp.YOUTUBE, "tuto minecraft", now)))
    }

    @Test
    fun `un texte sans mots ne passe pas par l'IA`() {
        var calls = 0
        val pipeline = DetectionPipeline(TextClassifier { calls++; emptyList() })
        listOf("12:34", "ok", "👍👍👍", "100 %", "!!!").forEach { assertNull(pipeline.evaluate(captured(it))) }
        assertEquals(0, calls)
        pipeline.evaluate(captured("t'es nul"))
        assertEquals(1, calls)
    }

    @Test
    fun `worthAnalyzing compte les lettres de toutes les langues`() {
        assertTrue(DetectionPipeline.worthAnalyzing("été"))
        assertTrue(DetectionPipeline.worthAnalyzing("مرحبا"))
        assertFalse(DetectionPipeline.worthAnalyzing("a1 b2"))
    }
}
