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
}
