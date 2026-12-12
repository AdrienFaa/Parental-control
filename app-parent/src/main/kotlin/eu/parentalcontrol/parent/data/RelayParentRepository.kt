package eu.parentalcontrol.parent.data

import android.content.Context
import android.util.Log
import eu.parentalcontrol.core.model.AgeRange
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.ChatRequest
import eu.parentalcontrol.core.model.ChildProfile
import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.NotificationMode
import eu.parentalcontrol.core.model.Sensitivity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.presentation.AlertInbox
import eu.parentalcontrol.core.presentation.LoginTexts
import eu.parentalcontrol.core.sync.HttpRelayApi
import eu.parentalcontrol.core.sync.PairingProgress
import eu.parentalcontrol.core.sync.ParentEvent
import eu.parentalcontrol.core.sync.ParentLink
import eu.parentalcontrol.core.sync.RelayException
import eu.parentalcontrol.core.sync.SecureStorage
import eu.parentalcontrol.core.sync.android.KeystoreSecureStorage
import eu.parentalcontrol.core.sync.android.RelaySettings
import eu.parentalcontrol.core.sync.android.PushRegistration
import eu.parentalcontrol.core.sync.android.SyncLoop
import eu.parentalcontrol.core.sync.android.WakeGate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

/**
 * Données réelles de l'appli Parent : relais + chiffrement de bout en bout ([ParentLink]).
 *
 * Ce qui reste sur ce téléphone, chiffré par l'Android Keystore : e-mail, prénoms, âges, réglages,
 * alertes reçues (sans texte), demandes « En discuter ». Le texte d'un message déclencheur n'est jamais
 * gardé : il est demandé à chaque affichage.
 */
class RelayParentRepository(context: Context) : ParentRepository {
    private val storage: SecureStorage = KeystoreSecureStorage(context, "parent_link")
    private val link = ParentLink(HttpRelayApi(RelaySettings(context).url), storage)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var local = LocalData.load(storage)
    private val pairing = mutableMapOf<String, PairingState>()
    private var pairingJob: Job? = null
    private val evidence = MutableSharedFlow<ParentEvent.EvidenceReceived>(extraBufferCapacity = 8)

    private val _state = MutableStateFlow(buildState())
    override val state: StateFlow<ParentState> = _state

    /** Notifications Google : en arrière-plan, la synchro dort jusqu'au signal de réveil du relais. */
    val wakeGate = WakeGate()
    private val push = PushRegistration(context, wakeGate, link::registerPushToken)

    private val syncLoop = SyncLoop(beforeStep = wakeGate::awaitTurn, afterStep = wakeGate::stepDone) {
        if (!link.isLoggedIn) return@SyncLoop false
        push.ensureRegistered()
        val events = link.sync(waitSeconds = wakeGate.waitSeconds(25))
        events.forEach(::handle)
        publish()
        true
    }

    init {
        syncLoop.start(scope)
    }

    /** Google a donné un nouveau jeton de notification : il sera transmis au relais au prochain tour. */
    fun pushTokenChanged() {
        push.invalidate()
        wakeGate.wake()
    }

    override suspend fun requestLoginCode(email: String): String? {
        // L'appel réseau bloquant tourne à part : passé le délai, le parent a une réponse même s'il n'est pas fini.
        // Sans cela, le bouton « Envoi… » pouvait rester bloqué sans explication.
        val request = scope.async {
            try {
                link.startLogin(email)
                null
            } catch (e: RelayException) {
                Log.w(TAG, "Demande de code impossible (${e.status})")
                LoginTexts.codeRequestError(e.status)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Seul le type de l'erreur est journalisé et affiché, jamais l'adresse.
                Log.w(TAG, "Demande de code impossible (${e.javaClass.simpleName})")
                LoginTexts.unexpectedError(e.javaClass.simpleName)
            }
        }
        return withTimeoutOrNull(LOGIN_REQUEST_TIMEOUT_MS) { request.await() } ?: run {
            Log.w(TAG, "Demande de code sans réponse après ${LOGIN_REQUEST_TIMEOUT_MS / 1000} s")
            LoginTexts.codeRequestError(0)
        }
    }

