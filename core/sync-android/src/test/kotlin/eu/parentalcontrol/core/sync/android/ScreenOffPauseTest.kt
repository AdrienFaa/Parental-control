package eu.parentalcontrol.core.sync.android

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScreenOffPauseTest {

    @Test
    fun `ecran allume, aucune attente`() = runBlocking {
        val pause = ScreenOffPause(MutableStateFlow(true), maxPauseMs = 60_000)
        withTimeout(1_000) { pause.await() }
    }

    @Test
    fun `ecran eteint, attente jusqu'au rallumage`() = runBlocking {
        val screen = MutableStateFlow(false)
        val pause = ScreenOffPause(screen, maxPauseMs = 60_000)
        val waiting = async(Dispatchers.Default) { pause.await() }
        delay(100)
        assertFalse(waiting.isCompleted)
        screen.value = true
        withTimeout(1_000) { waiting.await() }
    }

    @Test
    fun `ecran eteint, la synchro repart quand meme apres la pause maximale`() = runBlocking {
        val pause = ScreenOffPause(MutableStateFlow(false), maxPauseMs = 50)
        withTimeout(1_000) { pause.await() }
    }

    @Test
    fun `la boucle de synchro s'arrete ecran eteint`() = runBlocking {
        val screen = MutableStateFlow(true)
        val steps = AtomicInteger()
        val scope = CoroutineScope(SupervisorJob())
        val loop = SyncLoop(beforeStep = ScreenOffPause(screen, maxPauseMs = 60_000)::await) {
            steps.incrementAndGet()
            delay(20) // simule l'attente du serveur
            true
        }
        loop.start(scope)
        delay(150)
        assertTrue(steps.get() > 1)
        screen.value = false
        delay(50)
        val whenOff = steps.get()
        delay(200)
        assertEquals(whenOff, steps.get())
        screen.value = true
        delay(100)
        assertTrue(steps.get() > whenOff)
        loop.stop()
        scope.cancel()
    }
}
