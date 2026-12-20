package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.FixedRangeTotals
import io.github.theminionooo.tokenmonitor.domain.fixedRangePublications
import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.HubStats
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

    @Test fun `rolling ranges keep today's tool models and Ollama subset without adding today's total twice`() {
        val date = LocalDate.parse("2026-03-11")
        val yesterday = HistoryPoint(
            date.minusDays(1).toString(), 80, 1.0,
            perClient = mapOf("codex" to HistoryAttribution(80, 1.0)),
            perModel = mapOf("old-model" to HistoryAttribution(80, 1.0)),
        )
        val savedToday = HistoryPoint(date.toString(), 95, 1.0)
        val snapshot = HubSnapshot(
            stats = HubStats(
                updatedAt = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toString(),
                periods = mapOf("today" to UsagePeriod(
                    totalTokens = 120, costUsd = 1.25, clients = mapOf("codex" to 120L),
                    clientModels = mapOf("codex" to mapOf("local-model" to 45L, "cloud-model" to 75L)),
                    clientModelCosts = mapOf("codex" to mapOf("cloud-model" to 1.25)),
                    clientModelUnpricedTokens = mapOf("codex" to mapOf("local-model" to 5L)),
                    codexOllamaTokens = 45, codexOllamaModels = mapOf("local-model" to 45L),
                )),
            ),
            history = HubHistory(daily = listOf(yesterday, savedToday)),
        )
        for (range in listOf(DashboardPeriod.Week, DashboardPeriod.Last7, DashboardPeriod.Last30)) {
            val usage = range.rollingUsage(range.historyInput(snapshot), date)
            assertEquals(200L, usage.totalTokens)
            assertEquals(200L, usage.clients.getValue("codex"))
            assertEquals(45L, usage.codexOllamaTokens)
            assertEquals(mapOf("local-model" to 45L), usage.codexOllamaModels)
            assertEquals(75L, usage.clientModels.getValue("codex").getValue("cloud-model"))
            assertEquals(1.25, usage.clientModelCosts.getValue("codex").getValue("cloud-model"), 0.0)
            assertEquals(5L, usage.clientModelUnpricedTokens.getValue("codex").getValue("local-model"))
        }
        val previous = DashboardPeriod.Yesterday
        val usage = previous.rollingUsage(previous.historyInput(snapshot), date)
        assertEquals(80L, usage.totalTokens)
        assertEquals(mapOf("old-model" to 80L), usage.models)
        assertTrue(usage.clientModels.isEmpty())
        assertEquals(0L, usage.codexOllamaTokens)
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

    @Test fun `a current exact publication replaces only the matching device and dates`() {
        val date = LocalDate.parse("2026-03-11")
        val previous = date.minusDays(1)
        val archived = HistoryPoint(previous.toString(), 80, 1.0,
            perClient = mapOf("codex" to HistoryAttribution(80, 1.0)),
            perModel = mapOf("local" to HistoryAttribution(80, 1.0)))
        val other = HistoryPoint(previous.toString(), 20, 0.5,
            perClient = mapOf("claude" to HistoryAttribution(20, 0.5)),
            perModel = mapOf("other" to HistoryAttribution(20, 0.5)))
        val observed = "2026-03-11T12:00:00Z"
        val stats = HubProtocolParser.decodeStats("""
            {"fixedRangeRevisions":{"a":"current","b":false},"devices":[
              {"deviceId":"a","updatedAt":"$observed"},{"deviceId":"b","updatedAt":"$observed"}
            ]}
        """.trimIndent()).let { it.copy(devices = listOf(
            it.devices[0].copy(history = HubHistory(daily = listOf(archived))),
            it.devices[1].copy(history = HubHistory(daily = listOf(other))),
        )) }
        val snapshot = HubSnapshot(stats = stats, history = HubHistory(daily = listOf(
            archived.copy(tokens = 100, costUsd = 1.5, perClient = archived.perClient + other.perClient,
                perModel = archived.perModel + other.perModel),
        )))
        val publication = stats.fixedRangePublications().single()
        val raw = """
            {"revision":"current","observedAt":"$observed","ranges":{"yesterday":{
              "start":"$previous","end":"$previous","totals":{"totalTokens":90,"clients":{"codex":90},
              "models":{"local":90},"clientModels":{"codex":{"local":90}},
              "codexOllamaTokens":45,"codexOllamaModels":{"local":45}}
            }}}
        """.trimIndent()
        val exact = HubProtocolParser.decodeFixedRangeIndex(raw, publication)
        assertTrue(HubProtocolParser.decodeFixedRangeIndex(raw, publication.copy(revision = "old")).isEmpty())
        assertTrue(HubProtocolParser.decodeFixedRangeIndex(raw, publication.copy(observedAt = "old")).isEmpty())
        val period = DashboardPeriod.Yesterday
        val history = period.rollingUsage(period.historyInput(snapshot), date)
        val result = period.withFixedRangeAttribution(snapshot, history, date, mapOf(publication to exact))
        assertEquals(110L, result.totalTokens)
        assertEquals(90L, result.clients.getValue("codex"))
        assertEquals(20L, result.clients.getValue("claude"))
        assertEquals(mapOf("local" to 45L), result.codexOllamaModels)
        assertEquals(history, period.withFixedRangeAttribution(snapshot, history, date, emptyMap()))
        assertEquals(history, period.withFixedRangeAttribution(snapshot, history, date, mapOf(
            publication to listOf(exact.single().copy(start = date, end = date)),
        )))
        val incomplete = snapshot.copy(stats = stats.copy(devices = stats.devices.take(1)))
        assertEquals(history, period.withFixedRangeAttribution(incomplete, history, date, mapOf(publication to exact)))

        val rolling = DashboardPeriod.Last7
        val rollingHistory = rolling.rollingUsage(rolling.historyInput(snapshot), date)
        val days = (0L..6L).map { offset ->
            val day = date.minusDays(offset)
            val totals = if (day == previous) exact.single().usage else UsagePeriod()
            FixedRangeTotals(day.toString(), day, day, totals)
        }
        assertEquals(rollingHistory, rolling.withFixedRangeAttribution(snapshot, rollingHistory, date, mapOf(publication to days.dropLast(1))))
        val full = rolling.withFixedRangeAttribution(snapshot, rollingHistory, date, mapOf(publication to days))
        assertEquals(110L, full.totalTokens)
        assertEquals(mapOf("local" to 45L), full.codexOllamaModels)
    }

}
