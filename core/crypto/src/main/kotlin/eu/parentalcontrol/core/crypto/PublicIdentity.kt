package eu.parentalcontrol.core.crypto

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Base64

/**
 * Partie publique des clés d'un appareil : clé HPKE (pour lui écrire) et clé Ed25519 (pour vérifier ce qu'il signe).
 * C'est la seule chose qu'un appareil confie au serveur. Format : deux jeux de clés Tink sans secret,
 * préfixés par leur longueur.
 */
class PublicIdentity(val encryptionKey: ByteArray, val signingKey: ByteArray) {

    fun toBytes(): ByteArray =
        ByteBuffer.allocate(8 + encryptionKey.size + signingKey.size)
            .putInt(encryptionKey.size).put(encryptionKey)
            .putInt(signingKey.size).put(signingKey)
            .array()

    fun toBase64(): String = Base64.getEncoder().encodeToString(toBytes())

    /** Empreinte SHA-256 de l'identité, utilisée dans le QR code pour vérifier la clé du parent. */
    fun digest(): ByteArray = MessageDigest.getInstance("SHA-256").digest(toBytes())

    override fun equals(other: Any?): Boolean = other is PublicIdentity && toBytes().contentEquals(other.toBytes())

    override fun hashCode(): Int = toBytes().contentHashCode()

    override fun toString(): String = "PublicIdentity(${digest().take(4).joinToString("") { "%02x".format(it) }}…)"

    companion object {
        private const val MAX_KEY_SIZE = 4096

        fun fromBytes(bytes: ByteArray): PublicIdentity {
            val buffer = ByteBuffer.wrap(bytes)
            fun next(): ByteArray {
                require(buffer.remaining() >= 4) { "Identité tronquée" }
                val size = buffer.int
                require(size in 1..MAX_KEY_SIZE && size <= buffer.remaining()) { "Identité invalide" }
                return ByteArray(size).also(buffer::get)
            }
            val encryption = next()
            val signing = next()
            require(!buffer.hasRemaining()) { "Identité invalide" }
            return PublicIdentity(encryption, signing)
        }

        fun fromBase64(value: String): PublicIdentity = fromBytes(Base64.getDecoder().decode(value))
    }
}
