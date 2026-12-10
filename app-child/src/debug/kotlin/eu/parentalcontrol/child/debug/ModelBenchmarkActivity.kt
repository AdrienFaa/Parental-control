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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.child.ModelFiles
import eu.parentalcontrol.child.detection.AnchorClassifier
import eu.parentalcontrol.child.detection.AnchorSet
import eu.parentalcontrol.child.detection.ModelBenchmark
import eu.parentalcontrol.child.detection.OnDeviceDetector
import eu.parentalcontrol.core.model.ActivityStats
import eu.parentalcontrol.child.capture.CaptureSinkProvider
import eu.parentalcontrol.core.model.CapturedText
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.ui.AppTheme
import eu.parentalcontrol.core.ui.PrimaryButton
import eu.parentalcontrol.core.ui.SecondaryButton
import java.time.Instant
import kotlin.concurrent.thread

/**
 * Écran de test de l'IA (build debug uniquement) : essayer une phrase et mesurer la vitesse.
 * « Analyser » n'enregistre ni n'envoie rien ; aucun vrai message n'est lu.
 * « Simuler un message reçu » fait passer la phrase par le même chemin qu'un message capté
 * (utile sur émulateur, où WhatsApp & co. ne sont pas installés) : si elle est grave, une vraie alerte part.
 */
class ModelBenchmarkActivity : ComponentActivity() {

    private var report by mutableStateOf("")
    private var phrase by mutableStateOf("")
    private var verdict by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private var activity by mutableStateOf(ActivityReport.text())
    private var simulation by mutableStateOf("")

    @Volatile private var detector: AnchorClassifier? = null
    private var loadReport = ""

    override fun onResume() {
        super.onResume()
        activity = ActivityReport.text()
    }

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
                        Text("Tester l'IA", style = MaterialTheme.typography.headlineSmall)
                        Text("Écrivez une phrase pour voir ce que l'IA en pense. Rien n'est enregistré.")
                        OutlinedTextField(
                            value = phrase,
                            onValueChange = { phrase = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Phrase à tester") },
                        )
                        SecondaryButton("Analyser", ::analyse, enabled = !busy && phrase.isNotBlank())
                        if (verdict.isNotEmpty()) SelectionContainer { Text(verdict) }
                        HorizontalDivider()
                        Text("Simuler un message reçu", style = MaterialTheme.typography.titleMedium)
                        Text("Fait comme si la phrase ci-dessus arrivait dans WhatsApp. Si elle est grave, une vraie alerte part vers le téléphone du parent.")
                        PrimaryButton("Simuler un message WhatsApp reçu", ::simulate, enabled = phrase.isNotBlank())
                        if (simulation.isNotEmpty()) Text(simulation)
                        HorizontalDivider()
                        Text("Vitesse sur ce téléphone", style = MaterialTheme.typography.titleMedium)
                        SecondaryButton(if (busy) "Calcul en cours…" else "Lancer la mesure", ::benchmark, enabled = !busy)
                        if (report.isNotEmpty()) SelectionContainer { Text(report, style = MaterialTheme.typography.bodyMedium) }
                        HorizontalDivider()
                        Text("Activité (test batterie)", style = MaterialTheme.typography.titleMedium)
                        Text("Nombres seulement : aucun message n'est affiché ni enregistré.")
                        SelectionContainer { Text(activity, style = MaterialTheme.typography.bodyMedium) }
                        SecondaryButton("Actualiser", { activity = ActivityReport.text() })
                        SecondaryButton("Remettre à zéro", { ActivityStats.reset(); activity = ActivityReport.text() })
                    }
                }
            }
        }
    }

    private fun background(block: () -> String, show: (String) -> Unit) {
        busy = true
        thread(name = "ai-test") {
            val text = try {
                block()
            } catch (e: Exception) {
                "Erreur : ${e.javaClass.simpleName} ${e.message}"
            }
            runOnUiThread {
                show(text)
                busy = false
            }
        }
    }

    private fun loadDetector(): AnchorClassifier? {
        detector?.let { return it }
        val dir = ModelFiles.extract(this) ?: return null
        val nativeBefore = Debug.getNativeHeapAllocatedSize()
        val start = System.nanoTime()
        val loaded = OnDeviceDetector.load(dir)
        loadReport = "Chargement : ${(System.nanoTime() - start) / 1_000_000} ms, " +
            "mémoire native ~${(Debug.getNativeHeapAllocatedSize() - nativeBefore) / 1_000_000} Mo"
        detector = loaded
        return loaded
    }

    private fun analyse() {
        val text = phrase
        background({
            val d = loadDetector() ?: return@background MISSING
            val margins = d.margins(text)
            val detection = d.classify(text).firstOrNull()
            buildString {
                appendLine(
                    detection?.let { "→ ${it.category.labelFr} (${it.severity.labelFr})" }
                        ?: "→ Rien à signaler",
                )
                appendLine("Serait signalé au parent : ${if (detection != null && detection.severity >= eu.parentalcontrol.core.model.Severity.HIGH) "oui" else "non"}")
                AnchorSet.CATEGORIES.forEachIndexed { i, c -> appendLine("${c.labelFr} : ${"%.3f".format(margins[i])}") }
            }
        }) { verdict = it }
    }

    private fun simulate() {
        val sink = (application as? CaptureSinkProvider)?.captureSink ?: return
        sink.onTextCaptured(CapturedText(SourceApp.WHATSAPP, phrase, Instant.now(), Direction.INCOMING))
        phrase = ""
        simulation = "Message simulé. S'il est jugé grave, l'alerte arrive sur le téléphone du parent dans quelques secondes."
    }

    private fun benchmark() {
        background({
            val d = loadDetector() ?: return@background MISSING
            val ram = (getSystemService(ACTIVITY_SERVICE) as ActivityManager)
                .let { am -> ActivityManager.MemoryInfo().also(am::getMemoryInfo).totalMem }
            buildString {
                appendLine("Téléphone : ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
                appendLine("RAM : ${ram / 1_000_000} Mo, processeur : ${Build.SUPPORTED_ABIS.first()}")
                appendLine(loadReport)
                appendLine()
                appendLine("Temps d'analyse par message (1 cœur) :")
                ModelBenchmark(d).run().forEach {
                    appendLine("• ${it.label} : médiane ${"%.1f".format(it.p50Ms)} ms, 90 % sous ${"%.1f".format(it.p90Ms)} ms")
                }
            }
        }) { report = it }
    }

    private companion object {
        const val MISSING = "Modèle IA absent de cet APK : seuls les mots-clés sont utilisés. Utiliser l'APK du workflow « APK de test » (avec le modèle)."
    }
}
