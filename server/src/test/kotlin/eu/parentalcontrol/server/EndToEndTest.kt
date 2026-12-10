package eu.parentalcontrol.server

import eu.parentalcontrol.core.crypto.InMemoryEvidenceVault
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.sync.ChildEvent
import eu.parentalcontrol.core.sync.ChildLink
import eu.parentalcontrol.core.sync.ChildPairing
import eu.parentalcontrol.core.sync.HttpRelayApi
import eu.parentalcontrol.core.sync.InMemorySecureStorage
import eu.parentalcontrol.core.sync.InvalidPairingCodeException
import eu.parentalcontrol.core.sync.PairingProgress
import eu.parentalcontrol.core.sync.ParentEvent
import eu.parentalcontrol.core.sync.ParentLink
import eu.parentalcontrol.core.sync.RelayException
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Parcours complet avec le vrai serveur sur un port local et le vrai client HTTP :
 * connexion parent, appairage, alerte chiffrée, « Voir le message », demande pré-écrite, retrait.
 */
class EndToEndTest {
    private val lastCode = AtomicReference<String>()
    private val woken = java.util.concurrent.CopyOnWriteArrayList<String>()
    private lateinit var store: RelayStore
    private lateinit var service: RelayService
    private lateinit var server: EmbeddedServer<*, *>
    private lateinit var api: HttpRelayApi

    @BeforeTest
    fun start() {
        store = RelayStore.inMemory()
        service = RelayService(store, RelayConfig(), { _, code -> lastCode.set(code) }, { woken += it })
        server = embeddedServer(CIO, host = "127.0.0.1", port = 0) { relayModule(service) }.start(wait = false)
        val port = runBlocking { server.engine.resolvedConnectors().first().port }
        api = HttpRelayApi("http://127.0.0.1:$port")
    }

    @AfterTest
    fun stop() {
        server.stop(100, 500)
        store.close()
    }

    private fun loggedInParent(email: String = "parent@example.eu"): ParentLink {
        val parent = ParentLink(api, InMemorySecureStorage())
        parent.startLogin(email)
        parent.verifyLogin(email, lastCode.get())
        return parent
    }

    private fun pair(parent: ParentLink, child: ChildLink, name: String = "Léa"): String {
        val invite = parent.createInvite(name)
        val childFingerprint = child.claim(invite.qrPayload)
        val progress = assertIs<PairingProgress.ReadyToConfirm>(parent.pairingProgress())
        assertEquals(childFingerprint, progress.fingerprint, "Le même nombre doit s'afficher des deux côtés")
        assertIs<ChildPairing.WaitingForParent>(child.pairing())
        return parent.confirmPairing().deviceId.also { assertEquals(ChildPairing.Paired, child.refreshPairing()) }
    }

    private fun alert(id: String, category: AlertCategory = AlertCategory.HARASSMENT) =
        Alert(id, "local", category, Severity.CRITICAL, SourceApp.INSTAGRAM, Instant.now(), evidenceAvailable = true)

