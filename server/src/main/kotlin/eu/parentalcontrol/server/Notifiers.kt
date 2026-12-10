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
 * Avec un compte de service Firebase : [FcmPushNotifier], message vide haute priorité. Sinon : rien, les
 * applis ouvertes attendent leurs messages en direct (long polling).
 */
fun interface PushNotifier {
    fun wake(pushToken: String)

    /** Vrai si le signal part vraiment : les applis peuvent alors arrêter d'attendre en direct en arrière-plan. */
    val isEnabled: Boolean get() = true
}

class LoggingPushNotifier : PushNotifier {
    private val log = LoggerFactory.getLogger("Push")
    override val isEnabled get() = false

    override fun wake(pushToken: String) {
        log.debug("Signal de réveil (simulé) vers un appareil")
    }
}

/**
 * Envoi réel du code par e-mail, en SMTP avec STARTTLS (ex. Brevo, Gmail avec mot de passe d'application).
 * Le message ne contient que le code : ni prénom, ni information sur les enfants.
 */
class SmtpMailer(private val config: SmtpConfig) : LoginCodeMailer {
    private val log = LoggerFactory.getLogger("E-mail")

    private val session: jakarta.mail.Session = jakarta.mail.Session.getInstance(
        java.util.Properties().apply {
            put("mail.smtp.host", config.host)
            put("mail.smtp.port", config.port.toString())
            put("mail.smtp.auth", "true")
            put("mail.smtp.starttls.enable", "true")
            put("mail.smtp.starttls.required", "true")
            put("mail.smtp.connectiontimeout", "10000")
            put("mail.smtp.timeout", "10000")
        },
        object : jakarta.mail.Authenticator() {
            override fun getPasswordAuthentication() = jakarta.mail.PasswordAuthentication(config.user, config.password)
        },
    )

    override fun send(email: String, code: String) {
        val message = jakarta.mail.internet.MimeMessage(session).apply {
            setFrom(jakarta.mail.internet.InternetAddress(config.from))
            setRecipients(jakarta.mail.Message.RecipientType.TO, jakarta.mail.internet.InternetAddress.parse(email))
            setSubject("Votre code de connexion : $code", "UTF-8")
            setText(
                "Bonjour,\n\nVoici votre code de connexion : $code\n\nIl est valable 10 minutes. " +
                    "Si vous n'avez rien demandé, ignorez ce message.\n",
                "UTF-8",
            )
        }
        try {
            jakarta.mail.Transport.send(message)
        } catch (e: jakarta.mail.MessagingException) {
            log.warn("Envoi de l'e-mail impossible : {}", e.javaClass.simpleName)
            throw ApiError(502, "L'e-mail n'a pas pu être envoyé. Réessayez dans un instant.")
        }
    }
}
