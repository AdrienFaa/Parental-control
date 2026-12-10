package eu.parentalcontrol.child

import android.app.Application
import eu.parentalcontrol.child.capture.CaptureSink
import eu.parentalcontrol.child.capture.CaptureSinkProvider
import eu.parentalcontrol.child.detection.DetectionPipeline
import eu.parentalcontrol.child.detection.KeywordClassifier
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

    // TODO : remplacer par le modèle IA sur appareil une fois choisi.
    private val pipeline = DetectionPipeline(KeywordClassifier())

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
        // Provisoire : l'identifiant viendra de l'appairage.
        const val LOCAL_CHILD_ID = "local-child"
    }
}
