package eu.parentalcontrol.core.presentation

/** Où le parent installe l'appli Enfant. [THIS_PHONE] : les deux applis sur le même téléphone, pour essayer. */
enum class ChildPhone { CHILD_PHONE, THIS_PHONE }

/** Une étape du suivi de l'installation, cochée quand elle est faite sur le téléphone de l'enfant. */
data class SetupStep(val label: String, val done: Boolean)

/**
 * Textes du guide d'installation de l'appli Parent : installer l'appli Enfant, l'associer, l'activer.
 * Vouvoiement du parent, genre de l'enfant inconnu (formulations neutres).
 * Mots à éviter (promesse de garantie) : « protège », « protection », « sécurise ».
 */
object SetupGuideTexts {
    /** Nom de l'appli Enfant tel qu'il apparaît dans la liste des applis d'Android. */
    val CHILD_APP = "${Brand.NAME} Enfant"

    /** Nom du réglage dans Accessibilité (libellé du service, `accessibility_service_label` de l'appli Enfant). */
    const val ACCESSIBILITY_ENTRY = "Protection des messages"

    fun phoneChoice(choice: ChildPhone, name: String) = when (choice) {
        ChildPhone.CHILD_PHONE -> "Sur le téléphone de $name"
        ChildPhone.THIS_PHONE -> "Sur ce téléphone"
    }

    fun phoneChoiceDescription(choice: ChildPhone) = when (choice) {
        ChildPhone.CHILD_PHONE -> "Le cas habituel."
        ChildPhone.THIS_PHONE -> "Pour essayer seul : les deux applis sur le même téléphone."
    }

    /** Version de test : le fichier est envoyé à la main, pas de lien Play Store. */
    fun installSteps(choice: ChildPhone, name: String): List<String> = listOf(
        when (choice) {
            ChildPhone.CHILD_PHONE -> "Sur le téléphone de $name, ouvrez le fichier « 2-appli-enfant.apk » que vous avez reçu."
            ChildPhone.THIS_PHONE -> "Ouvrez le fichier « 2-appli-enfant.apk » que vous avez reçu."
        },
        "Android demande d'autoriser l'installation depuis cette source (Drive, WhatsApp, Chrome…) : acceptez.",
        "Si Play Protect affiche un avertissement, touchez « Plus de détails », puis « Installer quand même ». " +
            "C'est normal pour une version de test.",
    )

    fun childStepsTitle(choice: ChildPhone, name: String) = when (choice) {
        ChildPhone.CHILD_PHONE -> "Ce que $name va faire"
        ChildPhone.THIS_PHONE -> "Les étapes dans l'appli Enfant"
    }

    fun childStepsIntro(choice: ChildPhone, name: String) = when (choice) {
        ChildPhone.CHILD_PHONE -> "Faites-le ensemble, avec le téléphone de $name à côté du vôtre. Comptez cinq minutes."
        ChildPhone.THIS_PHONE -> "Vous passerez d'une appli à l'autre. Comptez cinq minutes."
    }

    fun childSteps(choice: ChildPhone, name: String): List<String> = when (choice) {
        ChildPhone.CHILD_PHONE -> listOf(
            "Ouvrir $CHILD_APP et saisir le code à 6 chiffres que vous allez afficher.",
            "Vérifier avec vous que les deux téléphones affichent les mêmes nombres.",
            "Lire ce que l'appli voit et ne voit pas, puis donner son accord.",
            "Activer $CHILD_APP dans le réglage Accessibilité d'Android, sous « $ACCESSIBILITY_ENTRY ».",
        )
        ChildPhone.THIS_PHONE -> listOf(
            "Ouvrir $CHILD_APP et saisir le code à 6 chiffres que vous allez afficher.",
            "Revenir ici et vérifier que les nombres sont les mêmes dans les deux applis.",
            "Retourner dans $CHILD_APP, lire ce que l'appli voit, puis donner l'accord.",
            "Activer $CHILD_APP dans le réglage Accessibilité d'Android, sous « $ACCESSIBILITY_ENTRY ».",
        )
    }

    /** Piège n°1 d'une appli installée hors du Play Store : Android grise le réglage Accessibilité. */
    const val RESTRICTED_TITLE = "Réglage grisé ?"
    val RESTRICTED_HELP =
        "Android bloque ce réglage pour les applis installées hors du Play Store. Ouvrez Paramètres › Applis › $CHILD_APP, " +
            "touchez le menu ⋮ en haut à droite, puis « Autoriser les paramètres restreints ». Recommencez ensuite."

    const val BATTERY_TITLE = "Conseillé : la batterie"
    val BATTERY_HELP =
        "Pour que les alertes partent sans délai : Paramètres › Applis › $CHILD_APP › Batterie › « Sans restriction »."

    /** Texte de l'écran du code (P04). Pas de scan : il n'existe pas encore dans l'appli Enfant. */
    fun pairBody(choice: ChildPhone, name: String, showQr: Boolean): String = when (choice) {
        ChildPhone.CHILD_PHONE ->
            if (showQr) "Sur son téléphone, ouvrez l'appli $CHILD_APP et scannez ce code, ou saisissez le code à 6 chiffres."
            else "Sur le téléphone de $name, ouvrez l'appli $CHILD_APP et saisissez ce code."
        ChildPhone.THIS_PHONE ->
            "Retenez ce code, ouvrez l'appli $CHILD_APP et saisissez-le. Revenez ensuite ici : " +
                "les nombres à vérifier s'afficheront."
    }

    const val OPEN_CHILD_APP = "Ouvrir l'appli Enfant"
    const val CODE_COPIED = "Code copié : vous pouvez le coller dans l'appli Enfant."
    val CHILD_APP_MISSING = "L'appli $CHILD_APP n'est pas encore installée sur ce téléphone."

    /** Écran de vérification, quand les deux applis sont sur le même téléphone. */
    const val VERIFY_SAME_PHONE = "L'appli Enfant affiche aussi ces nombres. S'ils sont identiques, confirmez."

    fun followTitle(choice: ChildPhone, name: String) = when (choice) {
        ChildPhone.CHILD_PHONE -> "Dernières étapes sur le téléphone de $name"
        ChildPhone.THIS_PHONE -> "Terminez dans l'appli Enfant"
    }

    /** Suivi en direct : les étapes se cochent quand le téléphone de l'enfant les signale. */
    fun followSteps(name: String, consentGiven: Boolean, enabled: Boolean): List<SetupStep> = listOf(
        SetupStep("Téléphones associés", true),
        SetupStep("Accord de $name", consentGiven || enabled),
        SetupStep("$CHILD_APP activé dans Accessibilité", enabled),
    )

    fun followNote(name: String, consentGiven: Boolean, enabled: Boolean) = when {
        enabled -> "Tout est en place. Vous recevrez une alerte seulement pour les sujets graves."
        consentGiven -> "$name a donné son accord. Il reste à activer $CHILD_APP dans Accessibilité."
        else -> "$name lit ce que l'appli voit et ne voit pas, puis décide. Cet écran se met à jour tout seul."
    }
}
