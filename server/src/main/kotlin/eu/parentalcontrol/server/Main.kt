package eu.parentalcontrol.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import java.io.File
import kotlin.time.Duration.Companion.hours

/**
 * Relais local pour le MVP : `./gradlew :server:run` (Windows : `gradlew.bat :server:run`).
 * L'émulateur Android le joint à l'adresse http://10.0.2.2:8080. Voir server/README.md.
 */
fun main() {
    val log = LoggerFactory.getLogger("Relais")
    val config = RelayConfig.fromEnvironment()
    val store = RelayStore.open(config.databasePath)
    val service = RelayService(store, config, ConsoleMailer(), LoggingPushNotifier())

    val server = embeddedServer(CIO, host = config.host, port = config.port) {
        relayModule(service)
        // Effacement automatique : paquets de plus de 30 jours, codes et invitations périmés.
        launch {
            while (true) {
                runCatching { service.purge() }.onSuccess { if (it > 0) log.info("Purge : {} élément(s) effacé(s)", it) }
                delay(1.hours)
            }
        }
    }
    Runtime.getRuntime().addShutdownHook(Thread { store.close() })

    log.info("Relais démarré sur http://{}:{}  (base : {})", config.host, config.port, File(config.databasePath).absolutePath)
    log.info("Depuis l'émulateur Android : http://10.0.2.2:{}", config.port)
    log.info("Les codes de connexion s'affichent ici. Ctrl+C pour arrêter.")
    server.start(wait = true)
}
