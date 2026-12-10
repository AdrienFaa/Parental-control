package eu.parentalcontrol.child.detection

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

/**
 * Vérifie que le code Kotlin reproduit exactement le modèle exporté par `ml/export_onnx.py` :
 * mêmes jetons que le tokeniseur Hugging Face, mêmes probabilités qu'ONNX Runtime en Python.
 *
 * Ignoré si ML_ARTIFACTS_DIR n'est pas défini (le modèle pèse ~120 Mo, il n'est pas dans le dépôt).
 */
class ExportedModelGoldenTest {

    private val dir: File? = System.getenv("ML_ARTIFACTS_DIR")?.let(::File)

    private fun golden(name: String): List<Pair<String, List<String>>> =
        File(dir, name).readLines(Charsets.UTF_8).filter { it.isNotBlank() }.map { line ->
            val (json, values) = line.split('\t', limit = 2)
            unquoteJson(json) to values.split(' ').filter { it.isNotEmpty() }
        }

    @Test
    fun `tokeniseur identique a Hugging Face`() {
        assumeTrue("ML_ARTIFACTS_DIR non défini", dir != null)
        val tokenizer = File(dir, "tokenizer.bin").inputStream().use(BpeTokenizer::load)
        val cases = golden("tokenizer-golden.tsv")
        assertTrue(cases.isNotEmpty())
        for ((text, expected) in cases) {
            assertEquals(expected.map(String::toInt), tokenizer.encode(text).toList(), "texte n°${cases.indexOfFirst { it.first == text }}")
        }
    }

    @Test
    fun `probabilites identiques a ONNX Runtime Python`() {
        assumeTrue("ML_ARTIFACTS_DIR non défini", dir != null)
        val tokenizer = File(dir, "tokenizer.bin").inputStream().use(BpeTokenizer::load)
        OnnxScoringModel.fromFile(File(dir, "detector.onnx").path).use { model ->
            for ((text, expected) in golden("classifier-golden.tsv")) {
                val actual = model.score(tokenizer.encode(text))
                expected.map(String::toFloat).forEachIndexed { i, p ->
                    assertTrue(abs(actual[i] - p) < 1e-3f, "catégorie $i : $p attendu, ${actual[i]} obtenu")
                }
            }
        }
    }

    /** Décodage minimal d'une chaîne JSON (celle écrite par json.dumps(ensure_ascii=False)). */
    private fun unquoteJson(quoted: String): String {
        require(quoted.length >= 2 && quoted.first() == '"' && quoted.last() == '"') { "chaîne JSON attendue" }
        val sb = StringBuilder()
        var i = 1
        while (i < quoted.length - 1) {
            val c = quoted[i]
            if (c != '\\') { sb.append(c); i++; continue }
            when (val e = quoted[i + 1]) {
                'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r')
                'b' -> sb.append('\b'); 'f' -> sb.append('\u000c')
                'u' -> { sb.append(quoted.substring(i + 2, i + 6).toInt(16).toChar()); i += 4 }
                else -> sb.append(e)
            }
            i += 2
        }
        return sb.toString()
    }
}
