package eu.parentalcontrol.parent

import eu.parentalcontrol.parent.ui.motion.DropWave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DropWaveTest {
    private fun alpha(argb: Int) = (argb ushr 24) and 0xFF
    private fun rgb(argb: Int) = argb and 0xFFFFFF
    private fun lightness(argb: Int) = ((argb shr 16) and 0xFF) + ((argb shr 8) and 0xFF) + (argb and 0xFF)

    @Test fun startsTurquoiseAndOpaque() {
        val c = DropWave.argbAt(0f)
        assertEquals(0x11E5D5, rgb(c))
        assertEquals(255, alpha(c))
    }

    @Test fun endsAlmostWhiteAndInvisible() {
        val c = DropWave.argbAt(1f)
        assertEquals(0xF6FEFD, rgb(c))
        assertEquals(0, alpha(c))
    }

    @Test fun getsLighterAllTheWay() {
        val steps = (0..100).map { DropWave.argbAt(it / 100f) }
        steps.zipWithNext().forEach { (a, b) -> assertTrue(lightness(b) >= lightness(a)) }
    }

    @Test fun eightShades() = assertEquals(8, DropWave.Shades.size)

    @Test fun dropsAreBornOneAfterTheOther() {
        val frames = DropWave.frames(DropWave.Welcome, 1_000)
        assertEquals(3, frames.size)
        assertTrue(frames[0]!!.scale > 0f)
        assertNull(frames[1])
        assertNull(frames[2])
    }

    @Test fun welcomeLoopsForever() {
        val late = DropWave.frames(DropWave.Welcome, 10 * 60_000L + 100)
        assertTrue(late.all { it != null })
    }

    @Test fun unreadDotStopsAfterThreeDrops() {
        val r = DropWave.UnreadDot
        val after = r.delaysMs.max() + 3 * r.durationMs + 1
        assertTrue(DropWave.frames(r, after).all { it == null })
        assertTrue(DropWave.frames(r, r.delaysMs.first() + 2 * r.durationMs + 10).first() != null)
    }

    @Test fun endTimes() {
        assertEquals(2_900L + 3 * 4_800L, DropWave.UnreadDot.endMs)
        assertEquals(Long.MAX_VALUE, DropWave.Welcome.endMs)
        assertTrue(DropWave.frames(DropWave.UnreadDot, DropWave.UnreadDot.endMs).all { it == null })
    }
}
