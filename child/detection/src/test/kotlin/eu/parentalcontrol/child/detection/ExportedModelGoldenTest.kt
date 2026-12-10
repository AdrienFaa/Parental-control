package eu.parentalcontrol.child.detection

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

/**
 * Vérifie que le code Kotlin reproduit exactement le détecteur exporté par `ml/export_embedding.py` :
 * mêmes jetons que le tokeniseur Hugging Face, mêmes marges qu'en Python avec ONNX Runtime.
 *
 * Ignoré si ML_ARTIFACTS_DIR n'est pas défini (le modèle pèse ~120 Mo, il n'est pas dans le dépôt).
 */
class ExportedModelGoldenTest {

    private val dir: File? = System.getenv("ML_ARTIFACTS_DIR")?.let(::File)

    @Test
    fun `tokeniseur identique a Hugging Face`() {
        assumeTrue("ML_ARTIFACTS_DIR non défini", dir != null)
        val tokenizer = File(dir, OnDeviceDetector.TOKENIZER_FILE).inputStream().use(BpeTokenizer::load)
        val cases = Golden.read(File(dir, "tokenizer-golden.tsv"))
        assertTrue(cases.isNotEmpty())
        cases.forEachIndexed { i, (text, expected) ->
            assertEquals(expected.map(String::toInt), tokenizer.encode(text).toList(), "texte n°$i")
        }
    }

    @Test
    fun `marges identiques a Python`() {
        assumeTrue("ML_ARTIFACTS_DIR non défini", dir != null)
        val detector = OnDeviceDetector.load(dir!!)
        val cases = Golden.read(File(dir, "anchor-golden.tsv"))
        assertTrue(cases.isNotEmpty())
        cases.forEachIndexed { i, (text, expected) ->
            val actual = detector.margins(text)
            expected.map(String::toFloat).forEachIndexed { c, m ->
                assertTrue(abs(actual[c] - m) < 1e-3f, "texte n°$i, catégorie $c : $m attendu, ${actual[c]} obtenu")
            }
        }
    }
}

/** Fichiers golden : `"texte JSON"<TAB>valeurs séparées par des espaces`. */
internal object Golden {
    fun read(file: File): List<Pair<String, List<String>>> =
        file.readLines(Charsets.UTF_8).filter { it.isNotBlank() }.map { line ->
            val (json, values) = line.split('\t', limit = 2)
            unquoteJson(json) to values.split(' ').filter { it.isNotEmpty() }
        }

    /** Décodage minimal d'une chaîne JSON (celle écrite par json.dumps(ensure_ascii=False)). */
    fun unquoteJson(quoted: String): String {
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
