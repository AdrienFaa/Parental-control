package eu.parentalcontrol.child

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.parentalcontrol.child.detection.BpeTokenizer
import eu.parentalcontrol.child.detection.ModelBenchmark
import eu.parentalcontrol.child.detection.OnDeviceDetector
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Vérifie sur un vrai Android (émulateur en CI) que la détection IA fonctionne : le modèle est extrait
 * de l'APK et chargé par ONNX Runtime Android, le tokeniseur donne exactement les mêmes jetons qu'en
 * Python, les marges restent proches de celles calculées en Python, et la latence est journalisée
 * (balise « ModelBenchmark »).
 *
 * Ignoré si l'APK ne contient pas le modèle (ajouté par `ml/install_model.sh` ou le workflow « Prototype IA »).
 */
@RunWith(AndroidJUnit4::class)
class ModelOnDeviceTest {

    private val app: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val testAssets = InstrumentationRegistry.getInstrumentation().context.assets

    @Test
    fun detecteurFonctionneSurAndroid() {
        val dir = ModelFiles.extract(app)
        assumeTrue("Modèle absent de l'APK", dir != null)

        val tokenizer = File(dir, OnDeviceDetector.TOKENIZER_FILE).inputStream().use(BpeTokenizer::load)
        readGolden("ml/tokenizer-golden.tsv").forEachIndexed { i, (text, expected) ->
            assertEquals("tokens, texte n°$i", expected.map(String::toInt), tokenizer.encode(text).toList())
        }

        val detector = OnDeviceDetector.load(dir!!)
        // Les noyaux int8 d'ONNX Runtime varient selon le processeur : écart toléré, mais borné.
        var maxDeviation = 0f
        readGolden("ml/anchor-golden.tsv").forEachIndexed { i, (text, expected) ->
            val actual = detector.margins(text)
            expected.map(String::toFloat).forEachIndexed { c, m ->
                assertTrue("texte n°$i : marge invalide", actual[c].isFinite())
                maxDeviation = maxOf(maxDeviation, abs(actual[c] - m))
            }
        }
        Log.i(TAG, "Appareil : ${Build.MANUFACTURER} ${Build.MODEL}, ${Build.SUPPORTED_ABIS.first()}")
        Log.i(TAG, "Écart maximal des marges avec Python : $maxDeviation")
        assertTrue("Écart des marges avec Python trop grand : $maxDeviation", maxDeviation < 0.05f)
        ModelBenchmark(detector).run().forEach {
            Log.i(TAG, "${it.label} : p50 ${it.p50Ms} ms, p90 ${it.p90Ms} ms, max ${it.maxMs} ms")
        }
    }

    private fun readGolden(name: String): List<Pair<String, List<String>>> =
        testAssets.open(name).bufferedReader(Charsets.UTF_8).readLines().filter { it.isNotBlank() }.map { line ->
            val (json, values) = line.split('\t', limit = 2)
            org.json.JSONArray("[$json]").getString(0) to values.split(' ').filter { it.isNotEmpty() }
        }

    private companion object {
        const val TAG = "ModelBenchmark"
    }
}
