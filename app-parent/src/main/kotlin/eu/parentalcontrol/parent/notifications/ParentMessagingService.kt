package eu.parentalcontrol.parent.notifications

import eu.parentalcontrol.core.sync.android.WakeGate
import eu.parentalcontrol.core.sync.android.WakeMessagingService
import eu.parentalcontrol.parent.ParentApplication
import eu.parentalcontrol.parent.data.RelayParentRepository

/**
 * Signal de réveil du relais (via Google, sans contenu) : l'appli relève ses alertes chiffrées,
 * puis [ParentApplication] affiche la notification.
 */
class ParentMessagingService : WakeMessagingService() {
    private val repository get() = (application as ParentApplication).repository as RelayParentRepository

    override fun wakeGate(): WakeGate = repository.wakeGate

    override fun pushTokenChanged(token: String) = repository.pushTokenChanged()
}
