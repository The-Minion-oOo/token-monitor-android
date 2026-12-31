package io.github.theminionooo.tokenmonitor.data.protocol

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV114Test {
    @Test fun `stored responses keep the WorkBuddy total and the token breakdown`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.114.0/$it")).readText() }
    }

    @Test fun `released Hubs keep the WorkBuddy total and the token breakdown`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            // 60 of 150 credits are left: the used-up package still counts and the expired one does not.
            val account = HubProtocolParser.decodeStats(read(prefix + "v114-workbuddy.json")).limits.providers.single()
            assertEquals("workbuddy", account.provider)
            assertEquals("ok", account.status)
            assertEquals(60.0, account.windows.single().usedPercent)

            val device = HubProtocolParser.decodeDevices(read(prefix + "v114-usage.json")).single()
            val day = device.history.daily.single()
            assertTrue(day.tokenComponentsAvailable)
            assertEquals(60L, day.cacheReadTokens)
            assertEquals(20L, day.perModel.getValue("longcat-flash-chat").outputTokens)
        }
    }
}
