package eu.parentalcontrol.core.crypto

import com.google.crypto.tink.HybridDecrypt
import com.google.crypto.tink.HybridEncrypt
import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.PublicKeySign
import com.google.crypto.tink.PublicKeyVerify
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.hybrid.HybridConfig
import com.google.crypto.tink.signature.SignatureConfig
import java.nio.ByteBuffer

/**
 * Clés privées d'un appareil : HPKE X25519 (pour déchiffrer ce qu'on lui envoie) et Ed25519 (pour signer).
 *
 * Elles ne quittent jamais le téléphone. [exportSecret] donne les clés en clair : l'appelant DOIT les ranger
 * dans un stockage chiffré (sur Android : chiffré par une clé de l'Android Keystore, non extractible).
 */
class DeviceKeys private constructor(
    private val encryption: KeysetHandle,
    private val signing: KeysetHandle,
) {
    val publicIdentity: PublicIdentity by lazy {
        PublicIdentity(
            encryptionKey = TinkProtoKeysetFormat.serializeKeysetWithoutSecret(encryption.publicKeysetHandle),
            signingKey = TinkProtoKeysetFormat.serializeKeysetWithoutSecret(signing.publicKeysetHandle),
        )
    }

    internal val decrypter: HybridDecrypt by lazy { encryption.getPrimitive(CONFIG, HybridDecrypt::class.java) }
    internal val signer: PublicKeySign by lazy { signing.getPrimitive(CONFIG, PublicKeySign::class.java) }

    /** Clés privées sérialisées EN CLAIR : à ne stocker que dans un stockage chiffré, jamais à journaliser. */
    fun exportSecret(): ByteArray {
        val enc = TinkProtoKeysetFormat.serializeKeyset(encryption, InsecureSecretKeyAccess.get())
        val sig = TinkProtoKeysetFormat.serializeKeyset(signing, InsecureSecretKeyAccess.get())
        return ByteBuffer.allocate(8 + enc.size + sig.size).putInt(enc.size).put(enc).putInt(sig.size).put(sig).array()
    }

    companion object {
        internal val CONFIG by lazy {
            HybridConfig.register()
            SignatureConfig.register()
            RegistryConfiguration.get()
        }

        /** HPKE de base, RFC 9180 : X25519, HKDF-SHA256, AES-256-GCM. */
        private const val HPKE_TEMPLATE = "DHKEM_X25519_HKDF_SHA256_HKDF_SHA256_AES_256_GCM_RAW"
        private const val SIGNING_TEMPLATE = "ED25519_RAW"

        fun generate(): DeviceKeys {
            CONFIG
            return DeviceKeys(
                KeysetHandle.generateNew(KeyTemplates.get(HPKE_TEMPLATE)),
                KeysetHandle.generateNew(KeyTemplates.get(SIGNING_TEMPLATE)),
            )
        }

        fun importSecret(bytes: ByteArray): DeviceKeys {
            CONFIG
            val buffer = ByteBuffer.wrap(bytes)
            fun next() = ByteArray(buffer.int).also(buffer::get)
            return DeviceKeys(
                TinkProtoKeysetFormat.parseKeyset(next(), InsecureSecretKeyAccess.get()),
                TinkProtoKeysetFormat.parseKeyset(next(), InsecureSecretKeyAccess.get()),
            )
        }

        internal fun encrypterFor(identity: PublicIdentity): HybridEncrypt {
            CONFIG
            return TinkProtoKeysetFormat.parseKeysetWithoutSecret(identity.encryptionKey)
                .getPrimitive(CONFIG, HybridEncrypt::class.java)
        }

        internal fun verifierFor(identity: PublicIdentity): PublicKeyVerify {
            CONFIG
            return TinkProtoKeysetFormat.parseKeysetWithoutSecret(identity.signingKey)
                .getPrimitive(CONFIG, PublicKeyVerify::class.java)
        }
    }
}
