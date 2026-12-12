package eu.parentalcontrol.core.presentation

/** Textes de la connexion du parent (e-mail + code à 6 chiffres). */
object LoginTexts {
    /**
     * Message à afficher quand la demande de code échoue, d'après le code HTTP du relais
     * (0 = serveur injoignable). Sans ce message, le parent attend un e-mail qui ne viendra pas.
     */
    fun codeRequestError(status: Int): String = when (status) {
        0 -> "Connexion au serveur impossible. Vérifiez votre connexion Internet, puis réessayez."
        400 -> "Cette adresse e-mail ne semble pas valide. Vérifiez-la."
        429 -> "Un code vient d'être envoyé. Patientez une minute avant d'en demander un autre."
        else -> "L'e-mail n'a pas pu être envoyé. Réessayez dans un instant."
    }

    /** Erreur imprévue côté appli : le type d'erreur (jamais l'adresse) aide à la retrouver avec le testeur. */
    fun unexpectedError(type: String): String =
        "Le code n'a pas pu être demandé (erreur ${type.ifBlank { "inconnue" }}). Réessayez, ou signalez-le avec ce nom d'erreur."
}
