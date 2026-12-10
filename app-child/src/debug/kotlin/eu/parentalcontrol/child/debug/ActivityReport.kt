package eu.parentalcontrol.child.debug

import eu.parentalcontrol.core.model.ActivityStats
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Texte des compteurs d'activité, à recopier dans le formulaire du test batterie (docs/test-batterie.md). */
internal object ActivityReport {
    private val format = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault())

    fun text(): String = buildString {
        val since = ActivityStats.since
        val hours = Duration.between(since, Instant.now()).toMinutes() / 60.0
        appendLine("Depuis le ${format.format(since)} (${"%.1f".format(hours)} h)")
        ActivityStats.snapshot().forEach { (counter, value) -> appendLine("${counter.labelFr} : $value") }
    }.trimEnd()
}
