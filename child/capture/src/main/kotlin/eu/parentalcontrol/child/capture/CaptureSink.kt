package eu.parentalcontrol.child.capture

import eu.parentalcontrol.core.model.CapturedText

/**
 * Reçoit les textes captés. Implémenté par l'appli Enfant, qui les passe à l'analyse.
 * L'Application de l'appli Enfant doit implémenter [CaptureSinkProvider].
 */
fun interface CaptureSink {
    fun onTextCaptured(captured: CapturedText)
}

interface CaptureSinkProvider {
    val captureSink: CaptureSink
}
