package eu.parentalcontrol.core.presentation

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class RelativeTimeTest {
    private fun fmt(at: String) = RelativeTime.format(Instant.parse(at), NOW, PARIS)

    @Test fun recent() {
        assertEquals("à l'instant", fmt("2026-12-10T10:41:30Z"))
        assertEquals("il y a 12 min", fmt("2026-12-10T10:30:00Z"))
        assertEquals("il y a 2 h", fmt("2026-12-10T08:30:00Z"))
    }

    @Test fun olderDays() {
        assertEquals("hier 21:40", fmt("2026-12-09T20:40:00Z"))
        assertEquals("mardi 17:05", fmt("2026-12-08T16:05:00Z"))
        assertEquals("3 déc.", fmt("2026-12-03T09:00:00Z"))
    }

    @Test fun dayOnly() {
        assertEquals("aujourd'hui", RelativeTime.day(Instant.parse("2026-12-10T06:00:00Z"), NOW, PARIS))
        assertEquals("mardi", RelativeTime.day(Instant.parse("2026-12-08T16:05:00Z"), NOW, PARIS))
    }
}
