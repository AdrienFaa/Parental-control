package eu.parentalcontrol.core.model

/** Gravité à partir de laquelle le parent est prévenu (Réglages > Sensibilité). */
enum class Sensitivity(val minSeverity: Severity) {
    /** « Graves seulement ». */
    CRITICAL_ONLY(Severity.CRITICAL),

    /** « Graves et à surveiller » (par défaut, = seuil du MVP). */
    CRITICAL_AND_WATCH(Severity.HIGH),
}

/** Façon d'être prévenu des alertes « À surveiller ». Les alertes graves sont toujours immédiates. */
enum class NotificationMode { IMMEDIATE, EVENING_DIGEST }

/**
 * Réglages d'un enfant, choisis par le parent. Propres à chaque enfant.
 * L'enfant voit dans son appli les sujets et les applis surveillés (transparence).
 */
data class MonitoringSettings(
    val categories: Set<AlertCategory> = AlertCategory.entries.toSet(),
    val apps: Set<SourceApp> = SourceApp.monitored.toSet(),
    val sensitivity: Sensitivity = Sensitivity.CRITICAL_AND_WATCH,
    val notificationMode: NotificationMode = NotificationMode.IMMEDIATE,
    /** « Pas de bruit la nuit » : de 22 h à 7 h, sauf alerte grave. */
    val quietNights: Boolean = true,
    /** Notification quand l'enfant répond à une demande du chat. */
    val childReplyNotifications: Boolean = true,
) {
    /** true si cette alerte doit être montrée au parent avec ces réglages. */
    fun accepts(alert: Alert): Boolean =
        alert.category in categories && (alert.source in apps || !alert.source.isMonitored) && alert.severity >= sensitivity.minSeverity

    fun withCategory(category: AlertCategory, enabled: Boolean) =
        copy(categories = if (enabled) categories + category else categories - category)

    fun withApp(app: SourceApp, enabled: Boolean) =
        copy(apps = if (enabled) apps + app else apps - app)

    /** Active ou coupe plusieurs applis d'un coup (tous les navigateurs, par exemple). */
    fun withApps(group: Collection<SourceApp>, enabled: Boolean) =
        copy(apps = if (enabled) apps + group else apps - group.toSet())
}
