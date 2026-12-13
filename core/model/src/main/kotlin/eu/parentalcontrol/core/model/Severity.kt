package eu.parentalcontrol.core.model

/**
 * Gravité d'une alerte, de la plus faible à la plus forte (l'ordre des constantes compte).
 *
 * Un seul niveau d'alerte (choix d'Adrien du 13/12/2026, qui retire « À surveiller ») : seules les
 * détections [CRITICAL] (« Grave ») sont envoyées au parent. LOW, MEDIUM et HIGH restent des niveaux
 * internes du détecteur, jamais signalés.
 */
enum class Severity(val labelFr: String) {
    LOW("Faible"),
    MEDIUM("Moyenne"),
    HIGH("Élevée"),
    CRITICAL("Grave"),
    ;

    companion object {
        /**
         * Gravité à partir de laquelle le parent est alerté. Côté Parent, une alerte « À surveiller » (HIGH)
         * envoyée par une ancienne appli Enfant est ignorée.
         */
        val ALERT_THRESHOLD: Severity = CRITICAL
    }
}
