package io.github.theminionooo.tokenmonitor.ui.live

import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.ProjectUsage
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import io.github.theminionooo.tokenmonitor.ui.SessionActivityState
import io.github.theminionooo.tokenmonitor.ui.groupHomeSessions
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveFlowTest {
    private val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()

    private fun session(id: String, project: String, minutesAgo: Long, client: String = "codex", tokens: Long = 10) = SessionUsage(
        id = id, client = client, projectLabel = project, totalTokens = tokens, costUsd = 0.0, modelNames = emptyList(), messageCount = 1,
        startedAt = "", lastUsedAt = Instant.ofEpochMilli(now - minutesAgo * 60_000).toString(),
    )

    private fun device(id: String, sessions: List<SessionUsage>, projects: Map<String, Long> = emptyMap()) = DeviceUsage(
        id = id, hostname = id, platform = "", osName = "", osVersion = "", updatedAt = "", receivedAt = "", ageMs = 0, stale = false,
        syncUploadIntervalMs = null, historyAvailable = null, history = HubHistory(), trackedClients = emptyList(),
        periods = mapOf("today" to UsagePeriod(totalTokens = sessions.sumOf { it.totalTokens }, sessions = sessions,
            projects = projects.map { (label, tokens) -> ProjectUsage(label, label, tokens, 0.0, 1, emptyMap()) })),
    )

    private fun flow(vararg devices: DeviceUsage) = devices.toList().let { list ->
        val sessions = list.flatMap { it.periods.getValue("today").sessions }
        liveFlow(groupHomeSessions(sessions, sessions), list, now)
    }

    @Test fun `running work leads and its lines are live from device to session`() {
        val flow = flow(
            device("desk", listOf(session("old", "Docs", 90), session("run", "App", 1).copy(startedAt = "2026-12-27T11:50:00Z")), mapOf("App" to 70, "Docs" to 20)),
            device("laptop", listOf(session("two", "App", 2, "claude").copy(startedAt = "2026-12-27T11:20:00Z")), mapOf("App" to 30)),
        )
        assertEquals(listOf("run", "two", "old"), flow.sessions.map { it.row.display.id })
        assertEquals(2, flow.runningCount)
        assertEquals(listOf("app" to 100L, "docs" to 20L), flow.projects.map { it.key to it.tokens })
        assertEquals("App", flow.projects.first().name)
        assertEquals("claude", flow.links.single { it.from == "device:laptop" }.tool)
        assertTrue(flow.links.single { it.from == "device:desk" && it.to == "project:app" }.live)
        assertFalse(flow.links.single { it.from == "device:desk" && it.to == "project:docs" }.live)
        assertEquals(3, flow.links.count { it.to.startsWith("session:") })
    }

    @Test fun `a session two devices report belongs to neither`() {
        val shared = session("same", "App", 1)
        val devices = listOf(device("a", listOf(shared)), device("b", listOf(shared, session("own", "App", 1))))
        assertNull(sessionOwners(devices)["codex:same"])
        assertEquals("b", sessionOwners(devices)["codex:own"])
    }

    @Test fun `each tier stays within a phone's width and counts the rest`() {
        val flow = flow(*Array(5) { d -> device("d$d", List(2) { session("s$d$it", "P$d", d * 20L + it) }) })
        assertEquals(FlowTierSize, flow.devices.size)
        assertEquals(FlowTierSize, flow.sessions.size)
        assertTrue(flow.projects.size <= FlowTierSize)
        assertEquals(5, flow.deviceCount)
        assertEquals(10, flow.sessionCount)
        val shown = (flow.devices.map { "device:${it.device.id}" } + flow.projects.map { "project:${it.key}" } + flow.sessions.map { "session:${it.row.key}" }).toSet()
        assertTrue("Every line joins two shown cards", flow.links.all { it.from in shown && it.to in shown })
    }

    @Test fun `finished sessions keep their places when late usage arrives`() {
        fun shown(before: List<String>, vararg sessions: SessionUsage): LiveFlow {
            val devices = listOf(device("desk", sessions.toList()))
            return liveFlow(groupHomeSessions(sessions.toList(), sessions.toList()), devices, now, before)
        }
        fun LiveFlow.ids() = sessions.map { it.row.display.id }
        val first = shown(emptyList(), session("a", "App", 60), session("b", "App", 90))
        assertEquals(listOf("a", "b"), first.ids())
        val later = shown(first.ended, session("a", "App", 60), session("b", "App", 40))
        assertEquals("The last bill of b must not swap them", listOf("a", "b"), later.ids())
        assertEquals("Opened fresh, the newest leads", listOf("b", "a"), shown(emptyList(), session("a", "App", 60), session("b", "App", 40)).ids())
        val joined = shown(later.ended, session("a", "App", 60), session("b", "App", 40), session("c", "App", 20))
        assertEquals("A newly finished one comes in by time", listOf("c", "a", "b"), joined.ids())
        // Its subagent turns the row into a group without moving it.
        val grouped = shown(later.ended, session("a", "App", 60), session("b", "App", 40), session("help", "App", 35).under("a"))
        assertEquals(listOf("a", "b"), grouped.ids())
    }

    @Test fun `a computer that only helped takes a free place before an unrelated one`() {
        val main = session("main", "App", 50).copy(t3ThreadId = "thread-main")
        val flow = flow(
            device("desk", listOf(main)),
            device("big", emptyList(), mapOf("Other" to 900)), device("bigger", emptyList(), mapOf("Else" to 990)),
            device("helper", listOf(session("far", "App", 45, "claude").copy(t3ThreadId = "thread-far", t3ParentThreadId = "thread-main"))),
        )
        assertEquals(listOf("desk", "helper"), flow.devices.map { it.device.id }.take(2))
    }

    private fun SessionUsage.under(parent: String) = copy(parentSessionId = parent, parentClient = client)

    @Test fun `subagents branch off their session with their tokens and computer`() {
        val main = session("main", "App", 1).copy(t3ThreadId = "thread-main")
        val flow = flow(
            device("desk", listOf(main, session("near", "App", 1, tokens = 30).under("main"), session("done", "App", 45, tokens = 5).under("main"))),
            // Another computer names only the T3 thread that handed the work over.
            device("laptop", listOf(session("far", "App", 2, "claude", tokens = 70).copy(t3ThreadId = "thread-far", t3ParentThreadId = "thread-main"))),
        )
        val shown = flow.sessions.single()
        assertEquals(1, flow.runningCount)
        assertEquals(setOf("near", "far"), shown.helpers.filter { it.live }.map { it.session.id }.toSet())
        assertEquals("Finished ones come last", "done", shown.helpers.last().session.id)
        assertEquals("laptop" to 70L, shown.helpers.single { it.session.id == "far" }.let { it.device to it.tokens })
        assertEquals("The session belongs to the computer it started on", setOf("desk"), shown.devices)
        assertTrue("The helping computer is busy too", flow.devices.single { it.device.id == "laptop" }.live)
        assertTrue(flow.links.single { it.to == "helpers:${shown.row.key}" }.live)
        assertFalse(flow.links.any { it.from == "device:laptop" && it.live })
    }

    @Test fun `only the computer at work is marked, also when its subagents are folded away`() {
        val main = session("main", "App", 45).copy(t3ThreadId = "thread-main")
        fun far(id: String, start: Long) = session(id, "App", 1, "claude").copy(t3ThreadId = "t-$id", t3ParentThreadId = "thread-main", startedAt = Instant.ofEpochMilli(now - start * 60_000).toString())
        val helped = flow(device("desk", listOf(main), mapOf("App" to 9)), device("laptop", listOf(far("one", 5))))
        assertTrue(helped.sessions.single().live)
        assertEquals("The main session itself stopped a while ago", listOf("laptop" to true, "desk" to false), helped.devices.map { it.device.id to it.live })
        assertFalse(helped.links.single { it.from == "device:desk" }.live)
        val many = flow(device("desk", listOf(main) + List(6) { far("near$it", it + 1L) }), device("laptop", List(3) { far("old$it", it + 40L) }))
        assertTrue("Laptop's are folded", many.sessions.single().helpers.none { it.device == "laptop" })
        assertTrue(many.devices.single { it.device.id == "laptop" }.live)
    }

    @Test fun `a waiting subagent is not a finished one`() {
        val asks = session("asks", "App", 2).under("main").copy(waitingForInput = true)
        val shown = flow(device("desk", listOf(session("main", "App", 1), asks, session("done", "App", 60).under("main")))).sessions.single().helpers
        assertEquals(listOf("asks" to SessionActivityState.Waiting, "done" to SessionActivityState.Idle), shown.map { it.session.id to it.state })
    }

    @Test fun `many subagents fold, but never a single one`() {
        fun helpers(running: Int, finished: Int) = flow(device("desk", listOf(session("main", "App", 1)) +
            List(running) { session("r$it", "App", 1).under("main") } + List(finished) { session("f$it", "App", 60).under("main") })).sessions.single().let { it.helpers.size to it.hidden }
        assertEquals(3 to 7, helpers(1, 9))
        assertEquals(4 to 0, helpers(1, 3))
        assertEquals(FlowHelperLimit to 6, helpers(8, 3))
        assertEquals(0 to 0, helpers(0, 0))
    }

    @Test fun `running sessions keep their place while their usage changes`() {
        fun start(minutesAgo: Long) = Instant.ofEpochMilli(now - minutesAgo * 60_000).toString()
        fun order(first: Long, second: Long, extra: List<SessionUsage> = emptyList()) = flow(device("desk", listOf(
            session("early", "App", first, tokens = 900).copy(startedAt = start(50)), session("late", "Docs", second).copy(startedAt = start(20))) + extra)).sessions.map { it.row.display.id }
        assertEquals(listOf("late", "early"), order(1, 3))
        assertEquals(listOf("late", "early"), order(3, 1))
        fun unknown(first: Long, second: Long) = flow(device("desk", listOf(session("a", "App", first), session("b", "Docs", second)))).sessions.map { it.row.display.id }
        assertEquals("Without a start time the order still holds", unknown(1, 3), unknown(3, 1))
        assertEquals("New work goes on top", listOf("new", "late", "early"), order(1, 3, listOf(session("new", "Site", 2).copy(startedAt = start(2)))))
        assertEquals("Stopping gives the place up", listOf("early", "late"), order(1, 40))
    }

    @Test fun `a session without a project still has a card to join`() {
        val flow = flow(device("desk", listOf(session("x", " ", 1))))
        assertEquals("", flow.projects.single().name)
        assertEquals(2, flow.links.size)
    }
}
