package eu.parentalcontrol.child.capture

import eu.parentalcontrol.core.model.CapturedText
import eu.parentalcontrol.core.model.SourceApp

/**
 * Reçoit les textes captés. Implémenté par l'appli Enfant, qui les passe à l'analyse.
 * L'Application de l'appli Enfant doit implémenter [CaptureSinkProvider].
 */
fun interface CaptureSink {
    fun onTextCaptured(captured: CapturedText)

    /**
     * Faux si le parent a désactivé cette appli : l'écran n'est alors même pas lu (économie de batterie).
     * Appelé à chaque événement, doit être rapide.
     */
    fun isWanted(source: SourceApp): Boolean = true
}

interface CaptureSinkProvider {
    val captureSink: CaptureSink
}
