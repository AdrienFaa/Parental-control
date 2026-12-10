package eu.parentalcontrol.core.crypto

import java.nio.ByteBuffer
import java.security.GeneralSecurityException

/**
 * HPKE (RFC 9180) + signature Ed25519, via Google Tink.
 *
 * Format d'un envoi : [version 1 octet][longueur signature 4 octets][signature][chiffré HPKE].
 * La signature couvre le contexte et le chiffré (« chiffrer puis signer »), le contexte est aussi
 * passé à HPKE comme « info » : le message ne s'ouvre que pour le bon couple expéditeur/destinataire.
 *
 * Limite assumée au MVP : pas de confidentialité persistante (forward secrecy) ; prévoir la rotation des clés.
 */
class TinkEndToEndCipher(private val ownKeys: DeviceKeys) : EndToEndCipher {

    override fun seal(plaintext: ByteArray, recipient: PublicIdentity, context: ByteArray): ByteArray {
        val ciphertext = DeviceKeys.encrypterFor(recipient).encrypt(plaintext, context)
        val signature = ownKeys.signer.sign(signedPart(context, ciphertext))
        return ByteBuffer.allocate(1 + 4 + signature.size + ciphertext.size)
            .put(VERSION).putInt(signature.size).put(signature).put(ciphertext).array()
    }

    override fun open(sealed: ByteArray, sender: PublicIdentity, context: ByteArray): ByteArray {
        try {
            val buffer = ByteBuffer.wrap(sealed)
            if (buffer.remaining() < 5 || buffer.get() != VERSION) throw SecurityException("Format inconnu")
            val signatureSize = buffer.int
            if (signatureSize !in 1..buffer.remaining()) throw SecurityException("Format invalide")
            val signature = ByteArray(signatureSize).also(buffer::get)
            val ciphertext = ByteArray(buffer.remaining()).also(buffer::get)
            DeviceKeys.verifierFor(sender).verify(signature, signedPart(context, ciphertext))
            return ownKeys.decrypter.decrypt(ciphertext, context)
        } catch (e: GeneralSecurityException) {
            throw SecurityException("Message refusé : signature ou chiffrement invalide", e)
        }
    }

    private fun signedPart(context: ByteArray, ciphertext: ByteArray): ByteArray =
        ByteBuffer.allocate(4 + context.size + ciphertext.size).putInt(context.size).put(context).put(ciphertext).array()

    private companion object {
        const val VERSION: Byte = 1
    }
}
