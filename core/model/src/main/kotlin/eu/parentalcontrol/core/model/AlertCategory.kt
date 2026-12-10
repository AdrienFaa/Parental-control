package eu.parentalcontrol.core.model

/**
 * Catégories d'alerte du MVP. Toute nouvelle catégorie doit être validée côté produit
 * (voir CLAUDE.md, « Périmètre du MVP »).
 */
enum class AlertCategory(val labelFr: String, val fromText: Boolean = true) {
    SUICIDE_SELF_HARM("Suicide ou automutilation"),
    HARASSMENT("Harcèlement"),
    SEXUAL_GROOMING("Contenu sexuel ou grooming"),
    VIOLENCE_THREATS("Violence ou menaces"),

    /** Racisme et propos haineux (ajouté au MVP par Adrien le 10/12/2026 ; la radicalisation n'en fait pas partie). */
    HATE_RACISM("Haine et racisme"),

    /**
     * Un navigateur que l'appli ne sait pas lire est installé (ou déjà présent) sur le téléphone de l'enfant
     * (décision d'Adrien du 10/12/2026). Ne vient pas d'un texte analysé : seule l'appli installée est connue.
     */
    UNMONITORED_BROWSER("Navigateur non surveillé", fromText = false),
    DRUGS_ALCOHOL("Drogues ou alcool"),
}
