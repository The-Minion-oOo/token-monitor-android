package io.github.theminionooo.tokenmonitor.ui.live

import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedHistoryTest {
    private fun period(output: Long, duration: Long) = UsagePeriod(throughputAvailable = true, timedTokens = output * 2, timedOutputTokens = output, timedDurationMs = duration)

    @Test fun `only new usage becomes a point`() {
        val history = SpeedHistory()
        history.offer(period(100, 1_000), "a", 0)
        assertTrue(history.recent(0).isEmpty())
        history.offer(period(150, 2_000), "a", 2_000)
        history.offer(period(150, 2_000), "a", 4_000)
        assertEquals(listOf(SpeedPoint(2_000, 50.0, 6_000.0)), history.recent(4_000))
    }

    @Test fun `points leave after five minutes and another Hub starts again`() {
        val history = SpeedHistory()
        history.offer(period(0, 0), "a", 0)
        history.offer(period(50, 1_000), "a", 1_000)
        assertEquals(1, history.recent(1_000 + SpeedHistory.SPAN).size)
        assertTrue(history.recent(1_001 + SpeedHistory.SPAN).isEmpty())
        history.offer(period(90, 2_000), "b", 3_000)
        assertTrue("The first reading of a Hub has nothing to compare with", history.recent(3_000).isEmpty())
    }

    @Test fun `a pause splits the line`() {
        val points = listOf(0L, 10_000, 40_000, 70_001, 72_000).map { SpeedPoint(it, 1.0, 1.0) }
        assertEquals(listOf(3, 2), SpeedHistory.runs(points).map { it.size })
        assertTrue(SpeedHistory.runs(emptyList()).isEmpty())
    }
}
