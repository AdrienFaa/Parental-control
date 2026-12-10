package eu.parentalcontrol.core.crypto

/**
 * Chiffrement de bout en bout entre l'appareil de l'enfant et celui du parent.
 * Les clés publiques sont échangées à l'appairage ; le serveur relais ne voit que du chiffré.
 *
 * Implémentation prévue : HPKE (RFC 9180) via Google Tink. À valider par l'architecture.
 */
interface EndToEndCipher {
    fun seal(plaintext: ByteArray, recipientPublicKey: ByteArray): ByteArray
    fun open(ciphertext: ByteArray): ByteArray
}
