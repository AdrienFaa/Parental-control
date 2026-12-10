package eu.parentalcontrol.child.data

import android.content.Context
import android.util.Log
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.presentation.ChatTexts
import eu.parentalcontrol.core.presentation.ChildHistoryEvent
import eu.parentalcontrol.core.sync.ChildEvent
import eu.parentalcontrol.core.sync.ChildLink
import eu.parentalcontrol.core.sync.InvalidPairingCodeException
import eu.parentalcontrol.core.sync.RelayException
import eu.parentalcontrol.core.sync.SecureStorage
import eu.parentalcontrol.core.sync.android.KeystoreSecureStorage
import eu.parentalcontrol.core.sync.android.PushRegistration
import eu.parentalcontrol.core.sync.android.SyncLoop
import eu.parentalcontrol.core.sync.android.WakeGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import eu.parentalcontrol.core.sync.ChildPairing as LinkPairing

/**
 * Données réelles de l'appli Enfant : appairage et échanges chiffrés avec le(s) parent(s) via [ChildLink].
 *
 * Garde sur ce téléphone (chiffré par l'Android Keystore) : l'accord, le prénom et les réglages reçus du
 * parent, et l'historique de ce qui a été envoyé (sujet, appli, heure, jamais le texte).
 */
class RelayChildRepository(
    private val context: Context,
    private val link: ChildLink,
    private val isProtectionEnabled: () -> Boolean,
) : ChildRepository {
    private val storage: SecureStorage = KeystoreSecureStorage(context, "child_ui")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var local = LocalChildData.load(storage)
    private val _state = MutableStateFlow(buildState())
    override val state: StateFlow<ChildState> = _state

    /** Notifications Google : en arrière-plan, la synchro dort jusqu'au signal de réveil du relais. */
    val wakeGate = WakeGate()
    private val push = PushRegistration(context, wakeGate, link::registerPushToken)

    private val syncLoop = SyncLoop(beforeStep = wakeGate::awaitTurn, afterStep = wakeGate::stepDone) {
        if (link.pairing() == LinkPairing.NotPaired) return@SyncLoop false
        push.ensureRegistered()
        val events = link.sync(waitSeconds = wakeGate.waitSeconds(25))
        events.forEach(::handle)
        if (link.pairing() == LinkPairing.Paired) reportProtectionIfNeeded()
        publish()
        link.pairing() == LinkPairing.Paired
    }

    init {
        syncLoop.start(scope)
    }

    /** Google a donné un nouveau jeton de notification : il sera transmis au relais au prochain tour. */
    fun pushTokenChanged() {
        push.invalidate()
        wakeGate.wake()
    }

    /** Une alerte attend d'être envoyée : réveille la synchro si elle dort (arrière-plan). */
    fun flushSoon() {
        wakeGate.wake()
    }

    override suspend fun pairWithCode(code: String): Boolean = withContext(Dispatchers.IO) {
        try {
            link.claim(code)
            update { LocalChildData(consent = it.consent) }
            push.invalidate()
            true
        } catch (e: InvalidPairingCodeException) {
            false
        } catch (e: RelayException) {
            Log.w(TAG, "Appairage impossible (${e.status})")
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Clé du parent refusée")
            false
        }
    }

    override fun recordConsent(given: Boolean) {
        update { it.copy(consent = if (given) Consent.GIVEN else Consent.REFUSED) }
        scope.launch { sendStatus() }
    }

    override fun answerChat(alertId: String, reply: ChildReply) {
        update { it.copy(answered = it.answered + (alertId to reply)) }
        scope.launch {
            runCatching { link.replyToChat(alertId, reply.ordinal) }
                .onFailure { Log.w(TAG, "Réponse non envoyée : ${it.javaClass.simpleName}") }
        }
    }

    override fun reset() {
        update { LocalChildData() }
    }

    /** Appelé par ChildApp quand une alerte part vers les parents : l'enfant la voit dans son historique. */
    fun recordAlertSent(alert: Alert) {
        update { it.copy(sent = (it.sent + SentAlert.from(alert)).takeLast(MAX_HISTORY)) }
    }

    private fun handle(event: ChildEvent) {
        when (event) {
            is ChildEvent.ChatRequested -> Unit // relu dans link.pendingChatRequests()
            ChildEvent.Unpaired -> update { it.copy(ended = true) }
            is ChildEvent.ProfileUpdated -> update {
                it.copy(
                    firstName = event.firstName,
                    categories = event.categories.mapNotNull { n -> AlertCategory.entries.firstOrNull { c -> c.name == n } }.toSet(),
                    apps = SourceApp.parseNames(event.apps),
                )
            }
            is ChildEvent.EvidenceShared -> if (event.sent) {
                val source = local.sent.firstOrNull { it.alertId == event.alertId }?.source ?: return
                update { it.copy(viewed = (it.viewed + ViewedMessage(source, Instant.now())).takeLast(MAX_HISTORY)) }
            }
        }
    }

    /** Prévient les parents si la protection a été coupée ou réactivée, et donne signe de vie régulièrement. */
    private fun reportProtectionIfNeeded() {
        val active = isProtectionEnabled()
        val last = local.lastStatusAt
        if (active != local.lastReportedProtection || last == null || last.isBefore(Instant.now().minus(HEARTBEAT))) sendStatus()
    }

    private fun sendStatus() {
        val active = isProtectionEnabled()
        val consent = when (local.consent) {
            Consent.GIVEN -> true
            Consent.REFUSED -> false
            Consent.UNKNOWN -> null
        }
        link.sendStatus(consent, active)
        update { it.copy(lastReportedProtection = active, lastStatusAt = Instant.now()) }
    }

    @Synchronized
    private fun update(change: (LocalChildData) -> LocalChildData) {
        local = change(local)
        local.save(storage)
        publish()
    }

    private fun publish() {
        _state.value = buildState()
    }

    private fun buildState(): ChildState {
        val data = local
        val pairing = when (val p = link.pairing()) {
            LinkPairing.NotPaired -> ChildPairing.NotPaired
            is LinkPairing.WaitingForParent -> ChildPairing.Verifying(p.fingerprint)
            LinkPairing.Paired -> ChildPairing.Paired
        }
        val pending = link.pendingChatRequests().lastOrNull()
        val chat = pending?.let { request -> ChildChat(request.requestId, chatText(request.requestId)) }
            ?: data.answered.entries.lastOrNull()?.let { (id, reply) -> ChildChat(id, chatText(id), reply) }
        val history = data.sent.map { ChildHistoryEvent.AlertSent(it.category, it.source, it.at) } +
            data.viewed.map { ChildHistoryEvent.MessageViewed(it.source, it.at) }
        return ChildState(
            pairing = pairing,
            consent = data.consent,
            firstName = data.firstName,
            settings = MonitoringSettings(categories = data.categories, apps = data.apps),
            history = history.sortedByDescending { it.at },
            chat = chat,
            ended = data.ended,
        )
    }

    private fun chatText(alertId: String): String {
        val sent = local.sent.firstOrNull { it.alertId == alertId }
            ?: return "Tes parents aimeraient parler avec toi d'un message. Est-ce qu'ils peuvent le regarder, ou préfères-tu qu'on en parle d'abord ?"
        return ChatTexts.parentRequest(
            Alert(alertId, "", sent.category, Severity.HIGH, sent.source, sent.at, evidenceAvailable = true, direction = sent.direction),
        )
    }

    private companion object {
        const val TAG = "ChildRepo"
        const val MAX_HISTORY = 200
        val HEARTBEAT: Duration = Duration.ofHours(6)
    }
}

