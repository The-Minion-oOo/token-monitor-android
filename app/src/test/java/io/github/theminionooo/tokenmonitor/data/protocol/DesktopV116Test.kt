package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.ui.groupSessions
import io.github.theminionooo.tokenmonitor.ui.live.liveFlow
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV116Test {
    @Test fun `stored responses put work from another device under its session`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.116.0/$it")).readText() }
    }

    @Test fun `released Hubs put work from another device under its session`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val stats = HubProtocolParser.decodeStats(read(prefix + "v116-delegated.json"))
            val row = groupSessions(stats.periods.getValue("today").sessions).single()
            assertEquals("synthetic-v116-main", row.display.id)
            assertEquals(1, row.subagentCount)
            assertEquals(100L, row.totalTokens)
            val shown = liveFlow(listOf(row), stats.devices, Instant.parse(stats.updatedAt).toEpochMilli()).sessions.single()
            assertEquals(setOf("synthetic-v116-desk"), shown.devices)
            assertEquals("synthetic-v116-laptop" to 30L, shown.helpers.single().let { it.device to it.tokens })
        }
    }
}
