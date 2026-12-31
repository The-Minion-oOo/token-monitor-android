package io.github.theminionooo.tokenmonitor.domain

import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecapTest {
    private fun day(date: String, vararg tools: Pair<String, Long>, cost: Double = 1.0) = tools.sumOf { it.second }.let { all ->
        HistoryPoint(date, all, cost, activeTimeMs = 3_600_000, perClient = tools.associate { (id, v) -> id to HistoryAttribution(v, cost * v / all) },
            perModel = tools.associate { (id, v) -> "$id-model" to HistoryAttribution(v, cost * v / all) })
    }
    private fun days(from: String, count: Int, tokens: (Int) -> Long = { 100 }) =
        List(count) { day(LocalDate.parse(from).plusDays(it.toLong()).toString(), "claude" to tokens(it)) }
    private val march = RecapRange(YearMonth.of(2026, 3), 2026, LocalDate.of(2026, 3, 31))

    @Test fun historyKeepsEveryDaysTotals() {
        val history = HubProtocolParser.decodeHistory("""{"daily":[],"monthly":[],"dailyTotals":[{"date":"2024-02-29","tokens":12,"costUsd":0.5,"activeTimeMs":60000}]}""")
        val only = history.dailyTotals.single()
        assertEquals("2024-02-29", only.label)
        assertEquals(12L, only.tokens)
        assertEquals(60_000L, only.activeTimeMs)
    }

    @Test fun olderDaysShareTheirMonthsToolsWithoutLosingTokens() {
        val month = day("2025-01", "claude" to 600L, "codex" to 400L, cost = 10.0)
        val rows = recapSources(listOf(day("2025-01-02", "claude" to 200L, cost = 2.0)),
            listOf(HistoryPoint("2025-01-01", 800, 8.0), HistoryPoint("2025-01-02", 200, 2.0)), listOf(month))
        assertEquals(400.0, rows[0].clients.getValue("claude"), .001)
        assertEquals(400.0, rows[0].clients.getValue("codex"), .001)
        assertEquals(mapOf("claude" to 200.0), rows[1].clients)
    }

    @Test fun aPeriodWithMissingDaysIsNotOffered() {
        val rows = recapSources(days("2026-03-20", 12), emptyList(), emptyList())
        val today = LocalDate.of(2026, 4, 2)
        assertTrue(recapRanges(rows, emptyList(), today).any { it.id == "2026-03" })
        val more = listOf(HistoryPoint("2026-03", 9_000, 1.0))
        assertFalse(recapRanges(rows, more, today).any { it.id == "2026-03" })
    }

    @Test fun invitesFollowTheCalendar() {
        val rows = recapSources(days("2026-01-01", 365), emptyList(), emptyList())
        fun offer(date: String) = LocalDate.parse(date).let { recapOffer(recapRanges(rows, emptyList(), it), rows, it)?.id }
        assertEquals("2026-03", offer("2026-04-03"))
        assertNull(offer("2026-04-08"))
        assertEquals("2026", offer("2026-12-15"))
        assertEquals("2026", offer("2027-01-20"))
        assertNull(offer("2027-02-10"))
    }

    @Test fun findsTheStreakThePeakAndTheChangeOfLead() {
        val rows = (1..31).filter { it != 5 && it != 20 }.map { d ->
            day("2026-03-%02d".format(d), "claude" to if (d <= 7) 500L else 10L, "codex" to if (d == 10) 9_000L else 100L)
        }
        val data = buildRecap(recapSources(rows, emptyList(), emptyList()), march)!!
        assertEquals(29, data.active)
        assertEquals(9, data.peak)
        assertEquals(5..18, data.streak)
        assertEquals("codex", data.tools[0].name)
        val (before, after, step) = data.takeover!!
        assertEquals("claude" to "codex", data.tools[before].name to data.tools[after].name)
        assertEquals(1, step.index)
        assertEquals(RecapType.Sprinter, data.type)
        assertEquals(RecapChapter.Open, data.chapters.first())
        assertEquals(RecapChapter.Share, data.chapters.last())
    }

    @Test fun evenUseShowsNoGrowthNoBurstAndNoFavoriteWeek() {
        val data = buildRecap(recapSources(days("2026-03-01", 31), emptyList(), emptyList()), march)!!
        assertEquals(0, data.topStep)
        assertEquals(0.0, data.growth!!, .001)
        val eleven = buildRecap(recapSources(days("2026-03-01", 11), emptyList(), emptyList()), march)!!
        assertEquals(1 / 11.0, eleven.burst, .001)
        val underWay = RecapRange(YearMonth.of(2026, 3), 2026, LocalDate.of(2026, 3, 8))
        assertEquals(0, buildRecap(recapSources(days("2026-03-01", 8) { if (it == 7) 300 else 100 }, emptyList(), emptyList()), underWay)!!.topStep)
    }

    @Test fun everyNamedToolIsCounted() {
        val rows = (1..5).map { day("2026-03-0$it", "a" to 60L, "b" to 50L, "c" to 40L, "d" to 30L, "e" to 20L, "f" to 10L, "unknown" to 5L) }
        val data = buildRecap(recapSources(rows, emptyList(), emptyList()), march)!!
        assertEquals(4, data.namedTools.size)
        assertEquals(6, data.toolCount)
    }

    @Test fun quietPeriodsDropChaptersThatWouldSayNothing() {
        val data = buildRecap(recapSources(days("2026-03-02", 3), emptyList(), emptyList()), march)!!
        assertFalse(RecapChapter.Tools in data.chapters)
        assertFalse(RecapChapter.Race in data.chapters)
        assertFalse(RecapChapter.Week in data.chapters)
        assertFalse(RecapChapter.Value in data.chapters)
        assertNull(buildRecap(emptyList(), march))
    }

    @Test fun valueCountsOnlyThePartOfAPlanThatFallsInThePeriod() {
        val rows = recapSources(days("2026-03-01", 31), emptyList(), emptyList())
        fun plan(start: String, currency: String = "USD") = Subscription("1", "claude", "Max", 10_000, currency, start, "month", true)
        val whole = recapValue(rows, listOf(plan("2026-01-01")), march) { it }!!
        assertEquals(100 * 31 / (365.25 / 12), whole.paidUsd, .001)
        assertEquals(31.0, whole.usageUsd, .001)
        val late = recapValue(rows, listOf(plan("2026-03-22")), march) { it }!!
        assertEquals(10.0, late.usageUsd, .001)
        assertNull(recapValue(rows, listOf(plan("2026-01-01", "EUR")), march) { it })
        assertNull(recapValue(rows, listOf(plan("2026-01-01")), march) { null })
    }
}
