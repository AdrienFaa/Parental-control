package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.SourceApp

/** Appli installée capable d'ouvrir des pages web (nom de paquet et nom affiché). */
data class InstalledBrowser(val packageName: String, val label: String)

/**
 * Repère les navigateurs que l'appli ne sait pas lire (Tor Browser, DuckDuckGo, Opera Mini…).
 * Chacun n'est signalé qu'une fois au parent, qu'il soit installé après coup ou déjà présent.
 */
object UnmonitoredBrowsers {
    fun toReport(installed: List<InstalledBrowser>, alreadyReported: Set<String>, ownPackage: String): List<InstalledBrowser> =
        installed
            .filter { SourceApp.fromPackage(it.packageName) == null }
            .filter { it.packageName != ownPackage && it.packageName !in alreadyReported }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
}
