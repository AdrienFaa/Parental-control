package eu.parentalcontrol.parent.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import eu.parentalcontrol.core.presentation.AlertFilter
import eu.parentalcontrol.core.presentation.ChildPhone
import eu.parentalcontrol.parent.ParentApplication
import eu.parentalcontrol.parent.data.ParentRepository

/** Navigation et sélection de l'enfant. Survit aux rotations d'écran. */
class ParentViewModel(app: Application) : AndroidViewModel(app) {
    val repository: ParentRepository = (app as ParentApplication).repository
    val notifier = app.let { (it as ParentApplication).notifier }

    val backStack = mutableStateListOf(initialRoute())
    var selectedChildId by mutableStateOf(repository.state.value.pairedChildren.firstOrNull()?.profile?.id)
    var filter by mutableStateOf(AlertFilter.ALL)

    /** Où le parent installe l'appli Enfant, par enfant (guide d'installation). */
    val childPhone = mutableStateMapOf<String, ChildPhone>()
    fun childPhone(childId: String): ChildPhone = childPhone[childId] ?: ChildPhone.CHILD_PHONE

    val current: Route get() = backStack.last()

    /** Sens du dernier changement d'écran : l'écran suivant glisse depuis la droite, le retour depuis la gauche. */
    var forward by mutableStateOf(true)
        private set

    fun navigate(route: Route) {
        forward = true
        backStack.add(route)
    }

    /** Remplace toute la pile (onglets, fin d'un parcours). */
    fun reset(route: Route) {
        // Onglets : Réglages est à droite d'Alertes.
        forward = !(route == Route.Alerts && current == Route.Settings)
        backStack.clear()
        backStack.add(route)
    }

    /** false si on est déjà à la racine (l'activité se ferme alors). */
    fun back(): Boolean {
        if (backStack.size <= 1) return false
        forward = false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    fun selectChild(id: String) {
        selectedChildId = id
        filter = AlertFilter.ALL
    }

    private fun initialRoute(): Route {
        val s = repository.state.value
        return when {
            s.email == null -> Route.Welcome
            s.pairedChildren.isEmpty() -> Route.AddChild
            else -> Route.Alerts
        }
    }
}
