package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.data.HubMoveProblem
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HubMoveControllerTest {
    /** Stands in for the main thread, which the app uses for every call. */
    private val main = newSingleThreadContext("hub move test")
    private val scope = CoroutineScope(SupervisorJob() + main)
    private val searches = AtomicInteger()
    private val time = AtomicLong(1_000)
    private val used = mutableListOf<String>()
    @Volatile private var home = listOf(OLD)
    @Volatile private var answers = listOf(NEW)
    @Volatile private var result: suspend () -> HubMoveProblem? = { null }
    @Volatile private var proven: String? = null
    private var checked = 0
    private val moves = HubMoveController(scope, { home }, { searches.incrementAndGet(); answers }, { found -> proven?.takeIf { it in found } }, { used += it; result() }, { checked++ }, time::get)

    private fun update(visible: Boolean = true, lost: Boolean = true, live: Boolean = false, hub: String = "a") = act { update(hub, visible, lost, live) }
    private fun act(block: HubMoveController.() -> Unit) = runBlocking { withContext(main) { moves.block() } }
    private fun until(done: (HubMove) -> Boolean) = runBlocking { withTimeout(5_000) { while (!done(moves.state.value)) delay(5) } }
    private fun settle() = runBlocking { delay(150) }

    @After fun stop() { scope.cancel(); main.close() }

    @Test fun `it searches only for a lost Hub while the dashboard is open`() {
        update(lost = false)
        update(visible = false)
        settle()
        assertEquals(0, searches.get())
        update()
        until { it.found == listOf(NEW) }
        settle()
        assertEquals("One search, not one after the other", 1, searches.get())
        assertTrue("Nothing is used before the tap", used.isEmpty())
    }

    @Test fun `it stays quiet on a network that was not approved`() {
        home = emptyList()
        update()
        settle()
        assertEquals(0, searches.get())
        assertFalse(moves.state.value.shown)
    }

    @Test fun `it looks every minute at first and every ten minutes later`() {
        answers = emptyList()
        update()
        settle()
        assertEquals(1, searches.get())
        fun again(after: Long) {
            update(lost = false)
            time.addAndGet(after)
            update()
            settle()
        }
        again(HubMoveController.SEARCH_OFTEN_MS - 1_000)
        assertEquals("Not before the minute is over", 1, searches.get())
        again(1_000)
        assertEquals(2, searches.get())
        again(HubMoveController.SEARCH_OFTEN_FOR_MS - HubMoveController.SEARCH_OFTEN_MS)
        assertEquals("Five minutes after the first search it slows down", 2, searches.get())
        again(HubMoveController.SEARCH_EVERY_MS)
        assertEquals(3, searches.get())
        again(HubMoveController.SEARCH_OFTEN_MS)
        assertEquals("And it stays slow", 3, searches.get())
    }

    @Test fun `opening the app much later looks often again`() {
        answers = emptyList()
        update()
        settle()
        update(visible = false)
        time.addAndGet(HubMoveController.SEARCH_EVERY_MS)
        update()
        settle()
        assertEquals(2, searches.get())
        update(lost = false)
        time.addAndGet(HubMoveController.SEARCH_OFTEN_MS)
        update()
        settle()
        assertEquals(3, searches.get())
    }

    @Test fun `a Hub on another port is marked and makes way for the real one`() {
        val desktop = "http://192.168.1.23:17324"
        home = listOf("http://192.168.1.2:17324")
        update()
        until { it.shown }
        assertEquals(HubMove(found = listOf(NEW), otherPort = true), moves.state.value)
        assertTrue("Nothing is used before the tap", used.isEmpty())
        answers = listOf(desktop)
        proven = desktop
        update(lost = false)
        time.addAndGet(HubMoveController.SEARCH_OFTEN_MS)
        update()
        until { it.moved == desktop }
        assertEquals(listOf(desktop), used)
    }

    @Test fun `a refused Hub on another port does not stop the search`() {
        val desktop = "http://192.168.1.23:17324"
        home = listOf("http://192.168.1.2:17324")
        result = { HubMoveProblem("refused", retry = false) }
        update()
        until { it.shown }
        act { use(NEW) }
        until { it.problem == "refused" }
        answers = listOf(desktop)
        update(lost = false)
        time.addAndGet(HubMoveController.SEARCH_OFTEN_MS)
        update()
        until { it.found == listOf(desktop) }
        assertFalse(moves.state.value.otherPort)
    }

    @Test fun `closing the app for a moment does not bring the next search forward`() {
        answers = emptyList()
        update()
        settle()
        update(visible = false)
        time.addAndGet(HubMoveController.SEARCH_OFTEN_MS - 1_000)
        update()
        settle()
        assertEquals(1, searches.get())
        update(visible = false)
        time.addAndGet(1_000)
        update()
        settle()
        assertEquals(2, searches.get())
    }

    @Test fun `a used address ends the question and work goes on`() {
        update()
        until { it.shown }
        act { use("http://192.168.1.99:17321") }
        assertTrue("Only an address that was found can be used", used.isEmpty())
        act { use(NEW) }
        until { !it.shown }
        settle()
        assertEquals(listOf(NEW), used)
        assertEquals(1, checked)
    }

    @Test fun `a Hub that refused is not offered again but one that did not answer is`() {
        answers = listOf(NEW, OTHER)
        result = { HubMoveProblem("refused", retry = false) }
        update()
        until { it.found.size == 2 }
        act { use(NEW) }
        until { it.problem == "refused" }
        assertEquals(listOf(OTHER), moves.state.value.found)
        result = { HubMoveProblem("no answer", retry = true) }
        act { use(OTHER) }
        until { it.problem == "no answer" }
        assertEquals(listOf(OTHER), moves.state.value.found)
    }

    @Test fun `declining hides an address until the app is opened again`() {
        update()
        until { it.shown }
        act { dismiss() }
        assertFalse(moves.state.value.shown)
        time.addAndGet(HubMoveController.SEARCH_EVERY_MS)
        update(lost = false)
        update()
        settle()
        assertEquals(2, searches.get())
        assertFalse(moves.state.value.shown)
        update(visible = false)
        time.addAndGet(HubMoveController.SEARCH_EVERY_MS)
        update()
        until { it.found == listOf(NEW) }
    }

    @Test fun `the question survives a short pause and goes when the Hub is back or another one is chosen`() {
        update()
        until { it.shown }
        update(visible = false, lost = false)
        update(lost = false)
        assertTrue(moves.state.value.shown)
        update(lost = false, live = true)
        assertFalse(moves.state.value.shown)
        update()
        until { it.shown }
        update(hub = "b", lost = false)
        assertFalse(moves.state.value.shown)
    }

    @Test fun `a Hub that proves itself is used without a question`() {
        answers = listOf(OTHER, NEW)
        proven = NEW
        update()
        until { it.moved == NEW }
        assertEquals(listOf(NEW), used)
        assertEquals(HubMove(moved = NEW), moves.state.value)
        update(lost = false, live = true)
        assertEquals("The news stays until it is closed", HubMove(moved = NEW), moves.state.value)
        act { dismiss() }
        assertFalse(moves.state.value.shown)
    }

    @Test fun `the question comes back when a proven Hub could not be read`() {
        proven = NEW
        result = { HubMoveProblem("no answer", retry = true) }
        update()
        until { it.found.isNotEmpty() && it.checking == null }
        assertEquals(HubMove(found = listOf(NEW)), moves.state.value)
        settle()
        assertEquals("It is not tried over and over", 1, used.size)
    }

    @Test fun `a running check is left alone`() {
        val answer = CompletableDeferred<HubMoveProblem?>()
        result = { answer.await() }
        update()
        until { it.shown }
        act { use(NEW) }
        until { it.checking == NEW }
        update(lost = false)
        act { dismiss(); use(NEW) }
        settle()
        assertEquals(NEW, moves.state.value.checking)
        assertEquals(1, used.size)
        answer.complete(null)
        until { !it.shown }
    }

    @Test fun `an address is shown without what every Hub has in common`() {
        assertEquals("192.168.1.23", shortHubAddress("http://192.168.1.23:17321"))
        assertEquals("192.168.1.23:18915", shortHubAddress("http://192.168.1.23:18915"))
        assertEquals("192.168.1.23:17321", shortHubAddress("http://192.168.1.23:17321", withPort = true))
    }

    private companion object {
        const val OLD = "http://192.168.1.2:17321"
        const val NEW = "http://192.168.1.23:17321"
        const val OTHER = "http://192.168.1.40:17321"
    }
}
