package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.ui.SessionActivityState
import io.github.theminionooo.tokenmonitor.ui.displayName
import io.github.theminionooo.tokenmonitor.ui.sessionActivityState
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV102Test {
    @Test fun `saved responses keep Claude turn status and Vibe cache reads`() {
        checkResponses { path ->
            requireNotNull(javaClass.getResource("/protocol/v0.102.0/$path")).readText()
        }
    }

    @Test fun `released Node and Worker responses preserve corrected session status`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { path -> File(requireNotNull(directory), path).readText() }
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val today = HubProtocolParser.decodeStats(read(prefix + "v102-sessions.json")).periods.getValue("today")
            val sessions = today.sessions.associateBy { it.id }
            val now = Instant.parse(sessions.getValue("v102-local").lastUsedAt).toEpochMilli()
            assertEquals(SessionActivityState.Finished, sessionActivityState(sessions.getValue("v102-local"), now))
            assertEquals(SessionActivityState.Finished, sessionActivityState(sessions.getValue("v102-interrupted"), now))
            val running = sessions.getValue("v102-running")
            assertEquals(false, running.turnEnded)
            assertEquals(SessionActivityState.Running, sessionActivityState(running, now))

            val vibe = sessions.getValue("v102-vibe")
            assertEquals("Mistral Vibe", vibe.client.displayName())
            assertEquals(320L, vibe.totalTokens)
            assertEquals(80L, vibe.cacheReadTokens)
            assertEquals(320L, today.models.getValue("synthetic-vibe-model"))
            assertEquals(80L, today.modelCacheReads.getValue("synthetic-vibe-model"))
        }
    }
}
