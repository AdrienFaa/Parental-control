package eu.parentalcontrol.server

import java.time.Duration

/**
 * Réglages du relais, lus dans les variables d'environnement (valeurs par défaut = PC de développement).
 *
 * - RELAY_HOST : 127.0.0.1 par défaut (seul le PC et ses émulateurs y accèdent). 0.0.0.0 pour un vrai téléphone en Wi-Fi.
 * - RELAY_PORT : 8080.
 * - RELAY_DB : fichier SQLite, `data/relay.db` par défaut. Plus tard : PostgreSQL chez un hébergeur UE.
 * - RELAY_MAILER : `console` (le code de connexion s'affiche dans la console). Un vrai prestataire e-mail UE viendra au déploiement.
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
) {
    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()) = RelayConfig(
            host = env["RELAY_HOST"] ?: "127.0.0.1",
            port = env["RELAY_PORT"]?.toIntOrNull() ?: 8080,
            databasePath = env["RELAY_DB"] ?: "data/relay.db",
        )
    }
}
