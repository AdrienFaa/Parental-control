package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.AlertCategory.ALCOHOL
import eu.parentalcontrol.core.model.AlertCategory.DRUGS
import eu.parentalcontrol.core.model.AlertCategory.HARASSMENT
import eu.parentalcontrol.core.model.AlertCategory.HATE_RACISM
import eu.parentalcontrol.core.model.AlertCategory.SEXUAL_GROOMING
import eu.parentalcontrol.core.model.AlertCategory.SUICIDE_SELF_HARM
import eu.parentalcontrol.core.model.AlertCategory.UNMONITORED_BROWSER
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory.VIOLENCE_THREATS
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.SourceApp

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
    val ALCOHOL = HelpLine("0 980 980 930", "Alcool Info Service, anonyme et non surtaxé", "Tous les jours, de 8 h à 2 h.")

    /** Écran Aide du parent : libellé court + numéro. */
    val parentDirectory = listOf(
        "Prévention du suicide, 24 h/24" to SUICIDE.number,
        "Harcèlement en ligne" to CYBER_HARASSMENT.number,
        "Enfance en danger, 24 h/24" to CHILD_IN_DANGER.number,
        "Drogues Info Service" to DRUGS.number,
        "Alcool Info Service" to ALCOHOL.number,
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

    /** Titre court dans la liste des alertes. Pour un navigateur, le sexuel = contenu pornographique. */
    fun title(category: AlertCategory, source: SourceApp? = null): String = when (category) {
        SUICIDE_SELF_HARM -> "Détresse possible"
        SEXUAL_GROOMING -> if (source?.isSearch == true) "Contenu sexuel" else "Contact inquiétant"
        HARASSMENT -> "Harcèlement"
        VIOLENCE_THREATS -> "Violence"
        DRUGS -> "Drogues"
        ALCOHOL -> "Alcool"
        HATE_RACISM -> "Haine ou racisme"
        UNMONITORED_BROWSER -> "Navigateur non surveillé"
    }

    /** « 1 alerte », « 4 alertes » : taille d'un paquet. */
    fun count(n: Int): String = if (n == 1) "1 alerte" else "$n alertes"

    /** Ce que contient un paquet : « 4 messages repérés », « 2 recherches repérées », « 2 navigateurs installés ». */
    fun bundleContents(bundle: AlertBundle): String {
        val n = bundle.size
        val s = if (n > 1) "s" else ""
        return when {
            bundle.category == UNMONITORED_BROWSER -> "$n navigateur$s installé$s"
            bundle.first.source.isSearch -> "$n recherche$s repérée$s"
            else -> "$n message$s repéré$s"
        }
    }

    /** Ligne d'un paquet ouvert, numérotée dans l'ordre d'arrivée : « Message 1 », « Recherche 2 », « Tor Browser ». */
    fun bundleItem(alert: Alert, number: Int): String = when {
        alert.category == UNMONITORED_BROWSER -> alert.appName ?: "Navigateur $number"
        alert.source.isSearch -> "Recherche $number"
        else -> "Message $number"
    }

    /** Nature de l'alerte dans la notification développée (visible téléphone déverrouillé). */
    fun nature(category: AlertCategory, source: SourceApp? = null): String = title(category, source)

    /** Description d'un sujet dans Réglages > Sujets surveillés. */
    fun topicLabel(category: AlertCategory): String = when (category) {
        SUICIDE_SELF_HARM -> "Détresse, pensées suicidaires"
        SEXUAL_GROOMING -> "Sexuel et grooming"
        HARASSMENT -> "Harcèlement"
        VIOLENCE_THREATS -> "Violence et menaces"
        DRUGS -> "Drogues"
        ALCOHOL -> "Alcool"
        HATE_RACISM -> "Haine et racisme"
        UNMONITORED_BROWSER -> "Navigateur non surveillé installé"
    }

    fun topicDescription(category: AlertCategory): String = when (category) {
        SUICIDE_SELF_HARM -> "Mal-être, automutilation"
        SEXUAL_GROOMING -> "Approche d'un adulte, demandes de photos ou de secret, recherches pornographiques"
        HARASSMENT -> "Messages blessants reçus ou envoyés"
        VIOLENCE_THREATS -> "Menaces, bagarres"
        DRUGS -> "Achat, vente, consommation de cannabis ou d'autres drogues"
        ALCOHOL -> "Alcool entre mineurs, ivresse, consommation excessive"
        HATE_RACISM -> "Propos racistes ou haineux"
        UNMONITORED_BROWSER -> "Un navigateur que ${Brand.NAME} ne sait pas lire, installé ou déjà présent"
    }

    /** Titre du détail d'une alerte. */
    fun headline(alert: Alert, child: String): String =
        if (alert.category == UNMONITORED_BROWSER) "$child a installé ${alert.appName ?: "un navigateur"}, que ${Brand.NAME} ne lit pas"
        else headline(alert.category, child, alert.direction, alert.source)

    fun summary(alert: Alert, child: String): String =
        if (alert.category == UNMONITORED_BROWSER) unmonitoredSummary(alert.appName)
        else summary(alert.category, child, alert.direction, alert.source)

    private fun unmonitoredSummary(appName: String?): String =
        "Les recherches faites dans ${appName ?: "ce navigateur"} ne sont pas analysées. Ce n'est pas forcément pour " +
            "contourner la protection, mais mieux vaut en parler. Vous pouvez aussi demander de le désinstaller."

    fun headline(category: AlertCategory, child: String, direction: Direction, source: SourceApp? = null): String {
        if (category == UNMONITORED_BROWSER) return "$child a installé un navigateur que ${Brand.NAME} ne lit pas"
        if (source?.isSearch == true) return webHeadline(category, child)
        return when (category) {
            SUICIDE_SELF_HARM -> "$child semble traverser un moment très difficile"
            SEXUAL_GROOMING -> "Un contact semble chercher à isoler $child"
            HARASSMENT -> when (direction) {
                Direction.OUTGOING -> "$child a envoyé un message blessant"
                else -> "$child reçoit des messages blessants"
            }
            VIOLENCE_THREATS -> "Un échange évoque de la violence"
            DRUGS -> "Il est question de drogues"
            ALCOHOL -> "Il est question d'alcool"
            HATE_RACISM -> when (direction) {
                Direction.OUTGOING -> "$child a envoyé un message haineux"
                else -> "Un échange contient des propos haineux"
            }
            UNMONITORED_BROWSER -> error("traité plus haut")
        }
    }

    /** Explication sous le titre. Jamais le contenu du message. */
    fun summary(category: AlertCategory, child: String, direction: Direction, source: SourceApp? = null): String {
        if (category == UNMONITORED_BROWSER) return unmonitoredSummary(null)
        if (source?.isSearch == true) return webSummary(category, child)
        return when (category) {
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
            DRUGS ->
                "Un message évoque l'achat, la vente ou la consommation de drogues. Ce n'est pas forcément $child qui en parle."
            ALCOHOL ->
                "Un message évoque une consommation d'alcool. Ce n'est pas forcément $child qui en parle, mais mieux vaut en discuter."
            HATE_RACISM -> when (direction) {
                Direction.OUTGOING ->
                    "Un message envoyé par $child contient des propos racistes ou haineux. Mieux vaut en parler calmement pour comprendre d'où ils viennent."
                else ->
                    "Un message contient des propos racistes ou haineux. Il peut viser $child ou circuler dans un groupe."
            }
            UNMONITORED_BROWSER -> error("traité plus haut")
        }
    }

    /** Recherche ou site ouvert dans un navigateur (décision d'Adrien du 10/12/2026). */
    private fun webHeadline(category: AlertCategory, child: String): String = when (category) {
        SUICIDE_SELF_HARM -> "$child semble traverser un moment très difficile"
        SEXUAL_GROOMING -> "$child a cherché du contenu pornographique"
        HARASSMENT -> "Une recherche évoque du harcèlement"
        VIOLENCE_THREATS -> "Une recherche évoque de la violence"
        DRUGS -> "Une recherche évoque des drogues"
        ALCOHOL -> "Une recherche évoque l'alcool"
        HATE_RACISM -> "Une recherche évoque des idées haineuses"
        UNMONITORED_BROWSER -> error("pas une recherche")
    }

    private fun webSummary(category: AlertCategory, child: String): String = when (category) {
        SUICIDE_SELF_HARM ->
            "Une recherche sur internet laisse penser que $child traverse un moment difficile. Ce n'est pas une certitude, " +
                "mais cela mérite d'en parler ensemble aujourd'hui."
        SEXUAL_GROOMING ->
            "Une recherche ou un site ouvert dans le navigateur concerne du contenu pornographique. C'est une curiosité " +
                "fréquente à cet âge : mieux vaut en parler calmement, sans honte."
        HARASSMENT ->
            "Une recherche sur internet évoque du harcèlement. $child en est peut-être témoin ou victime : mieux vaut en parler calmement."
        VIOLENCE_THREATS ->
            "Une recherche sur internet évoque de la violence ou des armes. Cela peut être de la curiosité, mais mieux vaut en discuter."
        DRUGS ->
            "Une recherche sur internet évoque des drogues. Ce n'est pas forcément pour en consommer, mais mieux vaut en discuter."
        ALCOHOL ->
            "Une recherche sur internet évoque l'alcool. Ce n'est pas forcément pour en boire, mais mieux vaut en discuter."
        HATE_RACISM ->
            "Une recherche sur internet évoque des idées racistes ou haineuses. Mieux vaut en parler calmement pour comprendre d'où vient cet intérêt."
        UNMONITORED_BROWSER -> error("pas une recherche")
    }

    /** Numéro d'aide du détail de l'alerte, ou null quand aucun ne convient. */
    fun helpLine(category: AlertCategory): HelpLine? = when (category) {
        SUICIDE_SELF_HARM -> HelpLines.SUICIDE
        SEXUAL_GROOMING -> HelpLines.CHILD_IN_DANGER
        HARASSMENT -> HelpLines.CYBER_HARASSMENT
        VIOLENCE_THREATS -> HelpLines.CHILD_IN_DANGER
        DRUGS -> HelpLines.DRUGS
        ALCOHOL -> HelpLines.ALCOHOL
        HATE_RACISM -> HelpLines.CYBER_HARASSMENT
        UNMONITORED_BROWSER -> null
    }

    /** Ligne d'origine du détail d'une alerte. */
    fun origin(alert: Alert): String = when {
        alert.category == UNMONITORED_BROWSER -> "Appli installée sur le téléphone"
        alert.source.isSearch -> "Recherche dans ${alert.source.labelFr}"
        else -> origin(alert.direction, alert.source.labelFr)
    }

    /** « Message envoyé sur WhatsApp », « WhatsApp » si le sens est inconnu. */
    fun origin(direction: Direction, appLabel: String): String = when {
        direction == Direction.OUTGOING -> "Message envoyé sur $appLabel"
        direction == Direction.INCOMING -> "Message reçu sur $appLabel"
        else -> appLabel
    }
}
