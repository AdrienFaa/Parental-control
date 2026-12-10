package eu.parentalcontrol.server

import org.slf4j.LoggerFactory

/** Envoi du code de connexion à 6 chiffres. */
fun interface LoginCodeMailer {
    fun send(email: String, code: String)
}

/**
 * Pour le développement : le code s'affiche dans la console du serveur au lieu d'être envoyé par e-mail.
 * À remplacer au déploiement par un prestataire d'e-mail européen.
 */
class ConsoleMailer : LoginCodeMailer {
    private val log = LoggerFactory.getLogger("Connexion")

    override fun send(email: String, code: String) {
        log.info("================================================")
        log.info("  Code de connexion pour {} : {}", mask(email), code)
        log.info("================================================")
    }

    private fun mask(email: String): String {
        val at = email.indexOf('@')
        return if (at <= 1) email else email.first() + "***" + email.substring(at)
    }
}

/**
 * Signal de réveil sans contenu (« tu as du courrier ») vers un appareil.
 * En production : Firebase Cloud Messaging, message vide haute priorité. En local : rien, les applis
 * ouvertes attendent leurs messages en direct (long polling).
 */
fun interface PushNotifier {
    fun wake(pushToken: String)
}

class LoggingPushNotifier : PushNotifier {
    private val log = LoggerFactory.getLogger("Push")

    override fun wake(pushToken: String) {
        log.debug("Signal de réveil (simulé) vers un appareil")
    }
}
