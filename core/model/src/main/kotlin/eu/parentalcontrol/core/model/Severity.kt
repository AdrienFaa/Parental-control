package eu.parentalcontrol.core.model

/** Gravité d'une alerte, de la plus faible à la plus forte (l'ordre des constantes compte). */
enum class Severity(val labelFr: String) {
    LOW("Faible"),
    MEDIUM("Moyenne"),
    HIGH("Élevée"),
    CRITICAL("Critique"),
}
