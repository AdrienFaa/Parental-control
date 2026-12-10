package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.crypto.EndToEndCipher
import eu.parentalcontrol.core.crypto.MessageContext
import eu.parentalcontrol.core.crypto.PublicIdentity
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.util.Base64

/**
 * Transforme un [FamilyMessage] en paquet chiffré pour un appareil, et inversement.
 *
 * Avant chiffrement, le JSON est complété jusqu'à un multiple de [PAD_BLOCK] octets : sinon la taille
 * du paquet trahirait le type d'alerte (« DRUGS_ALCOHOL » est plus long que « HARASSMENT »).
 */
class FamilyCodec(private val cipher: EndToEndCipher, private val ownDeviceId: String) {

    fun seal(message: FamilyMessage, toDeviceId: String, recipient: PublicIdentity): String {
        val json = JSON.encodeToString(FamilyMessage.serializer(), message).encodeToByteArray()
        val sealed = cipher.seal(pad(json), recipient, MessageContext.of(ownDeviceId, toDeviceId))
        return Base64.getEncoder().encodeToString(sealed)
    }

    /** Lève [SecurityException] si le paquet n'a pas été signé par [sender] pour cet appareil. */
    fun open(payload: String, fromDeviceId: String, sender: PublicIdentity): FamilyMessage {
        val sealed = try {
            Base64.getDecoder().decode(payload)
        } catch (e: IllegalArgumentException) {
            throw SecurityException("Paquet illisible", e)
        }
        val plain = unpad(cipher.open(sealed, sender, MessageContext.of(fromDeviceId, ownDeviceId)))
        return JSON.decodeFromString(FamilyMessage.serializer(), plain.decodeToString())
    }

    internal companion object {
        const val PAD_BLOCK = 512

        val JSON = Json { ignoreUnknownKeys = true; classDiscriminator = "type" }

        fun pad(data: ByteArray): ByteArray {
            val size = ((data.size + 4) / PAD_BLOCK + 1) * PAD_BLOCK
            return ByteBuffer.allocate(size).putInt(data.size).put(data).array()
        }

        fun unpad(padded: ByteArray): ByteArray {
            val buffer = ByteBuffer.wrap(padded)
            val size = buffer.int
            if (size < 0 || size > buffer.remaining()) throw SecurityException("Bourrage invalide")
            return ByteArray(size).also(buffer::get)
        }
    }
}
