package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.ui.SessionGroupKind
import io.github.theminionooo.tokenmonitor.ui.groupSessions
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV115Test {
    @Test fun `stored responses group WorkBuddy subagents and keep history without sessions`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.115.0/$it")).readText() }
    }

    @Test fun `released Hubs group WorkBuddy subagents and keep history without sessions`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val sessions = HubProtocolParser.decodeStats(read(prefix + "v115-subagents.json")).periods.getValue("today").sessions
            val row = groupSessions(sessions).single()
            assertEquals(SessionGroupKind.Conversation, row.kind)
            assertEquals("synthetic-v115-parent", row.display.id)
            assertEquals(1, row.subagentCount)
            assertEquals(100L, row.totalTokens)

            // Android takes only history from this response, so a device without sessions loses nothing.
            val device = HubProtocolParser.decodeDevices(read(prefix + "v115-devices.json")).single()
            assertTrue(device.periods.values.all { it.sessions.isEmpty() })
            assertEquals(100L, device.history.daily.single().tokens)
        }
    }
}
