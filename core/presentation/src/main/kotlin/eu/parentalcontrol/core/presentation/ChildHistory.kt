package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant

/**
 * Ce que l'enfant voit de ce qui a été envoyé à ses parents (transparence) :
 * les alertes (sujet, appli, jour) et chaque consultation d'un message par un parent.
 */
sealed interface ChildHistoryEvent {
    val at: Instant
    val source: SourceApp

    data class AlertSent(val category: AlertCategory, override val source: SourceApp, override val at: Instant) : ChildHistoryEvent
    data class MessageViewed(override val source: SourceApp, override val at: Instant) : ChildHistoryEvent

    val label: String
        get() = when (this) {
            is AlertSent -> "${AlertTexts.title(category, source)} · ${source.labelFr}"
            is MessageViewed -> "Message consulté par un parent · ${source.labelFr}"
        }
}
