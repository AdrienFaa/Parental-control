package eu.parentalcontrol.core.model

/**
 * Catégories d'alerte du MVP. Toute nouvelle catégorie doit être validée côté produit
 * (voir CLAUDE.md, « Périmètre du MVP »).
 */
enum class AlertCategory(val labelFr: String) {
    SUICIDE_SELF_HARM("Suicide ou automutilation"),
    HARASSMENT("Harcèlement"),
    SEXUAL_GROOMING("Contenu sexuel ou grooming"),
    VIOLENCE_THREATS("Violence ou menaces"),

    /** Racisme, propos haineux, radicalisation (ajouté au MVP par Adrien le 10/12/2026). */
    HATE_RACISM("Haine et racisme"),
    DRUGS_ALCOHOL("Drogues ou alcool"),
}