internal data class SentAlert(val alertId: String, val category: AlertCategory, val source: SourceApp, val direction: Direction, val at: Instant) {
    companion object {
        fun from(alert: Alert) = SentAlert(alert.id, alert.category, alert.source, alert.direction, alert.detectedAt)
    }
}

internal data class ViewedMessage(val source: SourceApp, val at: Instant)

/** Données locales de l'appli Enfant, en JSON dans le stockage chiffré. */
internal data class LocalChildData(
    val consent: Consent = Consent.UNKNOWN,
    val firstName: String? = null,
    val categories: Set<AlertCategory> = AlertCategory.entries.toSet(),
    val apps: Set<SourceApp> = SourceApp.monitored.toSet(),
    val sent: List<SentAlert> = emptyList(),
    val viewed: List<ViewedMessage> = emptyList(),
    val answered: Map<String, ChildReply> = emptyMap(),
    val ended: Boolean = false,
    val lastReportedProtection: Boolean? = null,
    val lastStatusAt: Instant? = null,
) {
    fun save(storage: SecureStorage) {
        val json = JSONObject()
            .put("consent", consent.name)
            .put("firstName", firstName)
            .put("categories", JSONArray(categories.map { it.name }))
            .put("apps", JSONArray(apps.map { it.name }))
            .put("sent", JSONArray(sent.map {
                JSONObject().put("id", it.alertId).put("category", it.category.name).put("source", it.source.name)
                    .put("direction", it.direction.name).put("at", it.at.epochSecond)
            }))
            .put("viewed", JSONArray(viewed.map { JSONObject().put("source", it.source.name).put("at", it.at.epochSecond) }))
            .put("answered", JSONObject().apply { answered.forEach { (id, r) -> put(id, r.name) } })
            .put("ended", ended)
            .put("lastReportedProtection", lastReportedProtection)
            .put("lastStatusAt", lastStatusAt?.epochSecond)
        storage.write(KEY, json.toString())
    }

    companion object {
        private const val KEY = "child_ui"

        fun load(storage: SecureStorage): LocalChildData {
            val json = storage.read(KEY)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return LocalChildData()
            fun JSONArray?.strings() = if (this == null) emptyList() else (0 until length()).map { getString(it) }
            fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
            return runCatching {
                LocalChildData(
                    consent = Consent.valueOf(json.optString("consent", Consent.UNKNOWN.name)),
                    firstName = if (json.isNull("firstName")) null else json.optString("firstName"),
                    categories = json.optJSONArray("categories").strings().mapNotNull { n -> AlertCategory.entries.firstOrNull { it.name == n } }.toSet(),
                    apps = SourceApp.parseNames(json.optJSONArray("apps").strings()),
                    // Une appli inconnue (version plus ancienne ou plus récente) est ignorée, sans effacer le reste.
                    sent = json.optJSONArray("sent").objects().mapNotNull {
                        SentAlert(
                            it.getString("id"), AlertCategory.valueOf(it.getString("category")), SourceApp.fromName(it.getString("source")) ?: return@mapNotNull null,
                            Direction.valueOf(it.optString("direction", "UNKNOWN")), Instant.ofEpochSecond(it.getLong("at")),
                        )
                    },
                    viewed = json.optJSONArray("viewed").objects().mapNotNull {
                        ViewedMessage(SourceApp.fromName(it.getString("source")) ?: return@mapNotNull null, Instant.ofEpochSecond(it.getLong("at")))
                    },
                    answered = json.optJSONObject("answered")?.let { o -> o.keys().asSequence().associateWith { ChildReply.valueOf(o.getString(it)) } }.orEmpty(),
                    ended = json.optBoolean("ended"),
                    lastReportedProtection = if (json.isNull("lastReportedProtection") || !json.has("lastReportedProtection")) null else json.getBoolean("lastReportedProtection"),
                    lastStatusAt = if (json.isNull("lastStatusAt") || !json.has("lastStatusAt")) null else Instant.ofEpochSecond(json.getLong("lastStatusAt")),
                )
            }.getOrDefault(LocalChildData())
        }
    }
}
