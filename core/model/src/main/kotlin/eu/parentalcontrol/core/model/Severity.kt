package eu.parentalcontrol.core.model

/**
 * Gravité d'une alerte, de la plus faible à la plus forte (l'ordre des constantes compte).
 *
 * Un seul niveau d'alerte (choix d'Adrien du 13/12/2026, qui retire « À surveiller ») : toute alerte envoyée
 * au parent est [CRITICAL] (« Grave »). LOW, MEDIUM et HIGH restent des niveaux internes du détecteur ;
 * le seuil de détection dépend du sujet ([detectionThreshold]).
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

        /** Sujets signalés dès HIGH (ancien « Grave » + « À surveiller »), décision d'Adrien du 13/12/2026. */
        val FROM_HIGH: Set<AlertCategory> = setOf(AlertCategory.SUICIDE_SELF_HARM, AlertCategory.DRUGS, AlertCategory.ALCOHOL)

        /**
         * Gravité interne à partir de laquelle le détecteur alerte, pour un sujet. Mal-être, drogues, alcool :
         * dès HIGH (ce qui était « Grave » ou « À surveiller » avant le 13/12/2026). Harcèlement, sexuel,
         * violence, haine : CRITICAL seulement. L'alerte part toujours en CRITICAL.
         */
        fun detectionThreshold(category: AlertCategory): Severity =
            if (category in FROM_HIGH) HIGH else ALERT_THRESHOLD
    }
}
