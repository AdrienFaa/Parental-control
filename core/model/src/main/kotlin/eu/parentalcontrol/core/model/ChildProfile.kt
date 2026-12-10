package eu.parentalcontrol.core.model

/** Tranche d'âge choisie par le parent à l'ajout d'un enfant. */
enum class AgeRange(val labelFr: String) {
    AGE_8_10("8–10 ans"),
    AGE_11_13("11–13 ans"),
    AGE_14_15("14–15 ans"),
    AGE_16_17("16–17 ans"),
}

/**
 * Enfant suivi par un parent. Plusieurs enfants par parent (MVP, décision d'Adrien du 10/12/2026).
 *
 * VIE PRIVÉE : le prénom et l'âge restent sur les téléphones de la famille, jamais sur le serveur.
 */
data class ChildProfile(
    val id: String,
    val firstName: String,
    val ageRange: AgeRange,
)
