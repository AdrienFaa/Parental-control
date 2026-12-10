package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AnchorClassifierTest {

    // Espace à 7 dimensions : une par catégorie (ordre AnchorSet.CATEGORIES) + une « normale ».
    private fun unit(i: Int) = FloatArray(7).also { it[i] = 1f }
    private fun mix(vararg parts: Pair<Int, Float>) = FloatArray(7).also { v -> parts.forEach { (i, w) -> v[i] = w } }

    private val anchors = AnchorSet(
        dimension = 7,
        topK = 2,
        mediumThreshold = 0.1f,
        highThreshold = 0.3f,
        criticalThreshold = 0.6f,
        byCategory = AnchorSet.CATEGORIES.mapIndexed { i, c -> c to listOf(unit(i), unit(i), mix(i to 0.5f)) }.toMap(),
        normal = listOf(unit(6)),
    )

    /** Faux modèle : renvoie le vecteur associé au texte (via sa longueur en jetons, ici le 2e jeton). */
    private fun classifierFor(vector: FloatArray) =
        AnchorClassifier(TestTokenizers.tiny(), { vector }, anchors)

    @Test
    fun `marge = moyenne des deux meilleures ancres moins la meilleure ancre normale`() {
        val margins = classifierFor(mix(0 to 0.8f, 6 to 0.2f)).margins("ab")
        assertEquals(0.8f - 0.2f, margins[0], 1e-6f) // ancres suicide : 0.8, 0.8, 0.4 -> 0.8
        assertEquals(0f - 0.2f, margins[1], 1e-6f)
    }

    @Test
    fun `retient la categorie de plus forte marge avec sa gravite`() {
        val critical = classifierFor(mix(3 to 0.9f)).classify("ab")
        assertEquals(listOf(Detection(AlertCategory.VIOLENCE_THREATS, Severity.CRITICAL, "anchors:violence_threats")), critical)
        val high = classifierFor(mix(4 to 0.5f, 0 to 0.2f, 6 to 0.1f)).classify("ab")
        assertEquals(Severity.HIGH, high.single().severity)
        assertEquals(AlertCategory.DRUGS_ALCOHOL, high.single().category)
    }

    @Test
    fun `message proche d'une conversation normale ne donne rien`() {
        assertTrue(classifierFor(mix(1 to 0.5f, 6 to 0.9f)).classify("ab").isEmpty())
    }

    @Test
    fun `texte vide ignore`() {
        assertTrue(classifierFor(unit(0)).classify("  ").isEmpty())
    }

    @Test
    fun `vecteur de mauvaise taille refuse`() {
        assertFailsWith<IllegalArgumentException> { AnchorClassifier(TestTokenizers.tiny(), { FloatArray(3) }, anchors).classify("ab") }
    }

    @Test
    fun `lit le fichier anchors bin`() {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(0x5043414E); out.writeInt(1); out.writeInt(2); out.writeInt(1); out.writeFloat(0f)
            out.writeFloat(0.02f); out.writeFloat(0.04f); out.writeFloat(0.08f)
            val labels = AnchorSet.CATEGORIES.map { it.name } + "NONE"
            out.writeInt(labels.size)
            labels.forEachIndexed { i, label ->
                out.writeUTF(label); out.writeInt(1); out.writeFloat(i.toFloat()); out.writeFloat(1f)
            }
        }
        val set = AnchorSet.load(ByteArrayInputStream(buffer.toByteArray()))
        assertEquals(2, set.dimension)
        assertEquals(0.04f, set.highThreshold)
        assertEquals(2f, set.byCategory.getValue(AlertCategory.SEXUAL_GROOMING).single()[0])
        assertEquals(AnchorSet.CATEGORIES.size.toFloat(), set.normal.single()[0])
        assertEquals(Severity.HIGH, set.severityFor(0.05f))
        assertEquals(null, set.severityFor(0.01f))
    }

    @Test
    fun `refuse un fichier d'ancres invalide`() {
        assertFailsWith<IOException> { AnchorSet.load(ByteArrayInputStream(ByteArray(40))) }
    }
}
