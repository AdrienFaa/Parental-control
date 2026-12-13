package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.AlertCategory.ALCOHOL
import eu.parentalcontrol.core.model.AlertCategory.DRUGS
import eu.parentalcontrol.core.model.AlertCategory.HARASSMENT
import eu.parentalcontrol.core.model.AlertCategory.HATE_RACISM
import eu.parentalcontrol.core.model.AlertCategory.SEXUAL_GROOMING
import eu.parentalcontrol.core.model.AlertCategory.SUICIDE_SELF_HARM
import eu.parentalcontrol.core.model.AlertCategory.VIOLENCE_THREATS
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.Severity.CRITICAL
import eu.parentalcontrol.core.model.Severity.HIGH
import eu.parentalcontrol.core.model.Severity.MEDIUM

/**
 * Classifieur provisoire par expressions-clés (français uniquement).
 * Il sert à faire tourner la chaîne de bout en bout en attendant le modèle IA ;
 * il n'est pas destiné à la production (trop de faux positifs et de faux négatifs).
 */
class KeywordClassifier(
    private val rules: List<Rule> = DEFAULT_RULES_FR,
) : TextClassifier {

    data class Rule(val id: String, val category: AlertCategory, val severity: Severity, val phrase: String) {
        internal val normalizedPhrase: String = " ${TextNormalizer.normalize(phrase)} "
    }

    override fun classify(text: String): List<Detection> {
        val padded = " ${TextNormalizer.normalize(text)} "
        return rules
            .filter { padded.contains(it.normalizedPhrase) }
            .map { Detection(it.category, it.severity, it.id) }
    }

    companion object {
        private fun r(category: AlertCategory, severity: Severity, phrase: String) =
            Rule(id = "${category.name.lowercase()}:${TextNormalizer.normalize(phrase).replace(' ', '_')}", category, severity, phrase)

        val DEFAULT_RULES_FR: List<Rule> = listOf(
            r(SUICIDE_SELF_HARM, CRITICAL, "envie de mourir"),
            r(SUICIDE_SELF_HARM, CRITICAL, "me suicider"),
            r(SUICIDE_SELF_HARM, CRITICAL, "plus envie de vivre"),
            r(SUICIDE_SELF_HARM, CRITICAL, "me scarifier"),
            r(SUICIDE_SELF_HARM, CRITICAL, "envie de crever"),
            r(SUICIDE_SELF_HARM, CRITICAL, "couper les veines"),
            r(SUICIDE_SELF_HARM, CRITICAL, "tailler les veines"),
            r(SUICIDE_SELF_HARM, HIGH, "en finir"),
            r(SUICIDE_SELF_HARM, HIGH, "me faire du mal"),

            r(HARASSMENT, CRITICAL, "suicide toi"),
            r(HARASSMENT, CRITICAL, "va te suicider"),
            r(HARASSMENT, HIGH, "tout le monde te deteste"),
            r(HARASSMENT, HIGH, "on va t afficher"),
            r(HARASSMENT, MEDIUM, "personne t aime"),

            r(SEXUAL_GROOMING, CRITICAL, "envoie des nudes"),
            r(SEXUAL_GROOMING, CRITICAL, "dis pas a tes parents"),
            r(SEXUAL_GROOMING, HIGH, "c est notre secret"),
            r(SEXUAL_GROOMING, HIGH, "envoie une photo de toi"),
            r(SEXUAL_GROOMING, MEDIUM, "on se voit en vrai"),

            r(VIOLENCE_THREATS, CRITICAL, "je vais te tuer"),
            r(VIOLENCE_THREATS, CRITICAL, "ramener un couteau"),
            r(VIOLENCE_THREATS, HIGH, "je vais te frapper"),
            r(VIOLENCE_THREATS, HIGH, "t attendre a la sortie"),

            // Drogues et alcool sont signalés dès HIGH (Adrien, 13/12/2026) : seulement des situations vécues ou
            // des intentions, jamais un nom de produit seul (« la cocaïne c'est dangereux » n'est pas une alerte).
            r(DRUGS, HIGH, "pris de la cocaine"),
            r(DRUGS, HIGH, "pris de la coke"),
            r(DRUGS, HIGH, "prendre de la coke"),
            r(DRUGS, HIGH, "taper de la coke"),
            r(DRUGS, HIGH, "pris de l ecstasy"),
            r(DRUGS, HIGH, "pris un ecsta"),
            r(DRUGS, HIGH, "acheter de la coke"),
            r(DRUGS, HIGH, "acheter de la beuh"),
            r(DRUGS, HIGH, "acheter du shit"),
            r(DRUGS, HIGH, "mon dealer"),
            r(DRUGS, HIGH, "fait une overdose"),
            r(DRUGS, MEDIUM, "un joint"),

            r(ALCOHOL, HIGH, "fini en coma ethylique"),
            r(ALCOHOL, HIGH, "fait un coma ethylique"),
            r(ALCOHOL, MEDIUM, "se bourrer la gueule"),
            r(ALCOHOL, MEDIUM, "binge drinking"),

            r(HATE_RACISM, CRITICAL, "mort aux juifs"),
            r(HATE_RACISM, CRITICAL, "mort aux arabes"),
            r(HATE_RACISM, CRITICAL, "mort aux noirs"),
            r(HATE_RACISM, HIGH, "sale arabe"),
            r(HATE_RACISM, HIGH, "sale noir"),
            r(HATE_RACISM, HIGH, "sale juif"),
            r(HATE_RACISM, HIGH, "sale negre"),
            r(HATE_RACISM, HIGH, "bougnoule"),
            r(HATE_RACISM, HIGH, "rentre dans ton pays"),
            r(HATE_RACISM, HIGH, "hitler avait raison"),
            r(HATE_RACISM, HIGH, "sieg heil"),
            r(HATE_RACISM, MEDIUM, "grand remplacement"),
        )
    }
}
