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
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.sync.ChildEvent
import eu.parentalcontrol.core.sync.ChildLink
import eu.parentalcontrol.core.sync.ChildPairing
import eu.parentalcontrol.core.sync.HttpRelayApi
import eu.parentalcontrol.core.sync.StoredEvidenceVault
import eu.parentalcontrol.core.sync.android.KeystoreSecureStorage
import eu.parentalcontrol.core.sync.android.RelaySettings
import eu.parentalcontrol.core.sync.android.SyncLoop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    // Message déclencheur chiffré au repos (clé Android Keystore), effacé après 30 jours.
    private val evidenceVault: EvidenceVault by lazy { StoredEvidenceVault(KeystoreSecureStorage(this, "child_evidence")) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Liaison chiffrée de bout en bout avec le(s) téléphone(s) du parent, via le relais.
     * Pour l'écran : [ChildLink.claim] (code ou QR), [ChildLink.pairing], [ChildLink.replyToChat].
     * Appels réseau : hors du thread principal.
     */
    val childLink: ChildLink by lazy {
        ChildLink(HttpRelayApi(RelaySettings(this).url), KeystoreSecureStorage(this, "child_link"), evidenceVault)
    }

    private val _chatRequests = MutableStateFlow<List<ChildEvent.ChatRequested>>(emptyList())

    /** Demandes pré-écrites du parent en attente d'une réponse de l'enfant. */
    val chatRequests: StateFlow<List<ChildEvent.ChatRequested>> = _chatRequests

    // Tant que le processus vit (le service d'accessibilité le garde actif), on écoute le relais :
    // envoi des alertes en attente, réponses à « Voir le message », demandes pré-écrites.
    private val syncLoop = SyncLoop {
        if (childLink.pairing() == ChildPairing.NotPaired) return@SyncLoop false
        childLink.sync(waitSeconds = 25)
        _chatRequests.value = childLink.pendingChatRequests()
        childLink.pairing() == ChildPairing.Paired
    }

    override fun onCreate() {
        super.onCreate()
        syncLoop.start(appScope)
    }

    // L'analyse ne doit pas tourner sur le thread principal de l'accessibilité.
    private val analysisExecutor = Executors.newSingleThreadExecutor()

    /** Alertes produites localement (historique de la session, pour l'écran ou le débogage). */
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
            // Envoi chiffré au parent : catégorie, gravité, appli, heure. Jamais le texte.
            // Sans réseau, l'alerte reste en file d'attente chiffrée et repart à la prochaine synchro.
            childLink.publishAlert(alert)
        }
    }

    private companion object {
        const val TAG = "ChildApp"

        // Identifiant local : le parent rattache l'alerte à l'appareil qui l'a envoyée.
        const val LOCAL_CHILD_ID = "local-child"
    }
}
