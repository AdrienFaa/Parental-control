package eu.parentalcontrol.child

import android.app.Application
import eu.parentalcontrol.child.capture.CaptureSink
import eu.parentalcontrol.child.capture.CaptureSinkProvider
import android.util.Log
import eu.parentalcontrol.child.detection.DetectionPipeline
import eu.parentalcontrol.child.detection.KeywordClassifier
import eu.parentalcontrol.child.detection.LazyTextClassifier
import eu.parentalcontrol.child.detection.OnDeviceDetector
import eu.parentalcontrol.core.crypto.EvidenceVault
import eu.parentalcontrol.core.crypto.InMemoryEvidenceVault
import eu.parentalcontrol.core.model.Alert
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Câblage de l'appli Enfant : capture -> analyse -> alerte.
 * Pas encore d'injection de dépendances : à introduire quand le graphe grossira.
 */
class ChildApp : Application(), CaptureSinkProvider {

    /**
     * IA sur l'appareil (similarité avec des phrases de référence, sans entraînement), chargée au premier
     * message. Repli sur les mots-clés si le modèle n'est pas dans l'APK ou ne se charge pas.
     */
    val classifier = LazyTextClassifier(
        fallback = KeywordClassifier(),
        // Ne journalise que le type d'erreur, jamais de contenu de message.
        onLoadFailure = { Log.w(TAG, "Modèle IA indisponible, mots-clés utilisés : ${it.javaClass.simpleName}") },
        loader = { ModelFiles.extract(this)?.let { OnDeviceDetector.load(it) } },
    )

    private val pipeline = DetectionPipeline(classifier)

    // TODO : remplacer par un coffre chiffré (clé Android Keystore) avant toute bêta.
    private val evidenceVault: EvidenceVault = InMemoryEvidenceVault()

    // L'analyse ne doit pas tourner sur le thread principal de l'accessibilité.
    private val analysisExecutor = Executors.newSingleThreadExecutor()

    /** Alertes produites localement, en attendant le transport vers le parent (core:sync). */
    val pendingAlerts = mutableListOf<Alert>()

    override val captureSink = CaptureSink { captured ->
        analysisExecutor.execute {
            val candidate = pipeline.evaluate(captured) ?: return@execute
            val alert = Alert(
                id = UUID.randomUUID().toString(),
                childId = LOCAL_CHILD_ID,
                category = candidate.category,
                severity = candidate.severity,
                source = candidate.source,
                detectedAt = candidate.detectedAt,
                evidenceAvailable = true,
            )
            // Seul le message déclencheur est conservé, pour « Voir le message ».
            evidenceVault.store(alert.id, captured.text, candidate.detectedAt)
            synchronized(pendingAlerts) { pendingAlerts += alert }
        }
    }

    private companion object {
        const val TAG = "ChildApp"

        // Provisoire : l'identifiant viendra de l'appairage.
        const val LOCAL_CHILD_ID = "local-child"
    }
}
