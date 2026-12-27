package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.data.storage.AppFont
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import java.time.LocalDate
import org.junit.Assert.assertNull

class UiPolishTest {
    @Test fun desktopDeviceTypeWinsOverThePlatform() {
        assertEquals("laptop", deviceMarkKind("laptop", "win32"))
        assertEquals("workstation", deviceMarkKind("workstation", "darwin"))
    }

    @Test fun unsetDeviceTypeFallsBackToThePlatform() {
        assertEquals("windows", deviceMarkKind("computer", "win32"))
        assertEquals("laptop", deviceMarkKind("computer", "darwin"))
        assertEquals("linux", deviceMarkKind("computer", "linux"))
        assertEquals("computer", deviceMarkKind("computer", "freebsd"))
    }

    @Test fun windowsMarkHasItsOwnIcon() {
        assertNotEquals(deviceHardwareIcon("computer"), deviceHardwareIcon("windows"))
    }

    @Test fun toolsWithoutAVendorColourGetTheSameColourWhateverTheirCasing() {
        for (theme in listOf(InterfaceTheme.Default, InterfaceTheme.Porcelain, InterfaceTheme.Obsidian, InterfaceTheme.Light, InterfaceTheme.Dark)) {
            val palette = Palette.from(theme)
            assertEquals(palette.toolColor("opencode"), palette.toolColor("OpenCode"))
            assertEquals(palette.toolColor("opencode"), palette.toolColor(" opencode "))
        }
    }

    @Test fun vendorToolsKeepTheirVendorColour() {
        val palette = Palette.from(InterfaceTheme.Porcelain)
        assertEquals(originalToolColor("codex", palette.blue), palette.toolColor("codex"))
        assertEquals(originalToolColor("claude", palette.blue), palette.toolColor("Claude Code"))
    }

    @Test fun systemFontStaysTheDefault() {
        assertEquals(tokenMonitorTypography(1).bodyMedium.fontFamily, tokenMonitorTypography(1, AppFont.System).bodyMedium.fontFamily)
        assertNotEquals(tokenMonitorTypography(1).bodyMedium.fontFamily, tokenMonitorTypography(1, AppFont.JetBrainsMono).bodyMedium.fontFamily)
        // The figure keeps the system sans face in both modes.
        assertEquals(tokenMonitorTypography(1).displayMedium.fontFamily, tokenMonitorTypography(1, AppFont.JetBrainsMono).displayMedium.fontFamily)
    }

    private val today = LocalDate.of(2026, 9, 7)
    private val heatmap = buildActivityHeatmap(
        listOf(HistoryPoint("2026-09-05", 10, 0.1), HistoryPoint("2026-09-06", 20, 0.2), HistoryPoint("2026-09-07", 30, 0.3)), endDate = today,
    )

    @Test fun heatmapDayDefaultsToTodayAndStopsThere() {
        val day = resolveHeatmapDay(heatmap, null, today)
        assertEquals(today, day.selected?.date)
        assertEquals(today.minusDays(1), day.previous?.date)
        assertNull(day.next)
    }

    @Test fun heatmapDayStepsToItsNeighbours() {
        val day = resolveHeatmapDay(heatmap, "2026-09-06", today)
        assertEquals(LocalDate.of(2026, 9, 6), day.selected?.date)
        assertEquals(LocalDate.of(2026, 9, 5), day.previous?.date)
        assertEquals(today, day.next?.date)
    }

    @Test fun aFutureOrUnknownDayFallsBackToToday() {
        assertEquals(today, resolveHeatmapDay(heatmap, "2026-09-09", today).selected?.date)
        assertEquals(today, resolveHeatmapDay(heatmap, "not a date", today).selected?.date)
    }
}