    override suspend fun verifyLoginCode(email: String, code: String): Boolean = withContext(Dispatchers.IO) {
        try {
            link.verifyLogin(email, code)
            update { it.copy(email = email.trim()) }
            push.invalidate()
            true
        } catch (e: RelayException) {
            false
        }
    }

    override fun addChild(firstName: String, ageRange: AgeRange): ChildProfile {
        val child = LocalChild(UUID.randomUUID().toString(), firstName.trim(), ageRange)
        update { it.copy(children = it.children + child) }
        return child.profile()
    }

    override suspend fun startPairing(childId: String) {
        val child = local.child(childId) ?: return
        pairingJob?.cancel()
        val invite = try {
            withContext(Dispatchers.IO) { link.createInvite(child.firstName) }
        } catch (e: RelayException) {
            Log.w(TAG, "Invitation impossible (${e.status})")
            return
        }
        setPairing(childId, PairingState.Waiting(invite.code, invite.qrPayload, Instant.ofEpochSecond(invite.expiresAtEpochSeconds)))
        // Attend que l'enfant saisisse le code, puis montre le nombre de vérification.
        pairingJob = scope.launch {
            while (isActive) {
                delay(2_000)
                when (val progress = runCatching { link.pairingProgress() }.getOrNull()) {
                    is PairingProgress.ReadyToConfirm -> {
                        setPairing(childId, PairingState.Verify(progress.fingerprint))
                        return@launch
                    }
                    PairingProgress.Expired, PairingProgress.None -> {
                        setPairing(childId, PairingState.NotStarted)
                        return@launch
                    }
                    else -> Unit
                }
            }
        }
    }

    override fun confirmFingerprint(childId: String) {
        scope.launch {
            try {
                val device = link.confirmPairing()
                val now = Instant.now()
                pairing.remove(childId)
                update { d -> d.withChild(childId) { it.copy(deviceId = device.deviceId, pairedAt = now, refused = false) } }
                sendProfile(childId)
            } catch (e: Exception) {
                Log.w(TAG, "Confirmation impossible : ${e.javaClass.simpleName}")
                setPairing(childId, PairingState.NotStarted)
            }
        }
    }

    override fun cancelPairing(childId: String) {
        pairingJob?.cancel()
        link.cancelPairing()
        setPairing(childId, PairingState.NotStarted)
    }

    override fun removeChild(childId: String) {
        val child = local.child(childId) ?: return
        update { d -> d.copy(children = d.children.filterNot { it.id == childId }) }
        child.deviceId?.let { deviceId ->
            scope.launch { runCatching { link.removeChild(deviceId) } }
        }
    }

    override fun updateSettings(childId: String, settings: MonitoringSettings) {
        update { d -> d.withChild(childId) { it.copy(settings = settings) } }
        scope.launch { sendProfile(childId) }
    }

    override fun markSeen(alertId: String) = update { it.copy(seen = it.seen + alertId) }

    override suspend fun revealMessage(alertId: String): String? {
        val alert = link.alerts().firstOrNull { it.id == alertId } ?: return null
        if (!alert.evidenceAvailable) return null
        return withContext(Dispatchers.IO) {
            try {
                link.requestEvidence(alert.childId, alertId)
            } catch (e: Exception) {
                return@withContext null
            }
            // Le téléphone de l'enfant répond dès qu'il est en ligne ; au-delà de 30 s, on abandonne.
            val response = withTimeoutOrNull(30_000) { evidence.first { it.alertId == alertId } } ?: return@withContext null
            if (response.text != null) update { it.copy(viewed = it.viewed + alertId) }
            response.text
        }
    }

    override fun sendChatRequest(alertId: String) {
        val alert = link.alerts().firstOrNull { it.id == alertId } ?: return
        update { it.copy(chats = it.chats + (alertId to LocalChat(Instant.now()))) }
        scope.launch {
            runCatching { link.sendChatRequest(alert.childId, PROMPT_ALERT, requestId = alertId) }
                .onFailure { Log.w(TAG, "Demande non envoyée : ${it.javaClass.simpleName}") }
        }
    }

    // --- Événements reçus ---

