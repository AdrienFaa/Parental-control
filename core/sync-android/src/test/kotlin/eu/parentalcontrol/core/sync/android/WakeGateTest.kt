package eu.parentalcontrol.core.sync.android

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WakeGateTest {
    /** Un tour de boucle comme SyncLoop : attente, synchro, fin. Renvoie le nombre de tours faits. */
    private fun kotlinx.coroutines.test.TestScope.loop(gate: WakeGate, turns: MutableList<Int>) = launch {
        while (true) {
            gate.awaitTurn()
            turns += gate.waitSeconds(25)
            gate.stepDone()
            kotlinx.coroutines.yield()
            if (turns.size > 50) break
        }
    }

    @Test
    fun `sans notifications Google, la boucle attend en direct sans pause`() = runTest {
        val gate = WakeGate()
        assertEquals(25, gate.waitSeconds(25))
        gate.awaitTurn()
        gate.awaitTurn() // ne suspend pas
        assertFalse(gate.isPushReady)
    }

    @Test
    fun `en arrière-plan avec FCM, la boucle dort jusqu'au signal`() = runTest {
        val gate = WakeGate(maxPauseMs = 60_000)
        gate.setPushReady(true)
        val turns = mutableListOf<Int>()
        val job = loop(gate, turns)
        runCurrent()
        assertEquals("premier tour au démarrage, sans attente en direct", listOf(0), turns)

        advanceTimeBy(30_000)
        assertEquals(1, turns.size)

        val synced = async { gate.wakeAndAwaitSync(5_000) }
        runCurrent()
        assertTrue("le signal déclenche une relève", synced.await())
        assertEquals(2, turns.size)
        job.cancel()
    }

    @Test
    fun `le filet de sécurité relève quand même au bout de la pause maximale`() = runTest {
        val gate = WakeGate(maxPauseMs = 60_000)
        gate.setPushReady(true)
        val turns = mutableListOf<Int>()
        val job = loop(gate, turns)
        runCurrent()
        advanceTimeBy(60_001)
        runCurrent()
        assertEquals(2, turns.size)
        job.cancel()
    }

    @Test
    fun `au premier plan, retour à l'attente en direct`() = runTest {
        val gate = WakeGate(maxPauseMs = 60_000)
        gate.setPushReady(true)
        val turns = mutableListOf<Int>()
        val job = loop(gate, turns)
        runCurrent()
        gate.setForeground(true)
        runCurrent()
        assertEquals(25, turns.last())
        job.cancel()
    }

    @Test
    fun `après un tour raté, pas de sommeil`() = runTest {
        val gate = WakeGate(maxPauseMs = 60_000)
        gate.setPushReady(true)
        gate.awaitTurn()
        gate.stepDone()
        gate.wake()
        gate.awaitTurn() // tour lancé par le signal, puis échec réseau : pas de stepDone
        val next = async { gate.awaitTurn() }
        runCurrent()
        assertTrue("SyncLoop gère lui-même le délai de reprise", next.isCompleted)
    }

    @Test
    fun `le service FCM abandonne l'attente si la synchro n'aboutit pas`() = runTest {
        val gate = WakeGate()
        gate.setPushReady(true)
        assertFalse(gate.wakeAndAwaitSync(1_000))
    }
}
