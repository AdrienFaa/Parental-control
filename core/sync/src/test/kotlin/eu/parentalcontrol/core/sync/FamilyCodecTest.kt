package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.crypto.DeviceKeys
import eu.parentalcontrol.core.crypto.TinkEndToEndCipher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FamilyCodecTest {
    private val child = DeviceKeys.generate()
    private val parent = DeviceKeys.generate()
    private val childCodec = FamilyCodec(TinkEndToEndCipher(child), "child")
    private val parentCodec = FamilyCodec(TinkEndToEndCipher(parent), "parent")

    private fun notice(category: String) = FamilyMessage.AlertNotice("id", category, "CRITICAL", "WHATSAPP", 1, true)

    @Test
    fun `aller-retour d'une alerte`() {
        val sealed = childCodec.seal(notice("HARASSMENT"), "parent", parent.publicIdentity)
        assertEquals(notice("HARASSMENT"), parentCodec.open(sealed, "child", child.publicIdentity))
    }

    @Test
    fun `la taille du paquet ne trahit pas la catégorie`() {
        val short = childCodec.seal(notice("HARASSMENT"), "parent", parent.publicIdentity)
        val long = childCodec.seal(notice("SUICIDE_SELF_HARM"), "parent", parent.publicIdentity)
        assertEquals(short.length, long.length)
    }

    @Test
    fun `un paquet attribué au mauvais expéditeur est refusé`() {
        val sealed = childCodec.seal(notice("HARASSMENT"), "parent", parent.publicIdentity)
        assertFailsWith<SecurityException> { parentCodec.open(sealed, "autre", child.publicIdentity) }
    }

    @Test
    fun `le texte d'un message déclencheur n'apparaît pas dans toString`() {
        assertEquals(false, FamilyMessage.EvidenceResponse("a", "secret").toString().contains("secret"))
    }
}
