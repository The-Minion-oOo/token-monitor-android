package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.ui.LiveThroughputTracker
import io.github.theminionooo.tokenmonitor.ui.groupSessions
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV101Test {
    @Test fun `release fixtures describe partial projects and Hermes timing`() {
        checkResponses { path ->
            requireNotNull(javaClass.getResource("/protocol/v0.101.0/$path.json")).readText()
        }
        assertFalse(HubProtocolParser.decodeStats("""{"periods":{"allTime":{"totalTokens":100}}}""").projectsIncomplete)
    }

    @Test fun `released Hub and Worker support Hermes grouping and live model rates`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { path -> File(requireNotNull(directory), "$path.json").readText() }
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val initial = HubProtocolParser.decodeStats(read(prefix + "v101-stats"))
            assertTrue(initial.projectsIncomplete)
            val today = initial.periods.getValue("today")
            val group = groupSessions(today.sessions).single()
            assertEquals("v101-hermes-parent", group.display.id)
            assertEquals(1, group.subagentCount)
            assertEquals(1000L, group.totalTokens)
            assertEquals(80L, today.sessions.single { it.id == "v101-hermes-child" }.timedOutputTokens)

            val next = HubProtocolParser.decodeStats(read(prefix + "v101-next-stats")).periods.getValue("today")
            val tracker = LiveThroughputTracker()
            assertNull(tracker.offer(today, 1000))
            val reading = requireNotNull(tracker.offer(next, 2000)).models.single()
            assertEquals("synthetic-hermes-model", reading.model)
            assertEquals(20.0, reading.outputPerSecond, 0.001)
            assertEquals(3000.0, reading.tokensPerMinute, 0.001)
        }
    }
}
