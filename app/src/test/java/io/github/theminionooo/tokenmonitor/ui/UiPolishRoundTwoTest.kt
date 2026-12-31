package io.github.theminionooo.tokenmonitor.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class UiPolishRoundTwoTest {
    @Test
    fun datesReadLikeTheRestOfTheApp() {
        assertEquals("Jan 1, 2027", longDate("2027-01-01"))
        assertEquals("Sep 2026", monthLabel("2026-09"))
        assertEquals("Sep 7", java.time.LocalDate.of(2026, 9, 7).format(monthDayFormat))
    }

    @Test
    fun valuesThatAreNotDatesStayAsSent() {
        assertEquals("ongoing", longDate("ongoing"))
        assertEquals("Q3", monthLabel("Q3"))
    }

    @Test
    fun shortCostsKeepTheAmountUntilTenThousand() {
        assertEquals("$1,234.13", formatShortCost(1_234.13))
        assertEquals("$15.3K", formatShortCost(15_258.79))
        assertEquals("$2.1M + ?", formatShortCost(2_100_000.0, unpricedTokens = 5))
        val yen = io.github.theminionooo.tokenmonitor.data.storage.UsageCurrency("JPY", 150.0)
        assertEquals("¥15.0K", formatShortCost(100.0, currency = yen))
        assertEquals("¥1,500", formatShortCost(10.0, currency = yen))
    }

    @Test
    fun savedReadingsShowATimeTodayAndADateBefore() {
        val zone = java.time.ZoneOffset.UTC
        val read = java.time.Instant.parse("2026-09-07T13:05:00Z").toEpochMilli()
        assertEquals("13:05", formatSavedMoment(read, read + 3_600_000, use24Hour = true, zone, java.util.Locale.US))
        assertEquals("Sep 7", formatSavedMoment(read, read + 86_400_000, use24Hour = true, zone, java.util.Locale.US))
    }

    @Test
    fun ollamaKeepsItsOwnMarkAndLlamaModelsKeepMetas() {
        assertEquals("ollama", vendorOf("Ollama"))
        assertEquals("meta", vendorOf("llama-3.3-70b"))
        assertEquals("meta", vendorOf("muse"))
    }
}
