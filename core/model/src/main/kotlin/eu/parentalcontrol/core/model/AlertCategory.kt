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
    DRUGS_ALCOHOL("Drogues ou alcool"),
}
