package eu.parentalcontrol.core.crypto

/**
 * Chiffrement de bout en bout entre les téléphones d'une famille (enfant et parents).
 * Le relais ne voit que du chiffré : il ne sait ni le type d'alerte, ni le contenu d'un message.
 *
 * Chaque envoi est chiffré pour UN appareil destinataire et signé par l'expéditeur, ce qui empêche
 * le serveur de fabriquer une fausse alerte. [context] lie le message à l'expéditeur et au destinataire
 * (voir [MessageContext]) : un message détourné vers un autre appareil ne s'ouvre pas.
 */
interface EndToEndCipher {
    fun seal(plaintext: ByteArray, recipient: PublicIdentity, context: ByteArray): ByteArray

    /** Lève [SecurityException] si la signature ne correspond pas à [sender] ou si le contexte diffère. */
    fun open(sealed: ByteArray, sender: PublicIdentity, context: ByteArray): ByteArray
}

/** Contexte lié à chaque message : version du protocole, appareil expéditeur, appareil destinataire. */
object MessageContext {
    fun of(fromDeviceId: String, toDeviceId: String): ByteArray =
        "pc-e2e-v1|$fromDeviceId|$toDeviceId".encodeToByteArray()
}