    private fun handle(event: ParentEvent) {
        when (event) {
            is ParentEvent.AlertReceived -> Unit // relues dans link.alerts() par publish()
            is ParentEvent.EvidenceReceived -> evidence.tryEmit(event)
            is ParentEvent.ChatReplied -> {
                val reply = ChildReply.entries.getOrNull(event.replyIndex) ?: return
                update { d ->
                    val chat = d.chats[event.requestId] ?: LocalChat(event.at)
                    d.copy(chats = d.chats + (event.requestId to chat.copy(reply = reply, repliedAt = event.at)))
                }
            }
            is ParentEvent.ChildStatusReceived -> update { d ->
                val child = d.children.firstOrNull { it.deviceId == event.childDeviceId } ?: return@update d
                d.withChild(child.id) {
                    it.copy(
                        refused = event.consentGiven == false,
                        consentAt = if (event.consentGiven == true) it.consentAt ?: event.at else it.consentAt,
                        protectionActive = event.protectionActive,
                        protectionChangedAt = if (it.protectionActive != event.protectionActive) event.at else it.protectionChangedAt,
                        lastSignal = event.at,
                    )
                }
            }
        }
    }

    private fun sendProfile(childId: String) {
        val child = local.child(childId) ?: return
        val deviceId = child.deviceId ?: return
        runCatching {
            link.sendProfile(deviceId, child.firstName, AlertCategory.encodeSettings(child.settings.categories), child.settings.apps.map { it.name })
        }.onFailure { Log.w(TAG, "Réglages non envoyés : ${it.javaClass.simpleName}") }
    }

    // --- État ---

    private fun setPairing(childId: String, state: PairingState) {
        if (state == PairingState.NotStarted) pairing.remove(childId) else pairing[childId] = state
        publish()
    }

    @Synchronized
    private fun update(change: (LocalData) -> LocalData) {
        local = change(local)
        local.save(storage)
        publish()
    }

    private fun publish() {
        _state.value = buildState()
    }

    private fun buildState(): ParentState {
        val data = local
        val byDevice = data.children.filter { it.deviceId != null }.associateBy { it.deviceId }
        val alerts = runCatching { link.alerts() }.getOrDefault(emptyList()).mapNotNull { alert ->
            byDevice[alert.childId]?.let { alert.copy(childId = it.id) }
        }
        return ParentState(
            email = data.email.takeIf { link.isLoggedIn },
            children = data.children.map { c ->
                FamilyChild(
                    profile = c.profile(),
                    settings = c.settings,
                    pairing = pairing[c.id] ?: when {
                        c.refused -> PairingState.Refused
                        c.pairedAt != null -> PairingState.Paired(c.pairedAt)
                        else -> PairingState.NotStarted
                    },
                    protection = ProtectionState(c.protectionActive, c.protectionChangedAt, c.lastSignal, c.consentAt),
                )
            },
            inbox = AlertInbox(alerts, data.seen),
            chats = data.chats.mapValues { (id, chat) -> ChatRequest(id, chat.sentAt, chat.reply, chat.repliedAt) },
            viewedMessages = data.viewed,
        )
    }

    private companion object {
        const val TAG = "ParentRepo"
        const val LOGIN_REQUEST_TIMEOUT_MS = 35_000L

        /** Demande pré-écrite liée à une alerte (texte : core:presentation ChatTexts.parentRequest). */
        const val PROMPT_ALERT = "alert"
    }
}

/** Enfant tel que connu sur le téléphone du parent. [deviceId] : identifiant de son téléphone chez le relais. */
internal data class LocalChild(
    val id: String,
    val firstName: String,
    val ageRange: AgeRange,
    val deviceId: String? = null,
    val pairedAt: Instant? = null,
    val refused: Boolean = false,
    val settings: MonitoringSettings = MonitoringSettings(),
    val protectionActive: Boolean = false,
    val protectionChangedAt: Instant? = null,
    val lastSignal: Instant? = null,
    val consentAt: Instant? = null,
) {
    fun profile() = ChildProfile(id, firstName, ageRange)
}

internal data class LocalChat(val sentAt: Instant, val reply: ChildReply? = null, val repliedAt: Instant? = null)

