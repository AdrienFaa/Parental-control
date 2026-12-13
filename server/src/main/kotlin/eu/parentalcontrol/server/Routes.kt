package eu.parentalcontrol.server

import eu.parentalcontrol.core.sync.api.AckRequest
import eu.parentalcontrol.core.sync.api.ClaimRequest
import eu.parentalcontrol.core.sync.api.ErrorResponse
import eu.parentalcontrol.core.sync.api.InboxResponse
import eu.parentalcontrol.core.sync.api.LoginStartRequest
import eu.parentalcontrol.core.sync.api.LoginVerifyRequest
import eu.parentalcontrol.core.sync.api.PushTokenRequest
import eu.parentalcontrol.core.sync.api.PushTokenResponse
import eu.parentalcontrol.core.sync.api.RelayProtocol
import eu.parentalcontrol.core.sync.api.SendRequest
import eu.parentalcontrol.core.sync.api.SendResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import org.slf4j.LoggerFactory

/** Routes HTTP du relais. Le détail du format est dans core/sync (RelayProtocol.kt). */
fun Application.relayModule(service: RelayService, behindProxy: Boolean = false) {
    val log = LoggerFactory.getLogger("Relais")
    // Contre l'essai de codes en rafale (connexion et appairage).
    val authLimiter = RateLimiter(maxPerMinute = 10)
    val claimLimiter = RateLimiter(maxPerMinute = 10)

    fun ApplicationCall.device() = service.authenticate(request.headers[HttpHeaders.Authorization])

    install(ContentNegotiation) { json(RelayProtocol.json) }
    install(StatusPages) {
        exception<ApiError> { call, e -> call.respond(HttpStatusCode.fromValue(e.status), ErrorResponse(e.message ?: "Erreur")) }
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest, ErrorResponse("Requête invalide")) }
        exception<IllegalArgumentException> { call, e -> call.respond(HttpStatusCode.BadRequest, ErrorResponse(e.message ?: "Requête invalide")) }
        exception<Throwable> { call, e ->
            // Seulement le type d'erreur : jamais de contenu de requête dans les journaux.
            log.error("Erreur interne : {}", e.javaClass.simpleName)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Erreur interne"))
        }
    }

    routing {
        get("/health") { call.respondText("ok") }

        route(RelayProtocol.VERSION_PREFIX) {
            post("/auth/start") {
                call.limit(authLimiter, behindProxy)
                service.startLogin(call.receive<LoginStartRequest>().email)
                call.respond(HttpStatusCode.NoContent)
            }
            post("/auth/verify") {
                call.limit(authLimiter, behindProxy)
                val request = call.receive<LoginVerifyRequest>()
                call.respond(service.verifyLogin(request.email, request.code, request.identity))
            }

            post("/pairing/invites") { call.respond(service.createInvite(call.device())) }
            get("/pairing/invites/{id}") { call.respond(service.inviteStatus(call.device(), call.parameters["id"]!!)) }
            post("/pairing/invites/{id}/confirm") {
                service.confirmInvite(call.device(), call.parameters["id"]!!)
                call.respond(HttpStatusCode.NoContent)
            }
            post("/pairing/claim") {
                call.limit(claimLimiter, behindProxy)
                val request = call.receive<ClaimRequest>()
                call.respond(service.claimInvite(request.code, request.identity))
            }

            get("/devices/me") { call.respond(service.me(call.device())) }
            put("/devices/me/push") {
                val enabled = service.setPushToken(call.device(), call.receive<PushTokenRequest>().pushToken)
                call.respond(PushTokenResponse(pushEnabled = enabled))
            }
            delete("/devices/{id}") {
                service.removeDevice(call.device(), call.parameters["id"]!!)
                call.respond(HttpStatusCode.NoContent)
            }
            delete("/account") {
                service.deleteAccount(call.device())
                call.respond(HttpStatusCode.NoContent)
            }

            post("/messages") {
                val device = call.device()
                call.respond(SendResponse(service.send(device, call.receive<SendRequest>().messages)))
            }
            get("/messages") {
                val device = call.device()
                val wait = call.request.queryParameters["wait"]?.toIntOrNull() ?: 0
                call.respond(InboxResponse(service.inbox(device, wait)))
            }
            post("/messages/ack") {
                service.ack(call.device(), call.receive<AckRequest>().ids)
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

private fun ApplicationCall.limit(limiter: RateLimiter, behindProxy: Boolean) {
    val client = clientAddress(request.origin.remoteHost, request.headers["X-Forwarded-For"], behindProxy)
    if (!limiter.tryAcquire(client)) throw ApiError(429, "Trop de tentatives. Patientez une minute.")
}

/**
 * Adresse du téléphone, pour la limite d'essais. Derrière Caddy (serveur Scaleway), toutes les requêtes semblent
 * venir de Caddy : la limite serait alors commune à tous les utilisateurs. Caddy ajoute l'adresse réelle en
 * dernier dans X-Forwarded-For ; les valeurs placées avant par le client ne sont pas fiables et sont ignorées.
 * Sans proxy (PC de développement), l'en-tête est ignoré : un client pourrait l'inventer.
 */
internal fun clientAddress(remoteHost: String, forwardedFor: String?, behindProxy: Boolean): String {
    if (!behindProxy) return remoteHost
    return forwardedFor?.substringAfterLast(',')?.trim()?.takeIf { it.isNotEmpty() } ?: remoteHost
}
