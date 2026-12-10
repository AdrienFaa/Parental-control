package eu.parentalcontrol.child.data

import eu.parentalcontrol.core.sync.android.WakeGate
import eu.parentalcontrol.core.sync.android.WakeMessagingService

/**
 * Signal de réveil du relais (via Google, sans contenu) : l'appli relève les demandes chiffrées des parents,
 * puis [ChildServices.startNotifications] affiche « Un message de tes parents ».
 */
class ChildMessagingService : WakeMessagingService() {
    private val repository get() = ChildServices.repository(this) as RelayChildRepository

    override fun wakeGate(): WakeGate = repository.wakeGate

    override fun pushTokenChanged(token: String) = repository.pushTokenChanged()
}
