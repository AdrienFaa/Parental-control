package eu.parentalcontrol.core.model

/**
 * Gravité d'une alerte, de la plus faible à la plus forte (l'ordre des constantes compte).
 *
 * Le parent ne voit que deux niveaux (choix d'Adrien du 10/12/2026) : « Grave » et « À surveiller ».
 * LOW et MEDIUM restent internes : sous le seuil d'alerte par défaut (HIGH), ils ne sont jamais envoyés.
 */
enum class Severity(val labelFr: String) {
    LOW("Faible"),
    MEDIUM("Moyenne"),
    HIGH("À surveiller"),
    CRITICAL("Grave"),
}