/** Données locales de l'appli Parent, en JSON dans le stockage chiffré. */
internal data class LocalData(
    val email: String? = null,
    val children: List<LocalChild> = emptyList(),
    val seen: Set<String> = emptySet(),
    val chats: Map<String, LocalChat> = emptyMap(),
    val viewed: Set<String> = emptySet(),
) {
    fun child(id: String) = children.firstOrNull { it.id == id }

    fun withChild(id: String, change: (LocalChild) -> LocalChild) =
        copy(children = children.map { if (it.id == id) change(it) else it })

    fun save(storage: SecureStorage) {
        val json = JSONObject()
            .put("email", email)
            .put("seen", JSONArray(seen.toList()))
            .put("viewed", JSONArray(viewed.toList()))
            .put("children", JSONArray(children.map { c ->
                JSONObject()
                    .put("id", c.id).put("firstName", c.firstName).put("age", c.ageRange.name)
                    .put("deviceId", c.deviceId).put("pairedAt", c.pairedAt?.epochSecond).put("refused", c.refused)
                    .put("categories", JSONArray(AlertCategory.encodeSettings(c.settings.categories)))
                    .put("apps", JSONArray(c.settings.apps.map { it.name }))
                    .put("sensitivity", c.settings.sensitivity.name)
                    .put("notificationMode", c.settings.notificationMode.name)
                    .put("quietNights", c.settings.quietNights)
                    .put("replyNotifications", c.settings.childReplyNotifications)
                    .put("protectionActive", c.protectionActive)
                    .put("protectionChangedAt", c.protectionChangedAt?.epochSecond)
                    .put("lastSignal", c.lastSignal?.epochSecond)
                    .put("consentAt", c.consentAt?.epochSecond)
            }))
            .put("chats", JSONObject().apply {
                chats.forEach { (id, chat) ->
                    put(id, JSONObject().put("sentAt", chat.sentAt.epochSecond).put("reply", chat.reply?.name).put("repliedAt", chat.repliedAt?.epochSecond))
                }
            })
        storage.write(KEY, json.toString())
    }

    companion object {
        private const val KEY = "parent_ui"

        fun load(storage: SecureStorage): LocalData {
            val json = storage.read(KEY)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return LocalData()
            fun JSONObject.instant(name: String) = if (isNull(name) || !has(name)) null else Instant.ofEpochSecond(getLong(name))
            fun JSONObject.string(name: String) = if (isNull(name) || !has(name)) null else getString(name)
            fun JSONArray?.strings() = if (this == null) emptyList() else (0 until length()).map { getString(it) }
            val children = json.optJSONArray("children")?.let { array ->
                (0 until array.length()).mapNotNull { i ->
                    val c = array.getJSONObject(i)
                    runCatching {
                        LocalChild(
                            id = c.getString("id"),
                            firstName = c.getString("firstName"),
                            ageRange = AgeRange.valueOf(c.getString("age")),
                            deviceId = c.string("deviceId"),
                            pairedAt = c.instant("pairedAt"),
                            refused = c.optBoolean("refused"),
                            settings = MonitoringSettings(
                                categories = AlertCategory.decodeSettings(c.optJSONArray("categories").strings()),
                                apps = SourceApp.parseNames(c.optJSONArray("apps").strings()),
                                sensitivity = Sensitivity.valueOf(c.optString("sensitivity", Sensitivity.CRITICAL_AND_WATCH.name)),
                                notificationMode = NotificationMode.valueOf(c.optString("notificationMode", NotificationMode.IMMEDIATE.name)),
                                quietNights = c.optBoolean("quietNights", true),
                                childReplyNotifications = c.optBoolean("replyNotifications", true),
                            ),
                            protectionActive = c.optBoolean("protectionActive"),
                            protectionChangedAt = c.instant("protectionChangedAt"),
                            lastSignal = c.instant("lastSignal"),
                            consentAt = c.instant("consentAt"),
                        )
                    }.getOrNull()
                }
            }.orEmpty()
            val chats = json.optJSONObject("chats")?.let { o ->
                o.keys().asSequence().associateWith { id ->
                    val c = o.getJSONObject(id)
                    LocalChat(
                        sentAt = Instant.ofEpochSecond(c.getLong("sentAt")),
                        reply = c.string("reply")?.let { r -> ChildReply.entries.firstOrNull { it.name == r } },
                        repliedAt = c.instant("repliedAt"),
                    )
                }
            }.orEmpty()
            return LocalData(
                email = json.string("email"),
                children = children,
                seen = json.optJSONArray("seen").strings().toSet(),
                chats = chats,
                viewed = json.optJSONArray("viewed").strings().toSet(),
            )
        }
    }
}