    @Test
    fun `parcours complet parent - enfant`() {
        val parent = loggedInParent()
        val vault = InMemoryEvidenceVault()
        val child = ChildLink(api, InMemorySecureStorage(), vault)
        val childId = pair(parent, child)

        // L'enfant envoie une alerte : le parent la reçoit, sans texte.
        vault.store("a1", "message déclencheur", Instant.now())
        child.publishAlert(alert("a1"))
        val received = parent.sync().filterIsInstance<ParentEvent.AlertReceived>().single().alert
        assertEquals(AlertCategory.HARASSMENT, received.category)
        assertEquals(childId, received.childId)
        assertEquals(listOf("a1"), parent.alerts().map { it.id })

        // « Voir le message » : demande chiffrée, réponse automatique de l'enfant.
        parent.requestEvidence(childId, "a1")
        assertEquals(ChildEvent.EvidenceShared("a1", sent = true), child.sync().single())
        val evidence = parent.sync().filterIsInstance<ParentEvent.EvidenceReceived>().single()
        assertEquals("message déclencheur", evidence.text)

        // Demande pré-écrite et réponse.
        val requestId = parent.sendChatRequest(childId, "are_you_ok")
        val request = child.sync().filterIsInstance<ChildEvent.ChatRequested>().single()
        assertEquals("are_you_ok", request.promptId)
        assertEquals(1, child.pendingChatRequests().size)
        child.replyToChat(request.requestId, 2)
        assertTrue(child.pendingChatRequests().isEmpty())
        val reply = parent.sync().filterIsInstance<ParentEvent.ChatReplied>().single()
        assertEquals(requestId, reply.requestId)
        assertEquals(2, reply.replyIndex)

        // Accord de l'enfant et état de la protection, prénom et réglages envoyés à l'enfant.
        child.sendStatus(consentGiven = true, protectionActive = true)
        val status = parent.sync().filterIsInstance<ParentEvent.ChildStatusReceived>().single()
        assertEquals(true, status.consentGiven)
        parent.sendProfile(childId, "Léa", listOf("HARASSMENT"), listOf("WHATSAPP"))
        val profile = child.sync().filterIsInstance<ChildEvent.ProfileUpdated>().single()
        assertEquals("Léa", profile.firstName)

        // Tout a été lu : le serveur n'a plus rien en stock.
        assertEquals(0, store.countQueued(childId))
    }

    @Test
    fun `un message réveille le téléphone destinataire par son jeton de notification`() {
        val parent = loggedInParent()
        val child = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        pair(parent, child)
        assertTrue(parent.registerPushToken("jeton-parent"), "le relais annonce les signaux de réveil")
        assertTrue(child.registerPushToken("jeton-enfant"))

        child.publishAlert(alert("a1"))
        assertEquals(listOf("jeton-parent"), woken)

        // Jeton oublié : plus de signal (le téléphone reste en attente en direct).
        assertFalse(parent.registerPushToken(null))
        child.publishAlert(alert("a2"))
        assertEquals(listOf("jeton-parent"), woken)
    }

    @Test
    fun `un jeton de notification ne réveille qu'un seul appareil`() {
        val parent = loggedInParent()
        val child = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        val childId = pair(parent, child)
        child.registerPushToken("même-jeton")
        parent.registerPushToken("même-jeton")
        assertNull(store.device(childId)!!.pushToken)
        store.clearPushToken("même-jeton")
        assertTrue(store.devices(store.device(childId)!!.accountId).all { it.pushToken == null })
    }

    @Test
    fun `le serveur ne stocke que du chiffré`() {
        val parent = loggedInParent()
        val child = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        pair(parent, child)
        child.publishAlert(alert("a2", AlertCategory.SUICIDE_SELF_HARM))
        val parentDevice = store.devices(store.findAccountByEmail("parent@example.eu")!!).first { it.role.name == "PARENT" }
        val stored = store.inbox(parentDevice.id, 10).single().payload
        val decoded = java.util.Base64.getDecoder().decode(stored).decodeToString(throwOnInvalidSequence = false)
        assertFalse(decoded.contains("SUICIDE"), "La catégorie ne doit pas être lisible par le serveur")
    }

    @Test
    fun `plusieurs enfants pour un parent`() {
        val parent = loggedInParent()
        val léa = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        val tom = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        val léaId = pair(parent, léa, "Léa")
        val tomId = pair(parent, tom, "Tom")
        assertEquals(listOf("Léa", "Tom"), parent.children().map { it.name })

        léa.publishAlert(alert("l1"))
        tom.publishAlert(alert("t1", AlertCategory.DRUGS_ALCOHOL))
        val byChild = parent.sync().filterIsInstance<ParentEvent.AlertReceived>().associate { it.alert.id to it.alert.childId }
        assertEquals(mapOf("l1" to léaId, "t1" to tomId), byChild)
    }

