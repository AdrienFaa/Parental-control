package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.model.Alert

/**
 * Liaison entre l'appareil de l'enfant et celui du parent, via un relais hébergé en UE.
 * Hypothèse : le relais ne stocke que des métadonnées d'alerte et des contenus chiffrés de bout en bout.
 * Aucune implémentation réseau pour l'instant.
 */
interface AlertTransport {
    /** Côté enfant : envoie une alerte (sans texte) au parent appairé. */
    suspend fun publish(alert: Alert)

    /** Côté enfant : répond à une demande « Voir le message » avec le message chiffré pour le parent. */
    suspend fun sendEvidence(alertId: String, sealedMessage: ByteArray)
}

/** Appairage d'un téléphone enfant avec un téléphone parent (code ou QR à définir). */
interface Pairing {
    suspend fun createInvite(): String
    suspend fun acceptInvite(code: String, publicKey: ByteArray)
}
