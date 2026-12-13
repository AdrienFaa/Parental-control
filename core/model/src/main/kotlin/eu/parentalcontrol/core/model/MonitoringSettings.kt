package eu.parentalcontrol.core.model

/**
 * Réglages d'un enfant, choisis par le parent. Propres à chaque enfant.
 * L'enfant voit dans son appli les sujets et les applis surveillés (transparence).
 * Plus de réglage de sensibilité ni de résumé du soir (Adrien, 13/12/2026) : un seul niveau, « Grave »,
 * toujours notifié tout de suite.
 */
data class MonitoringSettings(
    val categories: Set<AlertCategory> = AlertCategory.entries.toSet(),
    val apps: Set<SourceApp> = SourceApp.monitored.toSet(),
    /** Notification quand l'enfant répond à une demande du chat. */
    val childReplyNotifications: Boolean = true,
) {
    /** true si cette alerte doit être montrée au parent avec ces réglages. */
    fun accepts(alert: Alert): Boolean =
        alert.category in categories && (alert.source in apps || !alert.source.isMonitored) && alert.severity >= Severity.ALERT_THRESHOLD

    fun withCategory(category: AlertCategory, enabled: Boolean) =
        copy(categories = if (enabled) categories + category else categories - category)

    fun withApp(app: SourceApp, enabled: Boolean) =
        copy(apps = if (enabled) apps + app else apps - app)

    /** Active ou coupe plusieurs applis d'un coup (tous les navigateurs, par exemple). */
    fun withApps(group: Collection<SourceApp>, enabled: Boolean) =
        copy(apps = if (enabled) apps + group else apps - group.toSet())
}
