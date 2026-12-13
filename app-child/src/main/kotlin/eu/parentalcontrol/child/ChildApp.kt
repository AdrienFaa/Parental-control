package eu.parentalcontrol.child

import android.app.Application
import eu.parentalcontrol.child.capture.InstalledBrowsersWatcher
import eu.parentalcontrol.child.detection.InstalledBrowser
import eu.parentalcontrol.child.detection.UnmonitoredBrowsers
import eu.parentalcontrol.core.model.ActivityStats
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.CapturedText
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.sync.SecureStorage
import java.time.Instant
import eu.parentalcontrol.child.capture.CaptureSink
import eu.parentalcontrol.child.capture.CaptureSinkProvider
import android.os.Handler
import android.os.Looper
import android.util.Log
import eu.parentalcontrol.child.detection.DetectionPipeline
import eu.parentalcontrol.child.detection.CombinedClassifier
import eu.parentalcontrol.child.detection.KeywordClassifier
import eu.parentalcontrol.child.detection.LazyTextClassifier
import eu.parentalcontrol.child.detection.OnDeviceDetector
import eu.parentalcontrol.child.detection.RepeatedFindingFilter
import eu.parentalcontrol.core.crypto.EvidenceVault
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.child.data.ChildPairing
import eu.parentalcontrol.child.data.ChildServices
import eu.parentalcontrol.child.data.RelayChildRepository
import eu.parentalcontrol.core.sync.ChildLink
import eu.parentalcontrol.core.sync.HttpRelayApi
import eu.parentalcontrol.core.sync.StoredEvidenceVault
import eu.parentalcontrol.core.sync.android.KeystoreSecureStorage
import eu.parentalcontrol.core.sync.android.PushSupport
import eu.parentalcontrol.core.sync.android.RelaySettings
import eu.parentalcontrol.core.sync.android.followProcessLifecycle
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
        // Chargé une seule fois par démarrage de l'appli (compté pour le test batterie).
        loader = {
            ActivityStats.increment(ActivityStats.Counter.MODEL_LOADS)
            ModelFiles.extract(this)?.let { OnDeviceDetector.load(it) }
        },
    )

    // Les mots-clés explicites complètent toujours l'IA (sans modèle, ils comptent deux fois : sans effet sur l'alerte).
    private val pipeline = DetectionPipeline(CombinedClassifier(classifier, KeywordClassifier()))

    // Message déclencheur chiffré au repos (clé Android Keystore), effacé après 30 jours.
    private val evidenceVault: EvidenceVault by lazy { StoredEvidenceVault(KeystoreSecureStorage(this, "child_evidence")) }

    /**
     * Liaison chiffrée de bout en bout avec le(s) téléphone(s) du parent, via le relais.
     * Les écrans y accèdent par ChildServices.repository (RelayChildRepository), qui fait aussi tourner la synchro.
     */
    val childLink: ChildLink by lazy {
        ChildLink(HttpRelayApi(RelaySettings(this).url), KeystoreSecureStorage(this, "child_link"), evidenceVault)
    }

    override fun onCreate() {
        super.onCreate()
        // Notifications Google (signal de réveil sans contenu), si firebase/google-services.json est fourni.
        PushSupport.init(this)
        // Hors du fil principal : la création du dépôt (clés Android Keystore, lecture chiffrée) est lente sur un
        // téléphone modeste ou chargé, et un démarrage trop long fait fermer l'appli (« ne répond pas »).
        analysisExecutor.execute {
            // Démarre la synchro avec le relais même sans ouvrir l'appli (le service d'accessibilité garde le processus).
            val repository = ChildServices.repository(this) as? RelayChildRepository
            // L'observateur de cycle de vie doit être posé depuis le fil principal.
            repository?.wakeGate?.let { gate -> Handler(Looper.getMainLooper()).post { gate.followProcessLifecycle() } }
            // Ici et pas seulement à l'ouverture : un signal de réveil peut lancer l'appli en arrière-plan.
            ChildServices.startNotifications(this)
            // Navigateurs non surveillés : contrôle au démarrage, puis à chaque installation d'appli.
            browsersWatcher.watchInstalls { analysisExecutor.execute(::checkBrowsers) }
            checkBrowsers()
        }
    }

    private val browsersWatcher by lazy { InstalledBrowsersWatcher(this) }

    // Noms de paquets des navigateurs déjà signalés (aucun texte de l'enfant).
    private val browserStore: SecureStorage by lazy { KeystoreSecureStorage(this, "child_browsers") }

    /** Réglages choisis par le parent pour cet enfant (applis et sujets activés). */
    private fun settings(): MonitoringSettings = ChildServices.repository(this).state.value.settings

    /** Signale une fois au parent chaque navigateur installé que l'appli ne sait pas lire. */
    private fun checkBrowsers() {
        val installed = runCatching { browsersWatcher.installedBrowsers() }.getOrElse { return }
            .map { (pkg, label) -> InstalledBrowser(pkg, label) }
        val reported = browserStore.read(REPORTED_BROWSERS)?.split('\n')?.filter { it.isNotEmpty() }?.toSet().orEmpty()
        val found = UnmonitoredBrowsers.toReport(installed, reported, packageName)
        if (found.isEmpty()) return
        browserStore.write(REPORTED_BROWSERS, (reported + found.map { it.packageName }).joinToString("\n"))
        if (AlertCategory.UNMONITORED_BROWSER !in settings().categories) return
        found.forEach { browser ->
            sendAlert(
                Alert(
                    id = UUID.randomUUID().toString(),
                    childId = LOCAL_CHILD_ID,
                    category = AlertCategory.UNMONITORED_BROWSER,
                    severity = Severity.CRITICAL,
                    source = SourceApp.OTHER_BROWSER,
                    detectedAt = Instant.now(),
                    evidenceAvailable = false,
                    appName = browser.label,
                ),
            )
        }
    }

    private fun sendAlert(alert: Alert) {
        ActivityStats.increment(ActivityStats.Counter.ALERTS)
        synchronized(pendingAlerts) { pendingAlerts += alert }
        // Envoi chiffré au parent : catégorie, gravité, appli, heure. Jamais le texte.
        // Sans réseau, l'alerte reste en file d'attente chiffrée et repart à la prochaine synchro.
        childLink.publishAlert(alert)
        (ChildServices.repository(this) as? RelayChildRepository)?.run {
            recordAlertSent(alert)
            // Si l'envoi direct a échoué, la synchro (même endormie) réessaie tout de suite.
            flushSoon()
        }
    }

    // L'analyse ne doit pas tourner sur le thread principal de l'accessibilité.
    private val analysisExecutor = Executors.newSingleThreadExecutor()

    private val repeatedFindings = RepeatedFindingFilter()

    /** Alertes produites localement (historique de la session, pour l'écran ou le débogage). */
    val pendingAlerts = mutableListOf<Alert>()

    override val captureSink = object : CaptureSink {
        // Appli désactivée par le parent, ou téléphone pas encore associé (l'Accessibilité est activée avant
        // le code des parents) : le service ne lit même pas l'écran.
        override fun isWanted(source: SourceApp): Boolean {
            val state = ChildServices.repository(this@ChildApp).state.value
            return state.pairing == ChildPairing.Paired && source in state.settings.apps
        }

        override fun onTextCaptured(captured: CapturedText) = analysisExecutor.execute {
            // Appli désactivée par le parent pour cet enfant : rien n'est analysé.
            val settings = settings()
            if (captured.source !in settings.apps) return@execute
            // Navigateurs : finding.evidence est la recherche ou le site, pas l'adresse complète.
            val finding = pipeline.analyze(captured) ?: return@execute
            val candidate = finding.candidate
            if (candidate.category !in settings.categories) return@execute
            // Même sujet, même texte en 30 min (recherche retapée…) : une seule alerte.
            if (!repeatedFindings.isNew(finding)) return@execute
            val alert = Alert(
                id = UUID.randomUUID().toString(),
                childId = LOCAL_CHILD_ID,
                category = candidate.category,
                severity = candidate.severity,
                source = candidate.source,
                detectedAt = candidate.detectedAt,
                evidenceAvailable = true,
                direction = captured.direction,
            )
            // Seul le message déclencheur (ou la recherche) est conservé, pour « Voir le message ».
            evidenceVault.store(alert.id, finding.evidence, candidate.detectedAt)
            sendAlert(alert)
        }
    }

    private companion object {
        const val TAG = "ChildApp"

        // Identifiant local : le parent rattache l'alerte à l'appareil qui l'a envoyée.
        const val LOCAL_CHILD_ID = "local-child"
        const val REPORTED_BROWSERS = "reported"
    }
}
