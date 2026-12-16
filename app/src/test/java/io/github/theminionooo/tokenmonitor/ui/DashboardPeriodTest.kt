package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.UsageHistoryInput
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardPeriodTest {
    @Test fun `yesterday advances at local midnight across short and long DST days`() {
        val zone = ZoneId.of("America/Chicago")
        val input = UsageHistoryInput(
            saved = listOf(
                HistoryPoint("2026-03-07", 70, 0.0),
                HistoryPoint("2026-03-09", 90, 0.0),
                HistoryPoint("2026-10-31", 310, 0.0),
                HistoryPoint("2026-11-01", 110, 0.0),
                HistoryPoint("2026-11-02", 200, 0.0),
            ),
            preview = listOf(
                HistoryPoint("2026-03-08", 80, 1.25, unpricedTokens = 10,
                    perClient = mapOf("codex" to HistoryAttribution(80, 1.25, unpricedTokens = 10)),
                    perModel = mapOf("gpt-example" to HistoryAttribution(80, 1.25, unpricedTokens = 10))),
            ),
            sourceDate = null, live = null,
        )
        fun usageAt(instant: String) = DashboardPeriod.Yesterday.rollingUsage(
            input,
            LocalDate.now(Clock.fixed(Instant.parse(instant), zone)),
        )

        assertEquals(70L, usageAt("2026-03-09T04:59:59Z").totalTokens)
        val spring = usageAt("2026-03-09T05:00:00Z")
        assertEquals(80L, spring.totalTokens)
        assertEquals(1.25, spring.costUsd, 0.0)
        assertEquals(10L, spring.unpricedTokens)
        assertEquals(mapOf("codex" to 80L), spring.clients)
        assertEquals(mapOf("codex" to 1.25), spring.clientCosts)
        assertEquals(mapOf("gpt-example" to 80L), spring.models)
        assertEquals(mapOf("gpt-example" to 1.25), spring.modelCosts)
        assertTrue(spring.sessions.isEmpty())
        assertTrue(spring.projects.isEmpty())

        assertEquals(310L, usageAt("2026-11-02T05:59:59Z").totalTokens)
        assertEquals(110L, usageAt("2026-11-02T06:00:00Z").totalTokens)
    }

    @Test fun `missing yesterday leaves an empty period even when nearby dates have usage`() {
        val date = LocalDate.parse("2026-03-09")
        val input = UsageHistoryInput(
            saved = listOf(HistoryPoint("2026-03-07", 70, 1.0)),
            preview = emptyList(),
            sourceDate = date,
            live = HistoryPoint("", 90, 1.0),
        )

        assertEquals(UsagePeriod(), DashboardPeriod.Yesterday.rollingUsage(input, date))
        val stale = input.copy(sourceDate = date.minusDays(1))
        assertEquals(UsagePeriod(), DashboardPeriod.Yesterday.rollingUsage(stale, date))
        val recorded = stale.copy(preview = listOf(HistoryPoint("2026-03-08", 80, 1.25)))
        assertEquals(80L, DashboardPeriod.Yesterday.rollingUsage(recorded, date).totalTokens)
    }

    @Test fun `device yesterday uses only the previous daily bucket`() {
        val date = LocalDate.parse("2026-03-09")
        val device = DeviceUsage(
            id = "device", hostname = "Example", platform = "", osName = "", osVersion = "",
            updatedAt = "2026-03-08T12:00:00Z",
            receivedAt = "", ageMs = null, stale = true, syncUploadIntervalMs = null,
            historyAvailable = true, trackedClients = emptyList(),
            periods = mapOf("today" to UsagePeriod(totalTokens = 17)),
            history = HubHistory(daily = listOf(
                HistoryPoint("2026-03-07", 70, 0.0),
                HistoryPoint("2026-03-08", 80, 1.25),
                HistoryPoint("2026-03-09", 90, 0.0),
            )),
        )

        assertEquals(80L, DashboardPeriod.Yesterday.usage(device, date).totalTokens)
    }
}
