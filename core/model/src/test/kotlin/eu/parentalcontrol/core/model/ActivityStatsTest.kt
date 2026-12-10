package eu.parentalcontrol.core.model

import eu.parentalcontrol.core.model.ActivityStats.Counter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ActivityStatsTest {

    @Test
    fun `compte puis remet a zero`() {
        ActivityStats.reset()
        ActivityStats.increment(Counter.EVENTS)
        ActivityStats.increment(Counter.EVENTS)
        ActivityStats.increment(Counter.ANALYSIS_MS, 12)
        assertEquals(2, ActivityStats[Counter.EVENTS])
        assertEquals(12, ActivityStats[Counter.ANALYSIS_MS])
        ActivityStats.reset()
        assertTrue(ActivityStats.snapshot().values.all { it == 0L })
    }
}
