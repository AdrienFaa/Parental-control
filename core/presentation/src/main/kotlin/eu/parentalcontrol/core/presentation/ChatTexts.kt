package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.Direction

/**
 * Chat pré-écrit (MVP) : le parent envoie un message proposé, sans le modifier ; l'enfant répond par un choix.
 * Le message ne contient jamais le texte capté, seulement l'appli et le sens (envoyé ou reçu).
 */
object ChatTexts {
    fun parentRequest(alert: Alert): String {
        if (alert.category == AlertCategory.UNMONITORED_BROWSER) {
            return "${Brand.NAME} a vu que ${alert.appName ?: "un navigateur"} est installé sur ton téléphone. " +
                "On peut en parler ?"
        }
        if (alert.source.isSearch) {
            val where = if (alert.source.isBrowser) "sur internet" else "sur ${alert.source.labelFr}"
            return "${Brand.NAME} a identifié qu'une recherche que tu as faite $where est grave. " +
                "Est-ce que je la regarde, ou préfères-tu qu'on en parle d'abord ?"
        }
        val which = when (alert.direction) {
            Direction.OUTGOING -> "qu'un message que tu as envoyé"
            Direction.INCOMING -> "qu'un message que tu as reçu"
            Direction.UNKNOWN -> "qu'un message"
        }
        return "${Brand.NAME} a identifié $which sur ${alert.source.labelFr} est grave. " +
            "Est-ce que je le regarde, ou préfères-tu qu'on en parle d'abord ?"
    }

    fun reply(reply: ChildReply): String = when (reply) {
        ChildReply.MAY_VIEW -> "Tu peux le regarder."
        ChildReply.PREFER_TALK -> "Je préfère en parler d'abord."
    }

    /** Libellé du bouton de réponse côté enfant (sans point final). */
    fun replyButton(reply: ChildReply): String = reply(reply).removeSuffix(".")
}
