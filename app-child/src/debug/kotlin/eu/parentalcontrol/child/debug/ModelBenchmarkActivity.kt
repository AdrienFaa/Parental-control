package eu.parentalcontrol.child.debug

import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import android.os.Debug
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.child.detection.BpeTokenizer
import eu.parentalcontrol.child.detection.ModelBenchmark
import eu.parentalcontrol.child.detection.OnnxScoringModel
import eu.parentalcontrol.core.ui.AppTheme
import java.io.File
import kotlin.concurrent.thread

/**
 * Écran de mesure du prototype IA (build debug uniquement).
 * Charge le modèle et le tokeniseur embarqués dans les assets par la CI « Prototype IA »,
 * puis mesure la latence sur des messages fictifs. Aucun vrai message n'est lu.
 */
class ModelBenchmarkActivity : ComponentActivity() {

    private var report by mutableStateOf("Appuyez sur « Lancer la mesure ».")
    private var running by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                Scaffold { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(24.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text("Mesure du modèle IA", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Prototype : le modèle n'est pas encore entraîné, on mesure seulement " +
                                "sa vitesse et sa mémoire sur ce téléphone.",
                        )
                        Button(onClick = ::runBenchmark, enabled = !running) {
                            Text(if (running) "Mesure en cours…" else "Lancer la mesure")
                        }
                        SelectionContainer { Text(report, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }

    private fun runBenchmark() {
        running = true
        report = "Chargement du modèle…"
        thread(name = "model-benchmark") {
            val text = try {
                measure()
            } catch (e: Exception) {
                "Erreur : ${e.javaClass.simpleName} ${e.message}"
            }
            runOnUiThread {
                report = text
                running = false
            }
        }
    }

    private fun measure(): String {
        val modelFile = copyAsset("ml/detector.onnx")
            ?: return "Modèle absent de cet APK. Utiliser l'APK produit par le workflow « Prototype IA »."
        val tokenizerFile = copyAsset("ml/tokenizer.bin") ?: return "Tokeniseur absent de cet APK."

        val nativeBefore = Debug.getNativeHeapAllocatedSize()
        val t0 = System.nanoTime()
        val tokenizer = tokenizerFile.inputStream().use(BpeTokenizer::load)
        val t1 = System.nanoTime()
        val lines = mutableListOf<String>()
        OnnxScoringModel.fromFile(modelFile.path).use { model ->
            val t2 = System.nanoTime()
            val nativeAfter = Debug.getNativeHeapAllocatedSize()
            val results = ModelBenchmark(tokenizer, model).run()
            val runtime = Runtime.getRuntime()
            val ram = (getSystemService(ACTIVITY_SERVICE) as ActivityManager)
                .let { am -> ActivityManager.MemoryInfo().also(am::getMemoryInfo).totalMem }

            lines += "Téléphone : ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"
            lines += "RAM totale : ${ram / 1_000_000} Mo, processeur : ${Build.SUPPORTED_ABIS.first()}"
            lines += "Taille du modèle : ${modelFile.length() / 1_000_000} Mo"
            lines += "Chargement tokeniseur : ${(t1 - t0) / 1_000_000} ms"
            lines += "Chargement modèle : ${(t2 - t1) / 1_000_000} ms"
            lines += "Mémoire native du modèle : ~${(nativeAfter - nativeBefore) / 1_000_000} Mo"
            lines += "Mémoire Java utilisée : ${(runtime.totalMemory() - runtime.freeMemory()) / 1_000_000} Mo"
            lines += ""
            lines += "Latence par message (1 cœur, tokenisation comprise) :"
            results.forEach {
                lines += "• ${it.label} (${it.tokens} jetons) : médiane ${fmt(it.p50Ms)} ms, " +
                    "90 % sous ${fmt(it.p90Ms)} ms, max ${fmt(it.maxMs)} ms"
            }
        }
        return lines.joinToString("\n")
    }

    /** ONNX Runtime lit le modèle depuis un fichier : on le copie une fois hors de l'APK. */
    private fun copyAsset(name: String): File? {
        val target = File(noBackupFilesDir, name)
        if (target.exists() && target.length() > 0) return target
        return try {
            target.parentFile?.mkdirs()
            assets.open(name).use { input -> target.outputStream().use { input.copyTo(it, 1 shl 20) } }
            target
        } catch (_: java.io.FileNotFoundException) {
            null
        }
    }

    private fun fmt(ms: Double) = "%.1f".format(ms)
}
