package eu.parentalcontrol.core.presentation

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Heures lisibles en français : « il y a 12 min », « hier 21:40 », « mardi 17:05 », « 3 déc. ». */
object RelativeTime {
    private val hourMinute = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)

    fun format(at: Instant, now: Instant, zone: ZoneId): String {
        val elapsed = Duration.between(at, now)
        val atLocal = at.atZone(zone)
        val days = ChronoUnit.DAYS.between(atLocal.toLocalDate(), now.atZone(zone).toLocalDate())
        return when {
            elapsed.toMinutes() < 1 -> "à l'instant"
            elapsed.toMinutes() < 60 -> "il y a ${elapsed.toMinutes()} min"
            days == 0L -> "il y a ${elapsed.toHours()} h"
            days == 1L -> "hier ${hourMinute.format(atLocal)}"
            days in 2..6 -> atLocal.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRENCH) + " " + hourMinute.format(atLocal)
            else -> dayMonth.format(atLocal)
        }
    }

    /** Version courte, pour l'enfant : « aujourd'hui », « hier », « mardi », « 3 déc. ». */
    fun day(at: Instant, now: Instant, zone: ZoneId): String {
        val atLocal = at.atZone(zone)
        return when (ChronoUnit.DAYS.between(atLocal.toLocalDate(), now.atZone(zone).toLocalDate())) {
            0L -> "aujourd'hui"
            1L -> "hier"
            in 2..6 -> atLocal.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRENCH)
            else -> dayMonth.format(atLocal)
        }
    }
}