    @Test
    fun `l'attente longue rend la main dès qu'un message arrive`() {
        val parent = loggedInParent()
        val child = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        pair(parent, child)
        val started = System.nanoTime()
        Thread {
            Thread.sleep(300)
            child.publishAlert(alert("a3"))
        }.start()
        val events = parent.sync(waitSeconds = 10)
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertEquals(1, events.size)
        assertTrue(elapsedMs < 5_000, "Réveil attendu sans attendre la fin du délai ($elapsedMs ms)")
    }

    @Test
    fun `un mauvais code de connexion est refusé, et bloqué après 5 essais`() {
        val parent = ParentLink(api, InMemorySecureStorage())
        parent.startLogin("p@example.eu")
        val good = lastCode.get()
        val bad = if (good == "000000") "000001" else "000000"
        repeat(5) { assertEquals(401, assertFailsWith<RelayException> { parent.verifyLogin("p@example.eu", bad) }.status) }
        assertFailsWith<RelayException> { parent.verifyLogin("p@example.eu", good) }
        assertFalse(parent.isLoggedIn)
    }

    @Test
    fun `un code d'appairage ne sert qu'une fois`() {
        val parent = loggedInParent()
        val invite = parent.createInvite("Léa")
        ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault()).claim(invite.code)
        assertFailsWith<InvalidPairingCodeException> {
            ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault()).claim(invite.code)
        }
    }

    @Test
    fun `un enfant non confirmé ne peut rien envoyer`() {
        val parent = loggedInParent()
        val child = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        child.claim(parent.createInvite("Léa").code)
        child.publishAlert(alert("a4"))
        assertTrue(parent.sync().isEmpty())
    }

    @Test
    fun `un QR code dont la clé ne correspond pas est refusé`() {
        val parent = loggedInParent()
        val invite = parent.createInvite("Léa")
        val other = loggedInParent("autre@example.eu").createInvite("X")
        // QR du premier parent, mais empreinte de clé d'un autre : simulation d'un serveur qui substitue la clé.
        val forged = "pcpair:1:${invite.code}:${other.qrPayload.substringAfterLast(':')}"
        assertFailsWith<SecurityException> { ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault()).claim(forged) }
    }

    @Test
    fun `retirer un enfant le déconnecte`() {
        val parent = loggedInParent()
        val child = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        val childId = pair(parent, child)
        parent.removeChild(childId)
        assertTrue(parent.children().isEmpty())
        assertEquals(listOf<ChildEvent>(ChildEvent.Unpaired), child.sync())
        assertEquals(ChildPairing.NotPaired, child.pairing())
    }

    @Test
    fun `supprimer le compte efface tout sur le serveur`() {
        val parent = loggedInParent()
        val child = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        pair(parent, child)
        child.publishAlert(alert("a5"))
        val accountId = store.findAccountByEmail("parent@example.eu")!!
        parent.deleteAccount()
        assertNull(store.findAccountByEmail("parent@example.eu"))
        assertTrue(store.devices(accountId).isEmpty())
        assertFalse(parent.isLoggedIn)
    }

    @Test
    fun `se reconnecter avec le même téléphone garde les enfants reliés`() {
        val storage = InMemorySecureStorage()
        val parent = ParentLink(api, storage)
        parent.startLogin("p@example.eu")
        parent.verifyLogin("p@example.eu", lastCode.get())
        val child = ChildLink(api, InMemorySecureStorage(), InMemoryEvidenceVault())
        pair(parent, child)

        // Nouveau jeton (ex. session expirée), mêmes clés : les alertes arrivent toujours.
        store.saveLoginCode("p@example.eu", "", Instant.now(), Instant.EPOCH) // efface l'anti-renvoi
        parent.startLogin("p@example.eu")
        parent.verifyLogin("p@example.eu", lastCode.get())
        child.publishAlert(alert("a6"))
        assertEquals(1, parent.sync().size)
    }
}
