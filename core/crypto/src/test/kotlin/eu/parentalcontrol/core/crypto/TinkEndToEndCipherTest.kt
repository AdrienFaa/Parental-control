package eu.parentalcontrol.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class TinkEndToEndCipherTest {
    private val child = DeviceKeys.generate()
    private val parent = DeviceKeys.generate()
    private val context = MessageContext.of("child-1", "parent-1")

    @Test
    fun `le parent ouvre ce que l'enfant lui a chiffré`() {
        val sealed = TinkEndToEndCipher(child).seal("alerte".encodeToByteArray(), parent.publicIdentity, context)
        val opened = TinkEndToEndCipher(parent).open(sealed, child.publicIdentity, context)
        assertEquals("alerte", opened.decodeToString())
    }

    @Test
    fun `le texte clair n'apparaît pas dans le chiffré`() {
        val secret = "message très secret".encodeToByteArray()
        val sealed = TinkEndToEndCipher(child).seal(secret, parent.publicIdentity, context)
        assertEquals(-1, sealed.decodeToString(throwOnInvalidSequence = false).indexOf("secret"))
    }

    @Test
    fun `un message signé par un autre appareil est refusé`() {
        val intruder = DeviceKeys.generate()
        val forged = TinkEndToEndCipher(intruder).seal("fausse alerte".encodeToByteArray(), parent.publicIdentity, context)
        assertFailsWith<SecurityException> { TinkEndToEndCipher(parent).open(forged, child.publicIdentity, context) }
    }

    @Test
    fun `un message détourné vers un autre destinataire est refusé`() {
        val sealed = TinkEndToEndCipher(child).seal("alerte".encodeToByteArray(), parent.publicIdentity, context)
        val otherContext = MessageContext.of("child-1", "parent-2")
        assertFailsWith<SecurityException> { TinkEndToEndCipher(parent).open(sealed, child.publicIdentity, otherContext) }
    }

    @Test
    fun `un chiffré modifié est refusé`() {
        val sealed = TinkEndToEndCipher(child).seal("alerte".encodeToByteArray(), parent.publicIdentity, context)
        sealed[sealed.size - 1] = (sealed[sealed.size - 1] + 1).toByte()
        assertFailsWith<SecurityException> { TinkEndToEndCipher(parent).open(sealed, child.publicIdentity, context) }
    }

    @Test
    fun `seul le destinataire peut déchiffrer`() {
        val sealed = TinkEndToEndCipher(child).seal("alerte".encodeToByteArray(), parent.publicIdentity, context)
        assertFailsWith<SecurityException> { TinkEndToEndCipher(child).open(sealed, child.publicIdentity, context) }
    }

    @Test
    fun `les clés exportées se réimportent`() {
        val restored = DeviceKeys.importSecret(parent.exportSecret())
        assertEquals(parent.publicIdentity, restored.publicIdentity)

        val sealed = TinkEndToEndCipher(child).seal("ok".encodeToByteArray(), parent.publicIdentity, context)
        assertEquals("ok", TinkEndToEndCipher(restored).open(sealed, child.publicIdentity, context).decodeToString())
    }

    @Test
    fun `l'identité publique survit à l'aller-retour en base64`() {
        val identity = child.publicIdentity
        assertEquals(identity, PublicIdentity.fromBase64(identity.toBase64()))
        assertContentEquals(identity.signingKey, PublicIdentity.fromBase64(identity.toBase64()).signingKey)
    }

    @Test
    fun `une identité malformée est refusée`() {
        assertFailsWith<IllegalArgumentException> { PublicIdentity.fromBytes(byteArrayOf(0, 0, 0, 99, 1)) }
    }

    @Test
    fun `l'empreinte est la même des deux côtés et change avec les clés`() {
        val a = PairingFingerprint.of(child.publicIdentity, parent.publicIdentity)
        assertEquals(a, PairingFingerprint.of(parent.publicIdentity, child.publicIdentity))
        assertEquals(15, a.length) // « 123 456 789 012 »
        assertNotEquals(a, PairingFingerprint.of(DeviceKeys.generate().publicIdentity, parent.publicIdentity))
    }
}
