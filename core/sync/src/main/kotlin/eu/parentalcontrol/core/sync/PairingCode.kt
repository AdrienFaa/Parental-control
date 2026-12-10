package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.crypto.PublicIdentity
import java.security.MessageDigest
import java.util.Base64

/**
 * Ce que l'appli Parent montre pour relier un téléphone enfant : un code à 6 chiffres (à saisir)
 * et la même information sous forme de QR code, qui contient en plus l'empreinte de la clé du parent.
 *
 * Avec le QR, l'appli Enfant vérifie toute seule que le serveur lui a donné la bonne clé.
 * Avec le code saisi à la main, c'est la comparaison du nombre de vérification ([eu.parentalcontrol.core.crypto.PairingFingerprint])
 * sur les deux écrans qui protège.
 */
data class PairingInvite(
    val inviteId: String,
    val code: String,
    val expiresAtEpochSeconds: Long,
    val qrPayload: String,
)

/** Contenu lu par l'appli Enfant : code saisi ou QR scanné. */
data class PairingCode(val code: String, val parentKeyDigest: String?) {
    companion object {
        private const val QR_PREFIX = "pcpair:1:"
        private val CODE = Regex("^[0-9]{6}$")

        fun qrPayload(code: String, parentIdentity: PublicIdentity): String = "$QR_PREFIX$code:${shortDigest(parentIdentity)}"

        /** Accepte « 123456 », « 123 456 » ou le contenu du QR. Renvoie null si illisible. */
        fun parse(raw: String): PairingCode? {
            val text = raw.trim()
            if (text.startsWith(QR_PREFIX)) {
                val parts = text.removePrefix(QR_PREFIX).split(':')
                if (parts.size != 2 || !CODE.matches(parts[0]) || parts[1].isEmpty()) return null
                return PairingCode(parts[0], parts[1])
            }
            val digits = text.filterNot { it == ' ' || it == '-' }
            return if (CODE.matches(digits)) PairingCode(digits, null) else null
        }

        internal fun shortDigest(identity: PublicIdentity): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(identity.digest().copyOf(16))

        internal fun matches(digest: String, identity: PublicIdentity): Boolean =
            MessageDigest.isEqual(digest.encodeToByteArray(), shortDigest(identity).encodeToByteArray())
    }
}
