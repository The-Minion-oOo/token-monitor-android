package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import io.github.theminionooo.tokenmonitor.data.storage.currentThemeCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalmThemeTest {
    private val pair = listOf(InterfaceTheme.CalmDark, InterfaceTheme.CalmLight).map { Palette.from(it) }

    private fun contrast(foreground: Color, background: Color): Double {
        val a = foreground.compositeOver(background).luminance()
        val b = background.luminance()
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** Everything text can sit on: the page, its lit corners, cards, menus and sheets. */
    private fun surfaces(palette: Palette): Map<String, Color> {
        val depth = palette.depth!!
        return mapOf("shell" to palette.shell, "bottom" to palette.gradientBottom, "left glow" to depth.glows.first, "right glow" to depth.glows.second,
            "card top" to depth.cardTop, "card bottom" to depth.cardBottom, "recessed" to palette.recessed)
    }

    @Test fun `text reads at 4_5 to 1 on every surface`() {
        val low = mutableListOf<String>()
        pair.forEach { palette ->
            surfaces(palette).forEach { (surface, background) ->
                mapOf("ink" to palette.ink, "muted" to palette.muted, "accent" to palette.accent, "orange" to palette.orangeText, "danger" to palette.dangerText, "yellow" to palette.yellowText)
                    .forEach { (name, color) -> contrast(color, background).let { if (it < 4.5) low += "${palette.theme.code} $name on $surface %.2f".format(it) } }
            }
            val depth = palette.depth!!
            listOf(depth.thumbTop, depth.thumbBottom).forEach { contrast(depth.onThumb, it).let { ratio -> if (ratio < 4.5) low += "chosen button %.2f".format(ratio) } }
            contrast(palette.muted, depth.track).let { if (it < 4.5) low += "other buttons %.2f".format(it) }
        }
        assertEquals(emptyList<String>(), low)
    }

    @Test fun `icons and bars stand out from the card`() {
        val low = mutableListOf<String>()
        val tools = listOf("claude", "codex", "gemini", "cursor", "grok", "copilot", "opencode", "kiro", "zed", "unknown tool")
        pair.forEach { palette ->
            val depth = palette.depth!!
            (depth.hues.mapIndexed { index, hue -> "hue $index" to hue } + tools.map { it to palette.toolColor(it) }).forEach { (name, color) ->
                contrast(color, lerp(depth.cardTop, depth.cardBottom, 0.5f)).let { if (it < 3.0) low += "${palette.theme.code} $name %.2f".format(it) }
            }
        }
        assertEquals(emptyList<String>(), low)
    }

    @Test fun `only the Calm themes are layered`() {
        InterfaceTheme.presets.forEach { (id, theme) ->
            if (id.startsWith("calm")) assertNotNull(Palette.from(theme).depth)
            else {
                val palette = Palette.from(theme)
                assertNull(palette.depth)
                assertEquals(Color(0xFF73BDF5), palette.blue)
                assertEquals("Vendor colours are untouched", originalToolColor("claude", Color.Red), palette.toolColor("claude"))
            }
        }
    }

    @Test fun `a tool has the same colour in charts, and a chart never repeats one`() {
        val series = listOf("claude", "codex", "gpt-5.6-sol", "gpt-5.6-terra", null, "Other").map { TrendSeries(it, other = it == "Other") }
        pair.forEach { palette ->
            val colors = trendSeriesColors(palette, series)
            assertEquals(palette.toolColor("claude"), colors[0])
            assertEquals(palette.toolColor("codex"), colors[1])
            assertEquals(palette.muted, colors[4])
            assertEquals(series.size, colors.toSet().size)
        }
        assertEquals(Color(0xFF4FA6B5), trendSeriesColors(Palette.from(InterfaceTheme.Default), series)[0])
    }

    private fun point(date: String, tokens: Long) = io.github.theminionooo.tokenmonitor.domain.HistoryPoint(date, tokens, 0.0)

    @Test fun `the line under the total follows the period and counts idle days`() {
        val today = java.time.LocalDate.parse("2026-12-04")
        val daily = listOf(point("2026-11-27", 9), point("2026-11-28", 1), point("2026-12-01", 7), point("2026-12-03", 3), point("2026-12-04", 5))
        fun line(period: DashboardPeriod) = periodLine(period, daily, emptyList(), 15, today)!!
        assertEquals(listOf(1L, 0L, 0L, 7L, 0L, 3L, 5L), line(DashboardPeriod.Today).values)
        assertEquals(listOf(9L, 1L, 0L, 0L, 7L, 0L, 3L), line(DashboardPeriod.Yesterday).values)
        assertEquals(listOf(7L, 0L, 3L, 5L), line(DashboardPeriod.Month).values)
        assertEquals(line(DashboardPeriod.Today).values, line(DashboardPeriod.Last7).values)
        assertEquals(30, line(DashboardPeriod.Last30).values.size)
        assertEquals("Only a single day's total is one point of its line", listOf(DashboardPeriod.Today, DashboardPeriod.Yesterday),
            DashboardPeriod.entries.filter { line(it).marksLast })
        val first = periodLine(DashboardPeriod.Month, daily, emptyList(), 7, java.time.LocalDate.parse("2026-12-01"))!!
        assertEquals("The first of a month ends the week before it", listOf(0L, 0L, 9L, 1L, 0L, 0L, 7L), first.values)
        assertTrue(first.marksLast)
        assertNull(periodLine(DashboardPeriod.Today, listOf(point("2026-10-01", 9)), emptyList(), 0, today))
    }

    @Test fun `Total is drawn by month, or by day while the history is short`() {
        val today = java.time.LocalDate.parse("2026-12-04")
        val months = listOf(point("2026-08", 4), point("2026-10", 6), point("2026-12", 2))
        val long = periodLine(DashboardPeriod.AllTime, emptyList(), months, 3, today)!!
        assertEquals("A month without usage is zero, and this month is the live one", listOf(4L, 0L, 6L, 0L, 3L), long.values)
        assertTrue(long.byMonth)
        val short = periodLine(DashboardPeriod.AllTime, listOf(point("2026-12-02", 1), point("2026-12-04", 2)), listOf(point("2026-12", 3)), 3, today)!!
        assertEquals(listOf(1L, 0L, 2L), short.values)
        assertEquals(false, short.byMonth)
    }

    @Test fun `a line breaks between its parts only`() {
        val wrapped = wrapBetweenParts("Cache hit 97% · Cache estimate ~55 min left")
        assertEquals("Cache\u00A0hit\u00A097%\u00A0· Cache\u00A0estimate\u00A0~55\u00A0min\u00A0left", wrapped)
        assertEquals("One place to break", 1, wrapped.count { it == ' ' })
    }

    @Test fun `the pair follows the phone`() {
        assertEquals(InterfaceTheme.CalmLight, resolveInterfaceTheme(InterfaceTheme.CalmDark.code, followSystem = true, systemDark = false))
        assertEquals(InterfaceTheme.CalmDark, resolveInterfaceTheme(InterfaceTheme.CalmLight.code, followSystem = true, systemDark = true))
        pair.forEach { assertEquals(it.theme, InterfaceTheme.fromCode(it.theme.code)) }
    }

    @Test fun `a saved Colorful theme becomes Calm dark`() {
        assertEquals(InterfaceTheme.CalmDark.code, currentThemeCode(InterfaceTheme.retiredColorfulCode))
        assertEquals(InterfaceTheme.Obsidian.code, currentThemeCode(InterfaceTheme.Obsidian.code))
        assertNull(currentThemeCode(" "))
        assertTrue("colorful" !in InterfaceTheme.presets)
    }
}
