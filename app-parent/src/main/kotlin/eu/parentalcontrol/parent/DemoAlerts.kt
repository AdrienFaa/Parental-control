package eu.parentalcontrol.parent

import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant

/** Données de démonstration, en attendant la réception réelle des alertes (core:sync). */
internal object DemoAlerts {
    val all = listOf(
        Alert("demo-1", "demo-child", AlertCategory.HARASSMENT, Severity.CRITICAL, SourceApp.INSTAGRAM, Instant.parse("2026-12-10T08:12:00Z"), evidenceAvailable = true),
        Alert("demo-2", "demo-child", AlertCategory.DRUGS_ALCOHOL, Severity.HIGH, SourceApp.SNAPCHAT, Instant.parse("2026-12-09T19:40:00Z"), evidenceAvailable = true),
        Alert("demo-3", "demo-child", AlertCategory.VIOLENCE_THREATS, Severity.HIGH, SourceApp.TIKTOK, Instant.parse("2026-11-02T16:05:00Z"), evidenceAvailable = false),
    )
}
