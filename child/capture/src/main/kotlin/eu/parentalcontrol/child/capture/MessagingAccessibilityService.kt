package eu.parentalcontrol.child.capture

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import eu.parentalcontrol.core.model.ActivityStats
import eu.parentalcontrol.core.model.ActivityStats.Counter
import eu.parentalcontrol.core.model.CaptureMode
import eu.parentalcontrol.core.model.CapturedText
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant

/**
 * Lit le texte affiché dans les applis de messagerie du MVP la barre d'adresse des navigateurs et le champ de recherche de YouTube,
 * et le transmet à l'analyse.
 *
 * Fragile par nature : les applis tierces changent leur interface. Pour les messageries, la lecture reste
 * générique (tous les nœuds texte de la fenêtre). Pour les navigateurs et YouTube, voir [BrowserAddressBar] :
 * seul le champ d'adresse ou de recherche est lu, jamais le contenu des pages ni des vidéos.
 * Ne JAMAIS journaliser le texte lu.
 */
class MessagingAccessibilityService : AccessibilityService() {

    private val filter = RecentTextFilter()
    private val throttle = CaptureThrottle()
    private val handler = Handler(Looper.getMainLooper())
    private val scan = Runnable(::scanActiveWindow)
    private val power by lazy { getSystemService(PowerManager::class.java) }

    /**
     * Économie de batterie : l'événement lui-même ne coûte presque rien ; c'est la lecture de l'écran qui coûte.
     * On écarte donc tôt ce qui ne sert à rien (appli non suivie ou désactivée, écran éteint) et on regroupe
     * les événements rapprochés en une seule lecture ([CaptureThrottle]).
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        ActivityStats.increment(Counter.EVENTS)
        val source = SourceApp.fromPackage(event.packageName?.toString())
        val sink = (application as? CaptureSinkProvider)?.captureSink
        if (source == null || source.captureMode == CaptureMode.NONE || sink == null || !sink.isWanted(source) || !isScreenOn()) {
            ActivityStats.increment(Counter.EVENTS_SKIPPED)
            return
        }
        handler.removeCallbacks(scan)
        handler.postDelayed(scan, throttle.onEvent(SystemClock.uptimeMillis()))
    }

    override fun onInterrupt() {
        cancelScan()
    }

    override fun onDestroy() {
        cancelScan()
        super.onDestroy()
    }

    private fun cancelScan() {
        handler.removeCallbacks(scan)
        throttle.reset()
    }

    private fun isScreenOn(): Boolean = power?.isInteractive != false

    /** Lit la fenêtre au premier plan, une fois l'écran calmé. L'appli est relue sur la fenêtre elle-même. */
    private fun scanActiveWindow() {
        throttle.reset()
        if (!isScreenOn()) return
        val root = rootInActiveWindow ?: return
        val packageName = root.packageName?.toString() ?: return
        val source = SourceApp.fromPackage(packageName) ?: return
        val sink = (application as? CaptureSinkProvider)?.captureSink ?: return
        if (!sink.isWanted(source)) return
        ActivityStats.increment(Counter.SCREEN_READS)
        val now = Instant.now()
        when (source.captureMode) {
            CaptureMode.ADDRESS_BAR, CaptureMode.SEARCH_BOX -> {
                // Seulement la recherche validée ou l'adresse finale : rien pendant la frappe.
                val text = BrowserAddressBar.submittedText(root, packageName) ?: return
                deliver(sink, CapturedText(source, text, now, Direction.OUTGOING))
            }
            CaptureMode.MESSAGES -> collectTexts(root).forEach { text -> deliver(sink, CapturedText(source, text, now)) }
            CaptureMode.NONE -> Unit
        }
    }

    private fun deliver(sink: CaptureSink, captured: CapturedText) {
        if (filter.isNew(captured.source, captured.text)) {
            sink.onTextCaptured(captured)
        } else {
            ActivityStats.increment(Counter.TEXTS_ALREADY_SEEN)
        }
    }

    /**
     * Textes visibles de la fenêtre. Les parties cachées (hors écran) et les champs de mot de passe ne sont pas
     * parcourus ; lecture plafonnée.
     */
    private fun collectTexts(root: AccessibilityNodeInfo): List<String> {
        val texts = mutableListOf<String>()
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        var visited = 0
        while (stack.isNotEmpty() && visited < MAX_NODES) {
            val node = stack.removeLast()
            visited++
            if (!node.isVisibleToUser) continue
            // Champ de mot de passe : jamais lu. Android masque déjà son contenu aux services d'accessibilité,
            // mais une appli mal faite pourrait l'exposer : on ne s'y fie pas.
            if (node.isPassword) continue
            node.text?.toString()?.trim()?.takeIf { it.length >= MIN_LENGTH }?.let(texts::add)
            for (i in 0 until node.childCount) node.getChild(i)?.let(stack::add)
        }
        return texts
    }

    private companion object {
        const val MIN_LENGTH = 3

        /** Un écran de messagerie compte quelques centaines de nœuds : au-delà, on s'arrête. */
        const val MAX_NODES = 2_000
    }
}
