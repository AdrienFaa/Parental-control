package eu.parentalcontrol.child.capture

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CaptureThrottleTest {

    @Test
    fun `un evenement isole est lu apres le temps de calme`() {
        val throttle = CaptureThrottle(quietMs = 700, maxWaitMs = 2_000)
        assertEquals(700, throttle.onEvent(10_000))
        assertTrue(throttle.hasPending)
    }

    @Test
    fun `des evenements rapproches repoussent la lecture`() {
        val throttle = CaptureThrottle(quietMs = 700, maxWaitMs = 2_000)
        throttle.onEvent(0)
        assertEquals(700, throttle.onEvent(300))
        assertEquals(700, throttle.onEvent(600))
    }

    @Test
    fun `un defilement continu est lu au plus tard apres l'attente maximale`() {
        val throttle = CaptureThrottle(quietMs = 700, maxWaitMs = 2_000)
        throttle.onEvent(0)
        assertEquals(500, throttle.onEvent(1_500))
        assertEquals(0, throttle.onEvent(2_400))
    }

    @Test
    fun `apres une lecture un nouveau groupe commence`() {
        val throttle = CaptureThrottle(quietMs = 700, maxWaitMs = 2_000)
        throttle.onEvent(0)
        throttle.reset()
        assertFalse(throttle.hasPending)
        assertEquals(700, throttle.onEvent(5_000))
    }
}
