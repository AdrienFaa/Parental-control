package eu.parentalcontrol.child.capture

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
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

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: return
        val source = SourceApp.fromPackage(packageName) ?: return
        val root = rootInActiveWindow ?: return
        val sink = (application as? CaptureSinkProvider)?.captureSink ?: return
        val now = Instant.now()
        when (source.captureMode) {
            CaptureMode.ADDRESS_BAR, CaptureMode.SEARCH_BOX -> {
                // Seulement la recherche validée ou l'adresse finale : rien pendant la frappe.
                val text = BrowserAddressBar.submittedText(root, packageName) ?: return
                if (filter.isNew(text)) sink.onTextCaptured(CapturedText(source, text, now, Direction.OUTGOING))
            }
            CaptureMode.MESSAGES -> collectTexts(root).forEach { text ->
                if (filter.isNew(text)) sink.onTextCaptured(CapturedText(source, text, now))
            }
            CaptureMode.NONE -> Unit
        }
    }

    override fun onInterrupt() = Unit

    private fun collectTexts(root: AccessibilityNodeInfo): List<String> {
        val texts = mutableListOf<String>()
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        while (stack.isNotEmpty()) {
            val node = stack.removeLast()
            node.text?.toString()?.trim()?.takeIf { it.length >= MIN_LENGTH }?.let(texts::add)
            for (i in 0 until node.childCount) node.getChild(i)?.let(stack::add)
        }
        return texts
    }

    private companion object {
        const val MIN_LENGTH = 3
    }
}
