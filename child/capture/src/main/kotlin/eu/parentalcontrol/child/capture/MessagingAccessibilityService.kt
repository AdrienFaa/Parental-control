package eu.parentalcontrol.child.capture

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import eu.parentalcontrol.core.model.CapturedText
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant

/**
 * Lit le texte affiché dans les applis de messagerie du MVP et la barre d'adresse des navigateurs,
 * et le transmet à l'analyse.
 *
 * Fragile par nature : les applis tierces changent leur interface. Pour les messageries, la lecture reste
 * générique (tous les nœuds texte de la fenêtre). Pour les navigateurs, voir [BrowserAddressBar] :
 * seule la barre d'adresse est lue, jamais le contenu des pages.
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
        if (source.isBrowser) {
            // Seulement la recherche validée ou l'adresse finale : rien pendant la frappe.
            val address = BrowserAddressBar.submittedText(root, packageName) ?: return
            if (filter.isNew(address)) sink.onTextCaptured(CapturedText(source, address, now, Direction.OUTGOING))
            return
        }
        collectTexts(root).forEach { text ->
            if (filter.isNew(text)) sink.onTextCaptured(CapturedText(source, text, now))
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
