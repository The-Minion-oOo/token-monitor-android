package io.github.theminionooo.tokenmonitor.ui.live

import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.ProjectUsage
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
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
            device("desk", listOf(session("old", "Docs", 90), session("run", "App", 1)), mapOf("App" to 70, "Docs" to 20)),
            device("laptop", listOf(session("two", "App", 2, "claude")), mapOf("App" to 30)),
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

    @Test fun `a session without a project still has a card to join`() {
        val flow = flow(device("desk", listOf(session("x", " ", 1))))
        assertEquals("", flow.projects.single().name)
        assertEquals(2, flow.links.size)
    }
}
