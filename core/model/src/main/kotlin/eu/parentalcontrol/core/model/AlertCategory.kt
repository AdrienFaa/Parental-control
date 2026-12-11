package eu.parentalcontrol.core.model

/**
 * Catégories d'alerte du MVP. Toute nouvelle catégorie doit être validée côté produit
 * (voir CLAUDE.md, « Périmètre du MVP »).
 *
 * Compatibilité réseau et stockage : les noms échangés passent par [wireName] / [fromWireName] et
 * [encodeSettings] / [decodeSettings], jamais par `name` / `valueOf` directement.
 */
enum class AlertCategory(val labelFr: String, val fromText: Boolean = true) {
    SUICIDE_SELF_HARM("Suicide ou automutilation"),
    HARASSMENT("Harcèlement"),
    SEXUAL_GROOMING("Contenu sexuel ou grooming"),
    VIOLENCE_THREATS("Violence ou menaces"),

    /** Racisme et propos haineux (ajouté au MVP par Adrien le 10/12/2026 ; la radicalisation n'en fait pas partie). */
    HATE_RACISM("Haine et racisme"),

    /**
     * Drogues. Jusqu'au 11/12/2026, un seul sujet « Drogues ou alcool » (DRUGS_ALCOHOL) : Adrien l'a scindé en
     * [DRUGS] et [ALCOHOL]. Sur le réseau, [DRUGS] garde l'ancien nom « DRUGS_ALCOHOL » pour qu'une appli Parent
     * plus ancienne affiche encore ces alertes.
     */
    DRUGS("Drogues"),

    /** Alcool, séparé des drogues par Adrien le 11/12/2026. Coché par défaut, comme tous les sujets. */
    ALCOHOL("Alcool"),

    /**
     * Un navigateur que l'appli ne sait pas lire est installé (ou déjà présent) sur le téléphone de l'enfant
     * (décision d'Adrien du 10/12/2026). Ne vient pas d'un texte analysé : seule l'appli installée est connue.
     */
    UNMONITORED_BROWSER("Navigateur non surveillé", fromText = false),
    ;

    /** Nom échangé avec les autres téléphones et gardé sur le téléphone. */
    val wireName: String get() = if (this == DRUGS) LEGACY_DRUGS_ALCOHOL else name

    companion object {
        /** Ancien sujet unique « Drogues ou alcool ». */
        const val LEGACY_DRUGS_ALCOHOL = "DRUGS_ALCOHOL"

        /** Marque des réglages envoyés depuis la séparation : sans elle, l'ancien sujet vaut drogues ET alcool. */
        const val SPLIT_MARKER = "ALCOHOL_SPLIT"

        /** Catégorie d'une alerte reçue. null si elle vient d'une version plus récente (catégorie inconnue ici). */
        fun fromWireName(name: String): AlertCategory? = when (name) {
            LEGACY_DRUGS_ALCOHOL -> DRUGS
            else -> entries.firstOrNull { it.name == name }
        }

        /** Sujets cochés, à envoyer ou à garder. Une appli Enfant plus ancienne ignore les noms qu'elle ne connaît pas. */
        fun encodeSettings(categories: Set<AlertCategory>): List<String> =
            entries.filter { it in categories }.map { it.wireName } + SPLIT_MARKER

        /**
         * Sujets cochés, reçus ou relus. Venant d'une version d'avant la séparation (pas de [SPLIT_MARKER]),
         * « DRUGS_ALCOHOL » coche les drogues et l'alcool, comme avant.
         */
        fun decodeSettings(names: Collection<String>): Set<AlertCategory> {
            val known = names.mapNotNull { fromWireName(it) }.toMutableSet()
            if (SPLIT_MARKER !in names && LEGACY_DRUGS_ALCOHOL in names) known += ALCOHOL
            return known
        }
    }
}
