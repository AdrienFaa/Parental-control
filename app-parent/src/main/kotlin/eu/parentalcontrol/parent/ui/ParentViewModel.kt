package eu.parentalcontrol.parent.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import eu.parentalcontrol.core.presentation.AlertFilter
import eu.parentalcontrol.parent.ParentApplication
import eu.parentalcontrol.parent.data.ParentRepository

/** Navigation et sélection de l'enfant. Survit aux rotations d'écran. */
class ParentViewModel(app: Application) : AndroidViewModel(app) {
    val repository: ParentRepository = (app as ParentApplication).repository
    val notifier = app.let { (it as ParentApplication).notifier }

    val backStack = mutableStateListOf(initialRoute())
    var selectedChildId by mutableStateOf(repository.state.value.pairedChildren.firstOrNull()?.profile?.id)
    var filter by mutableStateOf(AlertFilter.ALL)

    val current: Route get() = backStack.last()

    fun navigate(route: Route) { backStack.add(route) }

    /** Remplace toute la pile (onglets, fin d'un parcours). */
    fun reset(route: Route) {
        backStack.clear()
        backStack.add(route)
    }

    /** false si on est déjà à la racine (l'activité se ferme alors). */
    fun back(): Boolean {
        if (backStack.size <= 1) return false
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
