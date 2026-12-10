package eu.parentalcontrol.child

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.parentalcontrol.child.detection.BpeTokenizer
import eu.parentalcontrol.child.detection.ModelBenchmark
import eu.parentalcontrol.child.detection.OnnxScoringModel
import java.io.File
import java.io.FileNotFoundException
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Vérifie sur un vrai Android (émulateur en CI) que le prototype IA fonctionne :
 * ONNX Runtime Android charge et exécute le modèle, le tokeniseur donne exactement les mêmes
 * jetons qu'en Python, et la latence est journalisée (balise « ModelBenchmark »).
 *
 * Ignoré si l'APK ne contient pas le modèle (il n'est ajouté que par le workflow « Prototype IA »).
 */
@RunWith(AndroidJUnit4::class)
class ModelOnDeviceTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun assetFile(name: String): File? {
        val target = File(context.cacheDir, name)
        if (target.exists() && target.length() > 0) return target
        return try {
            target.parentFile?.mkdirs()
            context.assets.open(name).use { input -> target.outputStream().use { input.copyTo(it, 1 shl 20) } }
            target
        } catch (_: FileNotFoundException) {
            null
        }
    }

    @Test
    fun modeleIdentiqueAPythonEtMesure() {
        val modelFile = assetFile("ml/detector.onnx")
        assumeTrue("Modèle absent de l'APK", modelFile != null)
        val tokenizer = assetFile("ml/tokenizer.bin")!!.inputStream().use(BpeTokenizer::load)

        val tokenCases = readGolden("ml/tokenizer-golden.tsv")
        assertTrue(tokenCases.isNotEmpty())
        tokenCases.forEachIndexed { i, (text, expected) ->
            assertEquals("tokens, texte n°$i", expected.map(String::toInt), tokenizer.encode(text).toList())
        }

        OnnxScoringModel.fromFile(modelFile!!.path).use { model ->
            // Pas d'égalité stricte avec Python ici : les noyaux int8 d'ONNX Runtime diffèrent selon le
            // processeur (ARM, x86 avec ou sans VNNI) et la tête non entraînée amplifie ces écarts.
            // L'égalité stricte est vérifiée sur JVM (même machine que l'export, ExportedModelGoldenTest) ;
            // la qualité après quantification se mesurera sur le jeu de test une fois le modèle entraîné.
            var maxDeviation = 0f
            readGolden("ml/classifier-golden.tsv").forEachIndexed { i, (text, expected) ->
                val actual = model.score(tokenizer.encode(text))
                assertEquals("texte n°$i : nombre de scores", expected.size, actual.size)
                actual.forEachIndexed { c, p ->
                    assertTrue("texte n°$i, catégorie $c : probabilité invalide $p", p.isFinite() && p in 0f..1f)
                    maxDeviation = maxOf(maxDeviation, abs(p - expected[c].toFloat()))
                }
            }
            Log.i(TAG, "Appareil : ${Build.MANUFACTURER} ${Build.MODEL}, ${Build.SUPPORTED_ABIS.first()}")
            Log.i(TAG, "Écart maximal avec ONNX Runtime Python (int8, tête non entraînée) : $maxDeviation")
            ModelBenchmark(tokenizer, model).run().forEach {
                Log.i(TAG, "${it.label} (${it.tokens} jetons) : p50 ${it.p50Ms} ms, p90 ${it.p90Ms} ms, max ${it.maxMs} ms")
            }
        }
    }

    private fun readGolden(name: String): List<Pair<String, List<String>>> =
        context.assets.open(name).bufferedReader(Charsets.UTF_8).readLines().filter { it.isNotBlank() }.map { line ->
            val (json, values) = line.split('\t', limit = 2)
            org.json.JSONArray("[$json]").getString(0) to values.split(' ').filter { it.isNotEmpty() }
        }

    private companion object {
        const val TAG = "ModelBenchmark"
    }
}
