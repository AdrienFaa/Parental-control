package eu.parentalcontrol.child.data

import android.content.Context
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.presentation.ChatTexts
import eu.parentalcontrol.core.presentation.ChildHistoryEvent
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

/**
 * Données de démonstration, sans réseau. Tout code à 6 chiffres est accepté, le parent « confirme »
 * l'empreinte au bout de quelques secondes. L'appairage et l'accord sont gardés sur ce téléphone.
 */
class DemoChildRepository(context: Context) : ChildRepository {
    private val prefs = context.getSharedPreferences("demo_child", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(restore())
    override val state: StateFlow<ChildState> = _state

    override suspend fun pairWithCode(code: String): Boolean {
        delay(400)
        if (code.length != 6) return false
        _state.update { it.copy(pairing = ChildPairing.Verifying("4829 1307 5531")) }
        scope.launch {
            delay(4_000)
            _state.update { it.copy(pairing = ChildPairing.Paired, firstName = "Théo") }
            save()
        }
        return true
    }

    override fun recordConsent(given: Boolean) {
        _state.update { s ->
            s.copy(
                consent = if (given) Consent.GIVEN else Consent.REFUSED,
                history = if (given && s.history.isEmpty()) demoHistory() else s.history,
                chat = if (given && s.chat == null) demoChat() else s.chat,
            )
        }
        save()
    }

    override fun answerChat(alertId: String, reply: ChildReply) {
        _state.update { s -> s.copy(chat = s.chat?.takeIf { it.alertId == alertId }?.copy(reply = reply) ?: s.chat) }
    }

    override fun reset() {
        prefs.edit().clear().apply()
        _state.value = ChildState()
    }

    private fun save() {
        val s = _state.value
        prefs.edit()
            .putBoolean(KEY_PAIRED, s.pairing == ChildPairing.Paired)
            .putString(KEY_CONSENT, s.consent.name)
            .putString(KEY_NAME, s.firstName)
            .apply()
    }

    private fun restore(): ChildState {
        if (!prefs.getBoolean(KEY_PAIRED, false)) return ChildState()
        val consent = Consent.valueOf(prefs.getString(KEY_CONSENT, Consent.UNKNOWN.name)!!)
        return ChildState(
            pairing = ChildPairing.Paired,
            consent = consent,
            firstName = prefs.getString(KEY_NAME, null),
            history = if (consent == Consent.GIVEN) demoHistory() else emptyList(),
            chat = if (consent == Consent.GIVEN) demoChat() else null,
        )
    }

    private fun demoHistory(): List<ChildHistoryEvent> {
        val now = Instant.now()
        return listOf(
            ChildHistoryEvent.MessageViewed(SourceApp.INSTAGRAM, now.minus(Duration.ofDays(2))),
            ChildHistoryEvent.AlertSent(AlertCategory.HARASSMENT, SourceApp.INSTAGRAM, now.minus(Duration.ofDays(2)).minusSeconds(3600)),
            ChildHistoryEvent.AlertSent(AlertCategory.VIOLENCE_THREATS, SourceApp.TIKTOK, now.minus(Duration.ofDays(3))),
        )
    }

    private fun demoChat(): ChildChat {
        val alert = Alert("demo-1", "local-child", AlertCategory.SUICIDE_SELF_HARM, Severity.CRITICAL, SourceApp.WHATSAPP,
            Instant.now().minusSeconds(720), evidenceAvailable = true, direction = Direction.OUTGOING)
        return ChildChat(alert.id, ChatTexts.parentRequest(alert))
    }

    private companion object {
        const val KEY_PAIRED = "paired"
        const val KEY_CONSENT = "consent"
        const val KEY_NAME = "first_name"
    }
}
