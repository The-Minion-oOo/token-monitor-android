package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageShareTest {
    @Test fun sharesRoundInsteadOfCuttingOff() {
        // The showcase day: these read 70, 21 and 7 percent when the fraction was dropped.
        val tokens = listOf(2_467_000L, 764_400L, 243_200L)
        assertEquals(listOf("71%", "22%", "7%"), tokens.map { formatShare(it.toDouble() / tokens.sum()) })
        assertEquals("50%", formatShare(0.495))
        assertEquals("100%", formatShare(1.0))
    }

    @Test fun smallSharesAreNotShownAsZero() {
        assertEquals("<1%", formatShare(0.0004))
        assertEquals("<1%", formatShare(0.0099))
        assertEquals("1%", formatShare(0.01))
        assertEquals("0%", formatShare(0.0))
    }

    @Test fun usedPercentRoundsLikePercentLeft() {
        assertEquals("58%", formatPercent(57.6))
        assertEquals("57%", formatPercent(57.4))
    }

    @Test fun segmentsStayEqualWhileEveryLabelFits() {
        assertEquals(listOf(60.dp, 60.dp), segmentWidths(listOf(40.dp, 60.dp), 120.dp))
    }

    @Test fun segmentsFollowTheirLabelsWhenEqualOnesWouldCutOne() {
        val widths = segmentWidths(listOf(40.dp, 80.dp), 130.dp)
        assertEquals(listOf(45.dp, 85.dp), widths)
    }

    @Test fun segmentsNeverShrinkBelowTheirLabels() {
        val needed = listOf(90.dp, 100.dp, 30.dp)
        val widths = segmentWidths(needed, 120.dp)
        assertEquals(needed, widths)
        assertTrue(widths.fold(0.dp) { sum: Dp, width -> sum + width } > 120.dp)
    }
}
