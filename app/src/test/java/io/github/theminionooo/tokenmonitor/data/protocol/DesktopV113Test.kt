package io.github.theminionooo.tokenmonitor.data.protocol

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV113Test {
    @Test fun `stored responses distinguish a fresh Muse reading from an expired sign-in`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.113.0/$it")).readText() }
    }

    @Test fun `released Hubs preserve the Muse quota and expired sign-in status`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val live = HubProtocolParser.decodeStats(read(prefix + "v113-muse-web.json")).limits.providers.single()
            val signedOut = HubProtocolParser.decodeStats(read(prefix + "v113-muse-signed-out.json")).limits.providers.single()
            assertEquals("muse", live.provider)
            assertEquals("web", live.source)
            assertEquals("ok", live.status)
            assertEquals(76.0, live.windows.single().remainingPercent)
            assertEquals(live.provider, signedOut.provider)
            assertEquals(live.source, signedOut.source)
            assertEquals("unauthorized", signedOut.status)
        }
    }
}
