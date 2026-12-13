package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.AgeRange
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.ChildProfile
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant
import java.time.ZoneId

internal val PARIS: ZoneId = ZoneId.of("Europe/Paris")

/** Jeudi 10 décembre 2026, 11:42 à Paris. */
internal val NOW: Instant = Instant.parse("2026-12-10T10:42:00Z")

internal val THEO = ChildProfile("theo", "Théo", AgeRange.AGE_14_15)
internal val LEA = ChildProfile("lea", "Léa", AgeRange.AGE_11_13)

internal fun alert(
    id: String,
    child: String = THEO.id,
    category: AlertCategory = AlertCategory.HARASSMENT,
    severity: Severity = Severity.CRITICAL,
    source: SourceApp = SourceApp.INSTAGRAM,
    at: Instant = NOW.minusSeconds(600),
    direction: Direction = Direction.UNKNOWN,
) = Alert(id, child, category, severity, source, at, evidenceAvailable = true, direction = direction)
