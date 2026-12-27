package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.domain.ToolHealth
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopExtrasTest {
    @Test fun `local units follow the desktop's rounding`() {
        val units = localTokenUnits(Locale.JAPAN)!!
        assertEquals("9,999", formatLocalTokens(9_999, units))
        assertEquals("1万", formatLocalTokens(10_000, units))
        assertEquals("1.23万", formatLocalTokens(12_345, units))
        assertEquals("347.5万", formatLocalTokens(3_474_544, units))
        assertEquals("1億", formatLocalTokens(99_999_999, units))
        assertEquals("30.6億", formatLocalTokens(3_063_000_000, units))
        assertEquals("2.12兆", formatLocalTokens(2_121_854_420_980, units))
        assertEquals("100000兆", formatLocalTokens(100_000_000_000_000_000, units))
    }

    @Test fun `each language has its own units and others keep thousands`() {
        assertEquals(listOf("만", "억", "조"), localTokenUnits(Locale.KOREA))
        assertEquals("万亿", localTokenUnits(Locale.SIMPLIFIED_CHINESE)!!.last())
        assertEquals("萬", localTokenUnits(Locale.TRADITIONAL_CHINESE)!!.first())
        assertEquals("萬", localTokenUnits(Locale.forLanguageTag("zh-Hant"))!!.first())
        assertNull(localTokenUnits(Locale.US))
    }

    @Test fun `tool health keeps the desktop's verdict and first reason`() {
        val health = HubProtocolParser.decodeDevices("""{"devices":[{"deviceId":"d","clientHealth":{"version":1,"clients":{
            "codex":{"overall":"healthy"},"cursor":{"overall":"attention","diagnostics":[{"code":"sync-timeout"},{"code":"x"}],"collection":{"lastSuccessAt":"2026-12-27T10:00:00Z"}},
            "amp":{"overall":"unavailable"},"new":{"overall":"later-state"},"odd":5}}},{"deviceId":"old"}]}""")
        assertEquals(ToolHealth(ToolHealth.State.Attention, "sync-timeout", "2026-12-27T10:00:00Z"), health[0].toolHealth["cursor"])
        assertEquals(ToolHealth.State.Unavailable, health[0].toolHealth.getValue("amp").state)
        assertEquals(ToolHealth.State.Unknown, health[0].toolHealth.getValue("new").state)
        assertEquals(4, health[0].toolHealth.size)
        assertEquals(0, health[1].toolHealth.size)
    }

    @Test fun `speeds keep western digits with the language's decimal mark`() {
        assertEquals("96.0", formatLiveRate(96.0, Locale.forLanguageTag("bn-BD")))
        assertEquals("96,0", formatLiveRate(96.0, Locale.forLanguageTag("es-ES")))
    }

    @Test fun `widget figures in local units stay narrow`() {
        val japanese = localTokenUnits(Locale.JAPANESE)!!
        assertEquals("5.3万", formatLocalTokens(52_600, japanese, narrow = true))
        assertEquals("1235万", formatLocalTokens(12_345_678, japanese, narrow = true))
        assertEquals("1億", formatLocalTokens(99_996_000, japanese, narrow = true))
    }

    @Test fun `a filtered trend counts only the chosen tools`() {
        fun value(tokens: Long, cost: Double) = io.github.theminionooo.tokenmonitor.domain.HistoryAttribution(tokens, cost)
        val history = listOf(
            io.github.theminionooo.tokenmonitor.domain.HistoryPoint("2026-12-01", 100, 3.0, perClient = mapOf("codex" to value(60, 1.0), "claude" to value(30, 2.0))),
            io.github.theminionooo.tokenmonitor.domain.HistoryPoint("2026-12-02", 10, 0.0, perClient = mapOf("codex" to value(60, 1.0))),
            io.github.theminionooo.tokenmonitor.domain.HistoryPoint("2026-12-03", 5, 0.5, perClient = mapOf("grok" to value(5, 0.5))),
        )
        val from = java.time.LocalDate.of(2026, 12, 1)
        val trend = prepareTrends(history, false, from, from.plusDays(2), setOf("codex", "claude"))
        assertEquals(listOf(90L, 0L), trend.days.map { it.tokens })
        assertEquals(3.0, trend.days.sumOf { it.costUsd }, 1e-9)
        assertEquals(listOf("codex", "claude"), trend.series.map { it.name })
        assertEquals("The conflicting day is a gap", 1L, trend.missingDays)
        assertEquals(115L, prepareTrends(history, false, from, from.plusDays(2)).totalTokens)
    }

    @Test fun `a session splits its tokens by model`() {
        val session = io.github.theminionooo.tokenmonitor.domain.SessionUsage("s", client = "codex", projectLabel = "", totalTokens = 10, costUsd = 0.0, modelNames = listOf("a", "b"),
            messageCount = 0, startedAt = "", lastUsedAt = "", modelTokens = mapOf("a" to 3L, "b" to 7L, "none" to 0L))
        assertEquals(listOf("b" to 7L, "a" to 3L), sessionModelShares(session, io.github.theminionooo.tokenmonitor.domain.ModelNames()))
    }

    @Test fun `Colorful keeps the default surfaces`() {
        val base = Palette.from(InterfaceTheme.Default)
        val colorful = Palette.from(InterfaceTheme.Colorful)
        assertEquals(listOf(base.shell, base.gradientTop, base.gradientBottom, base.recessed, base.ink, base.muted), listOf(colorful.shell, colorful.gradientTop, colorful.gradientBottom, colorful.recessed, colorful.ink, colorful.muted))
        assertEquals(InterfaceTheme.Colorful, InterfaceTheme.fromCode(InterfaceTheme.Colorful.code))
        assertEquals("colorful", InterfaceTheme.idOf(InterfaceTheme.Colorful))
    }

    @Test fun `project pages are read again only after a change and later after failures`() {
        val schedule = ProjectPageSchedule()
        fun published(revision: String) = listOf(io.github.theminionooo.tokenmonitor.domain.ProjectPublication("big", revision))
        assertEquals(published("a"), schedule.due(published("a"), 0))
        schedule.record(published("a"), emptySet(), 0)
        assertEquals("A failure waits even without a new upload", 2_000L, schedule.next(published("a"), 0))
        schedule.record(published("a"), emptySet(), 2_000)
        assertEquals("A new upload doesn't shorten the wait", emptyList<Any>(), schedule.due(published("b"), 5_000))
        assertEquals(published("b"), schedule.due(published("b"), 12_000))
        schedule.record(published("b"), setOf("big"), 12_000)
        assertEquals("Nothing new to read", null, schedule.next(published("b"), 900_000))
        assertEquals("A change inside the five minutes is read when they end", 300_000L, schedule.next(published("c"), 12_000))
        assertEquals(published("c"), schedule.due(published("c"), 312_000))
    }

    @Test fun `Colorful starts with coloured marks and gives the old choice back`() {
        val plain = io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions()
        val colorful = plain.copy(themeCode = InterfaceTheme.Colorful.code)
        assertEquals(false, plain.toolMarksInColor)
        assertEquals(true, colorful.toolMarksInColor)
        assertEquals(false, colorful.copy(colorfulThemeMarks = false).toolMarksInColor)
        assertEquals(false, colorful.copy(themeCode = null).toolMarksInColor)
    }

    @Test fun `a filtered day without a breakdown is a gap`() {
        val day = java.time.LocalDate.of(2026, 12, 1)
        val history = listOf(io.github.theminionooo.tokenmonitor.domain.HistoryPoint("2026-12-01", 100, 1.0), io.github.theminionooo.tokenmonitor.domain.HistoryPoint("2026-12-02", 0, 0.0))
        assertEquals(listOf(day.plusDays(1)), prepareTrends(history, false, day, day.plusDays(1), setOf("codex")).days.map { it.date })
    }

    @Test fun `swiping on from the last view goes round to Home`() {
        val views = listOf(DashboardDestination.Home, DashboardDestination.Trends, DashboardDestination.Leaderboard)
        assertEquals(DashboardDestination.Trends, swipeTarget(views, 0, forward = true))
        assertEquals(DashboardDestination.Home, swipeTarget(views, 2, forward = true))
        assertEquals(DashboardDestination.Trends, swipeTarget(views, 2, forward = false))
        assertEquals(null, swipeTarget(views, 0, forward = false))
        // Home can be moved to the end, where it has nowhere further to go.
        assertEquals(null, swipeTarget(listOf(DashboardDestination.Trends, DashboardDestination.Home), 1, forward = true))
        assertEquals(null, swipeTarget(views, -1, forward = true))
    }

    @Test fun `a bug report starts with the versions and nothing else`() {
        assertEquals("https://github.com/The-Minion-oOo/token-monitor-android/issues/new?template=bug_report.yml&version=Android+app+v0.115.0+r1%2C+desktop+&device=Android+16%2C+",
            bugReportUrl("v0.115.0 r1", "16"))
        // GitHub fills a form by its field names, so these have to exist there.
        val form = java.io.File("../.github/ISSUE_TEMPLATE/bug_report.yml").readText()
        listOf("id: version", "id: device").forEach { org.junit.Assert.assertTrue(it, it in form) }
        org.junit.Assert.assertTrue(java.io.File("../.github/ISSUE_TEMPLATE/feature_request.yml").isFile)
    }
}
