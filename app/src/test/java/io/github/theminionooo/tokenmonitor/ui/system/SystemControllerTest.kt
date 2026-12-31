package io.github.theminionooo.tokenmonitor.ui.system

import io.github.theminionooo.tokenmonitor.domain.StorageReading
import io.github.theminionooo.tokenmonitor.domain.SystemAnswer
import io.github.theminionooo.tokenmonitor.domain.SystemHistory
import io.github.theminionooo.tokenmonitor.domain.SystemReading
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemControllerTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val asked = AtomicInteger()
    @Volatile private var answer: SystemAnswer = SystemAnswer.Readings(listOf(reading("desk", 1_000)))
    private val system = SystemController(scope, { asked.incrementAndGet(); answer }, { 5_000 })

    private fun reading(id: String, at: Long, cpu: Double = 10.0) = SystemReading(id, at, cpu, ram = 1.0, total = 2.0)
    private fun until(done: (SystemState) -> Boolean) = runBlocking { withTimeout(5_000) { while (!done(system.state.value)) delay(5) } }

    @After fun stop() = scope.cancel()

    @Test fun `drives are counted in the makers' gigabytes and sort like the other shares`() {
        assertEquals(listOf("994.7 GB", "2000 GB", "0.5 GB"), listOf(994_662_584_320.0, 2e12, 5e8).map(::formatStorage))
        val rows = listOf(reading("full", 1).copy(storage = StorageReading(10.0, 1.0)), reading("empty", 1).copy(storage = StorageReading(10.0, 9.0)), reading("older", 1))
        val state = SystemState(sharing = rows.map { it.deviceId }.toSet(), history = SystemHistory().plus(rows))
        assertEquals(listOf("full", "empty", "older"), systemOrder(state, emptyMap(), SystemMetric.Storage))
    }

    @Test fun `the Hub is asked only while the page shows`() {
        system.refresh()
        system.setVisible(false, "home")
        runBlocking { delay(100) }
        assertEquals(0, asked.get())
        system.setVisible(true, "home")
        until { it.loaded }
        assertEquals(setOf("desk"), system.state.value.sharing)
        system.setPaused(true)
        assertEquals(5_000L, system.state.value.pausedAt)
        val before = asked.get()
        system.refresh()
        runBlocking { delay(100) }
        assertEquals("A paused page stands still", before, asked.get())
        system.setVisible(false, "home")
        assertNull("Leaving ends the pause", system.state.value.pausedAt)
        assertTrue("The history stays for the way back", system.state.value.loaded)
    }

    @Test fun `another Hub starts empty and an unreachable one keeps its last readings`() {
        system.setVisible(true, "home")
        until { it.loaded }
        answer = SystemAnswer.Unreachable
        system.refresh()
        until { it.problem == SystemProblem.Unreachable }
        assertEquals(10.0, system.state.value.history.latest("desk")?.cpu)
        answer = SystemAnswer.NeedsSecret
        system.setVisible(true, "work")
        until { it.problem == SystemProblem.NeedsSecret }
        assertNull(system.state.value.history.latest("desk"))
    }

    @Test fun `the same reading counts once and old ones leave`() {
        fun SystemHistory.at() = byDevice["desk"].orEmpty().map { it.at }
        var history = SystemHistory().plus(listOf(reading("desk", 100_000)))
        history = history.plus(listOf(reading("desk", 101_500)))
        assertEquals("Only its age was measured again", listOf(100_000L), history.at())
        history = history.plus(listOf(reading("desk", 110_000, cpu = 20.0)))
        assertEquals(listOf(100_000L, 110_000L), history.at())
        history = history.plus(listOf(reading("desk", 100_001 + SystemHistory.KEEP_MS)))
        assertEquals(2, history.at().size)
        history = history.plus(listOf(reading("desk", 50_000)))
        assertEquals("The clock was set back", listOf(50_000L), history.at())
    }
}
