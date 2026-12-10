package eu.parentalcontrol.core.model

import java.time.Instant

enum class Direction { INCOMING, OUTGOING, UNKNOWN }

/**
 * Texte capté sur l'appareil de l'enfant, juste avant analyse.
 *
 * RÈGLE DE VIE PRIVÉE : cet objet ne doit jamais être journalisé, persisté ni envoyé.
 * Il vit en mémoire le temps de l'analyse. Seul le message qui déclenche une alerte
 * est conservé, chiffré, via l'EvidenceVault (module core:crypto).
 */
class CapturedText(
    val source: SourceApp,
    val text: String,
    val capturedAt: Instant,
    val direction: Direction = Direction.UNKNOWN,
) {
    // Volontairement pas de data class : on ne veut pas que toString() expose le texte.
    override fun toString(): String = "CapturedText(source=$source, length=${text.length}, capturedAt=$capturedAt)"
}
