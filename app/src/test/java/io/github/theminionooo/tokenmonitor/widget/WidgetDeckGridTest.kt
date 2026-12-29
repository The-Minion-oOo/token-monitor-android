package io.github.theminionooo.tokenmonitor.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetDeckGridTest {
    @Test fun `the card is one fixed grid scaled uniformly to the fitted frame`() {
        assertEquals(1.82f, WidgetDeckGrid.ASPECT, 0.001f)
        assertEquals(1f, WidgetDeckGrid.scale(364f), 0.0001f)
        assertEquals(393f / 364f, WidgetDeckGrid.scale(393f), 0.0001f)
        assertEquals(200f / 364f, WidgetDeckGrid.scale(200f), 0.0001f)
    }

    @Test fun `bitmap scale follows density without exceeding the pixel cap`() {
        assertEquals(3f, WidgetDeckRenderer.bitmapScale(393f, 3f), 0.0001f)
        assertEquals(2.4f, WidgetDeckRenderer.bitmapScale(500f, 3f), 0.0001f)
        assertEquals(0.75f, WidgetDeckRenderer.bitmapScale(1_600f, 1f), 0.0001f)
    }

    @Test fun `bands stay inside the content edges and never overlap`() {
        val header = WidgetDeckGrid.Header
        assertTrue(header.PAGE_BASELINE < WidgetDeckGrid.Overview.STATS_TOP)
        assertTrue(header.TOGGLE_LEFT + header.TOGGLE_WIDTH <= WidgetDeckGrid.RIGHT)
        assertTrue(header.STATUS_RIGHT < header.REFRESH_X)
        assertTrue(header.REFRESH_X + header.REFRESH_SIZE < header.TOGGLE_LEFT)
        assertTrue(WidgetDeckGrid.Overview.STATS_TOP + 2 * WidgetDeckGrid.Overview.STATS_PITCH + WidgetDeckGrid.Overview.STAT_CAPTION_OFFSET < WidgetDeckGrid.Overview.BAR_TOP)
        assertTrue(WidgetDeckGrid.Overview.WEEK_BASELINE < header.DOTS_Y)
        assertTrue(WidgetDeckGrid.Limits.ROW_TOPS.last() + WidgetDeckGrid.Limits.RESET_OFFSET < header.DOTS_Y)
        assertTrue(WidgetDeckGrid.Breakdown.ROW_TOPS.last() + WidgetDeckGrid.Breakdown.BAR_BOTTOM_OFFSET < header.DOTS_Y)
        assertTrue(WidgetDeckGrid.Activity.DAY_LABEL_BASELINE < header.DOTS_Y)
        assertTrue(WidgetDeckGrid.Activity.STAT_CAPTION_BASELINE < header.DOTS_Y)
    }

    @Test fun `the status, its time and the refresh icon are level with the switch`() {
        val header = WidgetDeckGrid.Header
        val middle = header.TOGGLE_TOP + header.TOGGLE_HEIGHT / 2f
        fun capTop(baseline: Float) = baseline - WidgetDeckGrid.Type.STATUS * 0.73f
        assertEquals(middle, header.REFRESH_Y + header.REFRESH_SIZE / 2f, 0.01f)
        assertEquals("Alone", middle, (capTop(header.STATUS_BASELINE) + header.STATUS_BASELINE) / 2f, 0.75f)
        assertEquals("With a time below", middle, (capTop(header.STATUS_BASELINE_WITH_TIME) + header.TIME_BASELINE) / 2f, 0.75f)
        assertEquals("Spaced like the brand and page lines", header.PAGE_BASELINE - header.BRAND_BASELINE, header.TIME_BASELINE - header.STATUS_BASELINE_WITH_TIME, 0f)
    }

    @Test fun `only a small card moves the refresh icon in front of the text`() {
        val header = WidgetDeckGrid.Header
        for (width in listOf(278f, 320f, 364f, 500f)) assertEquals("$width", false, header.isSmall(width))
        for (width in listOf(200f, 277f)) assertEquals("$width", true, header.isSmall(width))
        assertEquals("No status moves it", setOf(header.REFRESH_X), listOf(20f, 80f, 140f).map { header.refreshX(small = false, textWidth = it) }.toSet())
        assertEquals(header.SMALL_REFRESH_X, header.refreshX(small = true, textWidth = 20f), 0f)
        assertEquals(header.SMALL_STATUS_RIGHT - 80f - header.STATUS_GAP, header.refreshX(small = true, textWidth = 80f) + header.REFRESH_SIZE, 0.01f)
        // Both controls keep a 48 dp target: the smallest card is 200 dp wide.
        assertTrue((WidgetDeckGrid.WIDTH - header.LIVE_TARGET_LEFT) * WidgetDeckGrid.scale(278f) >= header.MIN_TARGET_DP)
        assertTrue((WidgetDeckGrid.WIDTH - header.SMALL_LIVE_TARGET_LEFT) * WidgetDeckGrid.scale(200f) >= header.MIN_TARGET_DP)
        assertTrue((header.SMALL_LIVE_TARGET_LEFT - header.SMALL_REFRESH_TARGET_LEFT) * WidgetDeckGrid.scale(200f) >= header.MIN_TARGET_DP)
    }

    @Test fun `the page dots clear the week`() {
        val header = WidgetDeckGrid.Header
        assertTrue("Room for the dollar sign's tail", WidgetDeckGrid.Overview.WEEK_BASELINE + 5f <= header.DOTS_Y - 2f)
        assertTrue(WidgetDeckGrid.Overview.STATS_TOP + 2 * WidgetDeckGrid.Overview.STATS_PITCH + WidgetDeckGrid.Overview.STAT_CAPTION_OFFSET + 6f <= WidgetDeckGrid.Overview.BAR_TOP)
    }

    @Test fun `the seven-day total never stands in for a missing figure`() {
        val day = java.time.LocalDate.parse("2026-12-28")
        val history = listOf(io.github.theminionooo.tokenmonitor.domain.HistoryPoint("2026-12-28", 7_900, 3.0, activeTimeMs = 83_220_000))
        fun session(id: String, parent: String = "", kind: String = "") = io.github.theminionooo.tokenmonitor.domain.SessionUsage(id, client = "codex", projectLabel = "", totalTokens = 1, costUsd = 0.0, modelNames = emptyList(), messageCount = 0, startedAt = "", lastUsedAt = "", parentSessionId = parent, sessionKind = kind)
        val stats = widgetStats(history, day, listOf(session("a"), session("b"), session("c", parent = "a"), session("d", parent = "a", kind = "background-review")))
        assertEquals(listOf("23h 7m" to "TOTAL ACTIVE TIME", "1 day" to "STREAK", "2" to "SESSIONS"), stats)
        assertEquals("ACTIVE TIME", widgetStats(history, day, emptyList(), shortLabels = true).first().second)
        assertEquals("A missing figure leaves its place empty", 2, widgetStats(history, day, emptyList()).size)
    }

    @Test fun `large figures move on to billions and trillions`() {
        val expected = listOf(9_999L to "9,999", 85_800L to "85.8K", 99_949L to "99.9K", 99_950L to "100K", 764_000L to "764K", 999_499L to "999K", 999_500L to "1.0M",
            99_949_999L to "99.9M", 99_950_000L to "100M", 199_000_000L to "199M", 999_499_999L to "999M", 999_500_000L to "1.0B", 2_011_000_000L to "2.0B",
            7_616_000_000L to "7.6B", 128_400_000_000L to "128B", 999_500_000_000L to "1.0T", 1_250_000_000_000L to "1.3T")
        assertEquals(expected.map { it.second }, expected.map { widgetFigure(it.first) })
    }

    @Test fun `marks are centered on the text block beside them`() {
        val header = WidgetDeckGrid.Header
        val brandCapTop = header.BRAND_BASELINE - WidgetDeckGrid.Type.BRAND * 0.73f
        assertEquals((brandCapTop + header.PAGE_BASELINE) / 2f, header.ICON_Y + header.ICON_SIZE / 2f, 1.5f)
        val limits = WidgetDeckGrid.Limits
        val titleCapTop = limits.TITLE_OFFSET - limits.TITLE_SIZE * 0.73f
        assertEquals((titleCapTop + limits.VALUE_OFFSET) / 2f, limits.MARK_OFFSET + limits.MARK_SIZE / 2f, 1.5f)
    }

    @Test fun `stat rows leave room for a value and its caption`() {
        val overview = WidgetDeckGrid.Overview
        // A 15-unit value plus an 8.5-unit caption need more than 24 units per row.
        assertTrue(overview.STATS_PITCH >= WidgetDeckGrid.Type.STAT + WidgetDeckGrid.Type.CAPTION + 2f)
        assertTrue(overview.STAT_CAPTION_OFFSET - overview.STAT_VALUE_OFFSET >= WidgetDeckGrid.Type.CAPTION)
    }

    @Test fun `breakdown rows keep the detail line clear of the name's descenders and the bar`() {
        val breakdown = WidgetDeckGrid.Breakdown
        // Descenders reach about 2.5 units below the 10-unit name; the 9-unit detail line rises about 6.5 above its baseline.
        assertTrue(breakdown.DETAIL_BASELINE_OFFSET - WidgetDeckGrid.Type.SECONDARY * 0.72f >= breakdown.NAME_BASELINE_OFFSET + 2.5f)
        assertTrue(breakdown.BAR_TOP_OFFSET - breakdown.DETAIL_BASELINE_OFFSET >= 4f)
        // The mark's center sits between the name's cap top (baseline − 7.3) and the detail baseline.
        val markCenter = breakdown.MARK_OFFSET + breakdown.MARK_SIZE / 2f
        assertTrue(markCenter > breakdown.NAME_BASELINE_OFFSET - 7.3f && markCenter < breakdown.DETAIL_BASELINE_OFFSET)
        assertEquals((breakdown.NAME_BASELINE_OFFSET - 7.3f + breakdown.DETAIL_BASELINE_OFFSET) / 2f, markCenter, 1.5f)
        val pitch = breakdown.ROW_TOPS[1] - breakdown.ROW_TOPS[0]
        assertTrue(pitch - breakdown.BAR_BOTTOM_OFFSET >= 6f)
        assertTrue(breakdown.TOOL_RIGHT - breakdown.TOOL_NAME_X >= 100f)
    }

    @Test fun `sparse breakdown gives aligned figures the full column width`() {
        val breakdown = WidgetDeckGrid.Breakdown
        assertTrue(breakdown.SPARSE_VALUE_BASELINE > breakdown.SPARSE_IDENTITY_BASELINE)
        assertTrue(breakdown.SPARSE_CAPTION_BASELINE > breakdown.SPARSE_VALUE_BASELINE)
        assertTrue(breakdown.SPARSE_BAR_TOP > breakdown.SPARSE_CAPTION_BASELINE)
        assertTrue(breakdown.SPARSE_COST_BASELINE < WidgetDeckGrid.Header.DOTS_Y)
    }
}
