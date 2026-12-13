package eu.parentalcontrol.server

import java.time.Duration

/**
 * Réglages du relais, lus dans les variables d'environnement (valeurs par défaut = PC de développement).
 *
 * - RELAY_HOST : 127.0.0.1 par défaut (seul le PC et ses émulateurs y accèdent). 0.0.0.0 pour un vrai téléphone en Wi-Fi.
 * - RELAY_PORT : 8080.
 * - RELAY_DB : fichier SQLite, `data/relay.db` par défaut. Plus tard : PostgreSQL chez un hébergeur UE.
 * - SMTP_HOST, SMTP_PORT (587), SMTP_USER, SMTP_PASSWORD, SMTP_FROM : envoi du code de connexion par e-mail
 *   (ex. Brevo, prestataire français, offre gratuite). Sans SMTP_HOST, le code s'affiche dans la console.
 * - Notifications Google (FCM), compte de service Firebase, au choix :
 *   RELAY_FCM_SERVICE_ACCOUNT_B64 (fichier JSON en base64, utilisé sur Scaleway), FCM_SERVICE_ACCOUNT_JSON (contenu)
 *   ou FCM_SERVICE_ACCOUNT_FILE (chemin du fichier). Sans aucun des trois : pas de signal, les applis restent en
 *   « long polling ».
 * - RELAY_BEHIND_PROXY : `true` derrière Caddy (serveur Scaleway) : la limite d'essais se fait par adresse réelle
 *   (dernière valeur de X-Forwarded-For). Absent par défaut (en local, l'en-tête serait falsifiable).
 * - RELAY_DEMO_LOGIN : `adresse:code` d'un compte de démonstration (serveur de test, revue Google Play).
 *   Pour cette seule adresse, le code est fixe et aucun e-mail n'est envoyé. Absent par défaut.
 */
data class RelayConfig(
    val host: String = "127.0.0.1",
    val port: Int = 8080,
    val databasePath: String = "data/relay.db",
    val messageRetention: Duration = Duration.ofDays(30),
    val loginCodeValidity: Duration = Duration.ofMinutes(10),
    val inviteValidity: Duration = Duration.ofMinutes(10),
    val maxLoginAttempts: Int = 5,
    val maxQueuedMessagesPerDevice: Int = 1000,
    val maxChildrenPerAccount: Int = 10,
    val smtp: SmtpConfig? = null,
    val fcmServiceAccountJson: String? = null,
    val demoLogin: DemoLogin? = null,
    val behindProxy: Boolean = false,
) {
    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()) = RelayConfig(
            host = env["RELAY_HOST"] ?: "127.0.0.1",
            port = env["RELAY_PORT"]?.toIntOrNull() ?: 8080,
            databasePath = env["RELAY_DB"] ?: "data/relay.db",
            demoLogin = DemoLogin.parse(env["RELAY_DEMO_LOGIN"]),
            behindProxy = env["RELAY_BEHIND_PROXY"]?.trim()?.lowercase() == "true",
            smtp = env["SMTP_HOST"]?.takeIf { it.isNotBlank() }?.let { host ->
                SmtpConfig(
                    host = host,
                    port = env["SMTP_PORT"]?.toIntOrNull() ?: 587,
                    user = env["SMTP_USER"].orEmpty(),
                    password = env["SMTP_PASSWORD"].orEmpty(),
                    from = env["SMTP_FROM"] ?: env["SMTP_USER"].orEmpty(),
                )
            },
            fcmServiceAccountJson = fcmJson(env),
        )

        private fun fcmJson(env: Map<String, String>): String? {
            env["RELAY_FCM_SERVICE_ACCOUNT_B64"]?.takeIf { it.isNotBlank() }?.let {
                return String(java.util.Base64.getMimeDecoder().decode(it.trim()), Charsets.UTF_8)
            }
            env["FCM_SERVICE_ACCOUNT_JSON"]?.takeIf { it.isNotBlank() }?.let { return it }
            return env["FCM_SERVICE_ACCOUNT_FILE"]?.takeIf { it.isNotBlank() }?.let { java.io.File(it).readText() }
        }
    }

    /** Ne jamais afficher la clé du compte de service. */
    override fun toString() =
        "RelayConfig(host=$host, port=$port, databasePath=$databasePath, smtp=$smtp, fcm=${fcmServiceAccountJson != null})"
}

/** Serveur d'envoi d'e-mails (STARTTLS). Le mot de passe ne doit jamais être commité. */
data class SmtpConfig(val host: String, val port: Int, val user: String, val password: String, val from: String) {
    override fun toString() = "SmtpConfig(host=$host, port=$port, from=$from)"
}

/** Compte de démonstration : une seule adresse, code fixe à 6 chiffres, aucun e-mail envoyé. */
data class DemoLogin(val email: String, val code: String) {
    override fun toString() = "DemoLogin(email=$email)"

    companion object {
        fun parse(value: String?): DemoLogin? {
            val email = value?.substringBeforeLast(':', "")?.trim()?.lowercase().orEmpty()
            val code = value?.substringAfterLast(':', "")?.trim().orEmpty()
            if (!email.contains('@') || !code.matches(Regex("\\d{6}"))) return null
            return DemoLogin(email, code)
        }
    }
}
