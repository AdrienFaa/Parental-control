package eu.parentalcontrol.core.crypto

import java.security.MessageDigest

/**
 * Nombre de vérification affiché sur les deux téléphones à l'appairage (comme les « numéros de sécurité »).
 * S'il est identique des deux côtés, aucun intermédiaire (même le serveur) n'a substitué une clé.
 *
 * L'ordre des deux identités n'a pas d'importance : parent et enfant obtiennent le même nombre.
 */
object PairingFingerprint {
    const val DIGITS = 12

    fun of(a: PublicIdentity, b: PublicIdentity): String {
        val (first, second) = listOf(a.digest(), b.digest()).sortedWith(::compareBytes)
        val hash = MessageDigest.getInstance("SHA-256").run {
            update("pc-fingerprint-v1".encodeToByteArray())
            update(first)
            update(second)
            digest()
        }
        // 12 chiffres = 4 blocs de 5 octets réduits modulo 1000 : biais négligeable.
        return (0 until DIGITS / 3).joinToString(" ") { block ->
            var value = 0L
            for (i in 0 until 5) value = (value shl 8) or (hash[block * 5 + i].toLong() and 0xFF)
            "%03d".format(value % 1000)
        }
    }

    private fun compareBytes(x: ByteArray, y: ByteArray): Int {
        for (i in 0 until minOf(x.size, y.size)) {
            val diff = (x[i].toInt() and 0xFF) - (y[i].toInt() and 0xFF)
            if (diff != 0) return diff
        }
        return x.size - y.size
    }
}
