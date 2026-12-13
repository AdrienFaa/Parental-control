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

        /**
         * Gravité interne à partir de laquelle le détecteur alerte, pour un sujet. Mal-être (suicide,
         * automutilation) : dès HIGH, ce qui était « Grave » ou « À surveiller » avant le 13/12/2026 (Adrien :
         * « pour mal-être il faut que ça prenne tout ») ; l'alerte part quand même en « Grave ».
         * Autres sujets : CRITICAL seulement.
         */
        fun detectionThreshold(category: AlertCategory): Severity =
            if (category == AlertCategory.SUICIDE_SELF_HARM) HIGH else ALERT_THRESHOLD
    }
}
