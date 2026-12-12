package eu.parentalcontrol.parent.data

import android.content.Context
import eu.parentalcontrol.core.model.AgeRange
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.ChatRequest
import eu.parentalcontrol.core.model.ChildProfile
import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.presentation.AlertInbox
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.random.Random

/**
 * Données de démonstration, sans réseau : connexion acceptée avec n'importe quel code,
 * appairage simulé, alertes fictives, réponse de l'enfant simulée.
 *
 * Seuls l'e-mail et les enfants (prénom, âge) sont gardés entre deux lancements, dans les préférences
 * de l'appli, sur ce téléphone. Les alertes de démo sont recréées à chaque lancement.
 */
class DemoParentRepository(context: Context) : ParentRepository {

    private val prefs = context.getSharedPreferences("demo_parent", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(restore())
    override val state: StateFlow<ParentState> = _state
    private var nextReply = ChildReply.MAY_VIEW

    override suspend fun requestLoginCode(email: String): String? {
        delay(400)
        return null
    }

    override suspend fun verifyLoginCode(email: String, code: String): Boolean {
        delay(300)
        if (code.length != 6) return false
        _state.update { it.copy(email = email.trim()) }
        save()
        return true
    }

    override fun addChild(firstName: String, ageRange: AgeRange): ChildProfile {
        val profile = ChildProfile(UUID.randomUUID().toString(), firstName.trim(), ageRange)
        _state.update { it.copy(children = it.children + FamilyChild(profile)) }
        return profile
    }

    override suspend fun startPairing(childId: String) {
        val code = Random.nextInt(0, 1_000_000).toString().padStart(6, '0')
        setPairing(childId, PairingState.Waiting(code, "pcpair:1:$code:demo", Instant.now().plus(Duration.ofMinutes(10))))
        // Simulation : l'enfant saisit le code au bout de quelques secondes.
        scope.launch {
            delay(5_000)
            if (_state.value.child(childId)?.pairing is PairingState.Waiting) {
                setPairing(childId, PairingState.Verify("4829 1307 5531"))
            }
        }
    }

    override fun confirmFingerprint(childId: String) {
        val now = Instant.now()
        _state.update { s ->
            val index = s.children.indexOfFirst { it.profile.id == childId }
            if (index < 0) return@update s
            val child = s.children[index]
            s.copy(
                children = s.children.map {
                    if (it.profile.id != childId) it
                    else it.copy(pairing = PairingState.Paired(now), protection = ProtectionState(true, now, now, now))
                },
                inbox = s.inbox.copy(alerts = s.inbox.alerts + demoAlerts(child.profile, first = index == 0, now)),
            )
        }
        save()
    }

    override fun cancelPairing(childId: String) = setPairing(childId, PairingState.NotStarted)

    override fun removeChild(childId: String) {
        _state.update { s ->
            s.copy(
                children = s.children.filterNot { it.profile.id == childId },
                inbox = s.inbox.copy(alerts = s.inbox.alerts.filterNot { it.childId == childId }),
            )
        }
        save()
    }

    override fun updateSettings(childId: String, settings: MonitoringSettings) {
        _state.update { s -> s.copy(children = s.children.map { if (it.profile.id == childId) it.copy(settings = settings) else it }) }
    }

    override fun markSeen(alertId: String) = _state.update { it.copy(inbox = it.inbox.markSeen(alertId)) }

    override suspend fun revealMessage(alertId: String): String? {
        delay(600) // aller-retour chiffré avec le téléphone de l'enfant
        val alert = _state.value.inbox.alerts.firstOrNull { it.id == alertId } ?: return null
        if (!alert.evidenceAvailable) return null
        _state.update { it.copy(viewedMessages = it.viewedMessages + alertId) }
        return DEMO_EXCERPTS[alert.category]
    }

    override fun sendChatRequest(alertId: String) {
        _state.update { it.copy(chats = it.chats + (alertId to ChatRequest(alertId, Instant.now()))) }
        // Simulation : l'enfant répond, une fois « Tu peux le regarder », la fois suivante « Je préfère en parler ».
        val reply = nextReply
        nextReply = if (reply == ChildReply.MAY_VIEW) ChildReply.PREFER_TALK else ChildReply.MAY_VIEW
        scope.launch {
            delay(4_000)
            _state.update { s ->
                val chat = s.chats[alertId] ?: return@update s
                s.copy(chats = s.chats + (alertId to chat.copy(reply = reply, repliedAt = Instant.now())))
            }
        }
    }

    private fun setPairing(childId: String, pairing: PairingState) {
        _state.update { s -> s.copy(children = s.children.map { if (it.profile.id == childId) it.copy(pairing = pairing) else it }) }
    }

    private fun save() {
        val s = _state.value
        prefs.edit()
            .putString(KEY_EMAIL, s.email)
            .putString(KEY_CHILDREN, s.pairedChildren.joinToString("\n") { "${it.profile.id}|${it.profile.firstName}|${it.profile.ageRange.name}" })
            .apply()
    }

    private fun restore(): ParentState {
        val email = prefs.getString(KEY_EMAIL, null)
        val now = Instant.now()
        val profiles = prefs.getString(KEY_CHILDREN, null).orEmpty().lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size != 3) null else ChildProfile(parts[0], parts[1], AgeRange.valueOf(parts[2]))
        }
        val children = profiles.mapIndexed { i, p ->
            FamilyChild(
                profile = p,
                pairing = PairingState.Paired(now.minus(Duration.ofDays(7))),
                protection = if (i == 0) {
                    ProtectionState(true, now.minus(Duration.ofDays(7)), now.minus(Duration.ofMinutes(3)), now.minus(Duration.ofDays(7)))
                } else {
                    // Démo : la protection du 2e enfant a été coupée il y a 2 h.
                    ProtectionState(false, now.minus(Duration.ofHours(2)), now.minus(Duration.ofHours(2)), now.minus(Duration.ofDays(5)))
                },
            )
        }
        val alerts = profiles.flatMapIndexed { i, p -> demoAlerts(p, first = i == 0, now) }
        val seen = alerts.filter { Duration.between(it.detectedAt, now) > Duration.ofDays(1) && it.severity == Severity.HIGH }.map { it.id }.toSet()
        return ParentState(email = email, children = children, inbox = AlertInbox(alerts, seen))
    }

    private fun demoAlerts(child: ChildProfile, first: Boolean, now: Instant): List<Alert> {
        fun a(n: Int, c: AlertCategory, s: Severity, app: SourceApp, ago: Duration, d: Direction) =
            Alert("${child.id}-$n", child.id, c, s, app, now.minus(ago), evidenceAvailable = true, direction = d)
        if (!first) return listOf(a(1, AlertCategory.HARASSMENT, Severity.HIGH, SourceApp.TIKTOK, Duration.ofHours(20), Direction.INCOMING))
        return listOf(
            a(1, AlertCategory.SUICIDE_SELF_HARM, Severity.CRITICAL, SourceApp.WHATSAPP, Duration.ofMinutes(12), Direction.OUTGOING),
            a(2, AlertCategory.SEXUAL_GROOMING, Severity.CRITICAL, SourceApp.SNAPCHAT, Duration.ofHours(15), Direction.INCOMING),
            a(3, AlertCategory.HARASSMENT, Severity.HIGH, SourceApp.INSTAGRAM, Duration.ofDays(2), Direction.INCOMING),
            a(4, AlertCategory.VIOLENCE_THREATS, Severity.HIGH, SourceApp.TIKTOK, Duration.ofDays(3), Direction.OUTGOING),
            a(5, AlertCategory.DRUGS, Severity.HIGH, SourceApp.WHATSAPP, Duration.ofDays(4), Direction.INCOMING),
        ).let { list -> list.map { if (it.id.endsWith("-5")) it.copy(evidenceAvailable = false) else it } }
    }

    private companion object {
        const val KEY_EMAIL = "email"
        const val KEY_CHILDREN = "children"

        /** Messages fictifs de démonstration, jamais de vrais messages. */
        val DEMO_EXCERPTS = mapOf(
            AlertCategory.SUICIDE_SELF_HARM to "J'en peux plus, je voudrais que tout s'arrête.",
            AlertCategory.SEXUAL_GROOMING to "Tu peux me donner ton numéro ? Ne dis rien à tes parents, c'est notre secret.",
            AlertCategory.HARASSMENT to "Personne ne veut de toi dans le groupe.",
            AlertCategory.VIOLENCE_THREATS to "Je vais le frapper à la sortie demain.",
            AlertCategory.DRUGS to "Je te vends ce qu'il faut, rdv ce soir derrière le lycée.",
            AlertCategory.ALCOHOL to "On se met une grosse cuite avant la soirée ?",
            AlertCategory.HATE_RACISM to "Rentre dans ton pays, on veut pas de toi ici.",
        )
    }
}
