package eu.parentalcontrol.parent.ui

/** Écrans de l'appli Parent (numéros des maquettes entre parenthèses). */
sealed interface Route {
    data object Welcome : Route // P01
    data object Email : Route // P02
    data class Code(val email: String) : Route // P02b
    data object AddChild : Route // P03
    data class InstallChild(val childId: String) : Route // G01 Installer l'appli Enfant
    data class ChildSteps(val childId: String) : Route // G02 Ce que l'enfant va faire
    data class Pair(val childId: String) : Route // P04
    data class FollowSetup(val childId: String) : Route // G03 Suivi en direct de l'installation
    data class SettingsGuide(val childId: String, val step: Int) : Route // P18 à P18d Guide de réglage
    data class SetupDone(val childId: String) : Route // P18e Tout est prêt
    data class Refused(val childId: String) : Route // P05
    data object Alerts : Route // P06, P07
    data class AlertBundle(val bundleId: String) : Route // P08b Paquet d'alertes
    data class AlertDetail(val alertId: String, val revealNow: Boolean = false) : Route // P08, P09, P10
    data class Protection(val childId: String) : Route // P11
    data class Chat(val alertId: String) : Route // P16
    data object Children : Route // P17
    data object Settings : Route // P13
    data object Topics : Route // P13a
    data object Apps : Route // P13b
    data object Sensitivity : Route // P13c
    data object Notifications : Route // P13d
    data object ChildCard : Route // P14
    data object Help : Route // P15
}
