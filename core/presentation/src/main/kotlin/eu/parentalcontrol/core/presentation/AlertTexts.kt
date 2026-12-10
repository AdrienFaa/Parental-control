package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.AlertCategory.DRUGS_ALCOHOL
import eu.parentalcontrol.core.model.AlertCategory.HARASSMENT
import eu.parentalcontrol.core.model.AlertCategory.SEXUAL_GROOMING
import eu.parentalcontrol.core.model.AlertCategory.SUICIDE_SELF_HARM
import eu.parentalcontrol.core.model.AlertCategory.VIOLENCE_THREATS
import eu.parentalcontrol.core.model.Direction

/** Numéro d'aide affiché sur le détail d'une alerte et dans l'écran Aide. Numéros français, gratuits. */
data class HelpLine(val number: String, val label: String, val note: String)

object HelpLines {
    val SUICIDE = HelpLine("3114", "Numéro national de prévention du suicide, 24 h/24, gratuit",
        "Pour vous aussi : des professionnels vous conseillent. Danger immédiat : 15 ou 112.")
    val CHILD_IN_DANGER = HelpLine("119", "Enfance en danger, 24 h/24, gratuit",
        "Vous pouvez aussi appeler pour être conseillé. Danger immédiat : 17 ou 112.")
    val CYBER_HARASSMENT = HelpLine("3018", "Harcèlement et violences numériques, gratuit",
        "Une aide aussi pour faire retirer les contenus.")
    val DRUGS = HelpLine("0 800 23 13 13", "Drogues Info Service, anonyme et gratuit", "Tous les jours.")

    /** Écran Aide du parent : libellé court + numéro. */
    val parentDirectory = listOf(
        "Prévention du suicide, 24 h/24" to SUICIDE.number,
        "Harcèlement en ligne" to CYBER_HARASSMENT.number,
        "Enfance en danger, 24 h/24" to CHILD_IN_DANGER.number,
        "Drogues Info Service" to DRUGS.number,
    )

    /** Écran « J'ai besoin de parler à quelqu'un » de l'enfant (tutoiement). */
    val childDirectory = listOf(
        SUICIDE.number to "Quand ça ne va vraiment pas. 24 h/24.",
        CYBER_HARASSMENT.number to "Harcèlement et violences en ligne.",
        CHILD_IN_DANGER.number to "Enfance en danger. 24 h/24.",
    )
}

/**
 * Textes des alertes, côté parent (vouvoiement) et côté enfant (tutoiement).
 *
 * Règles (Adrien, 10/12/2026) : ton calme, jamais de formulation violente (« l'envie d'en finir »),
 * pas de section « Que faire maintenant ». Le genre de l'enfant n'est pas connu : formulations neutres.
 */
object AlertTexts {

    /** Titre court dans la liste des alertes. */
    fun title(category: AlertCategory): String = when (category) {
        SUICIDE_SELF_HARM -> "Détresse possible"
        SEXUAL_GROOMING -> "Contact inquiétant"
        HARASSMENT -> "Harcèlement"
        VIOLENCE_THREATS -> "Violence"
        DRUGS_ALCOHOL -> "Drogues ou alcool"
    }

    /** Nature de l'alerte dans la notification développée (visible téléphone déverrouillé). */
    fun nature(category: AlertCategory): String = when (category) {
        SUICIDE_SELF_HARM -> "Mal-être"
        else -> title(category)
    }

    /** Description d'un sujet dans Réglages > Sujets surveillés. */
    fun topicLabel(category: AlertCategory): String = when (category) {
        SUICIDE_SELF_HARM -> "Détresse, pensées suicidaires"
        SEXUAL_GROOMING -> "Sexuel et grooming"
        HARASSMENT -> "Harcèlement"
        VIOLENCE_THREATS -> "Violence et menaces"
        DRUGS_ALCOHOL -> "Drogues et alcool"
    }

    fun topicDescription(category: AlertCategory): String = when (category) {
        SUICIDE_SELF_HARM -> "Mal-être, automutilation"
        SEXUAL_GROOMING -> "Approche d'un adulte, demandes de photos ou de secret"
        HARASSMENT -> "Messages blessants reçus ou envoyés"
        VIOLENCE_THREATS -> "Menaces, bagarres"
        DRUGS_ALCOHOL -> "Achat, vente, consommation"
    }

    /** Titre du détail d'une alerte. */
    fun headline(category: AlertCategory, child: String, direction: Direction): String = when (category) {
        SUICIDE_SELF_HARM -> "$child semble traverser un moment très difficile"
        SEXUAL_GROOMING -> "Un contact semble chercher à isoler $child"
        HARASSMENT -> when (direction) {
            Direction.OUTGOING -> "$child a envoyé un message blessant"
            else -> "$child reçoit des messages blessants"
        }
        VIOLENCE_THREATS -> "Un échange évoque de la violence"
        DRUGS_ALCOHOL -> "Il est question de drogues ou d'alcool"
    }

    /** Explication sous le titre. Jamais le contenu du message. */
    fun summary(category: AlertCategory, child: String, direction: Direction): String = when (category) {
        SUICIDE_SELF_HARM ->
            "Un message laisse penser que $child traverse un moment difficile. Ce n'est pas une certitude, " +
                "mais cela mérite d'en parler ensemble aujourd'hui."
        SEXUAL_GROOMING ->
            "Un message ressemble à une approche à caractère sexuel ou à une demande de garder le secret. " +
                "$child n'est pas en faute."
        HARASSMENT -> when (direction) {
            Direction.OUTGOING ->
                "Un message envoyé par $child peut blesser quelqu'un. Mieux vaut en parler calmement pour comprendre ce qui se passe."
            else ->
                "Un message vise $child de façon blessante. Le harcèlement n'est jamais la faute de la personne qui le subit."
        }
        VIOLENCE_THREATS ->
            "Un message parle de frapper ou de menacer quelqu'un. Cela peut être de la bravade, mais mieux vaut en discuter."
        DRUGS_ALCOHOL ->
            "Un message évoque l'achat, la vente ou la consommation de produits. Ce n'est pas forcément $child qui en parle."
    }

    fun helpLine(category: AlertCategory): HelpLine = when (category) {
        SUICIDE_SELF_HARM -> HelpLines.SUICIDE
        SEXUAL_GROOMING -> HelpLines.CHILD_IN_DANGER
        HARASSMENT -> HelpLines.CYBER_HARASSMENT
        VIOLENCE_THREATS -> HelpLines.CHILD_IN_DANGER
        DRUGS_ALCOHOL -> HelpLines.DRUGS
    }

    /** « Message envoyé sur WhatsApp » ou « WhatsApp » si le sens est inconnu. */
    fun origin(direction: Direction, appLabel: String): String = when (direction) {
        Direction.OUTGOING -> "Message envoyé sur $appLabel"
        Direction.INCOMING -> "Message reçu sur $appLabel"
        Direction.UNKNOWN -> appLabel
    }
}
