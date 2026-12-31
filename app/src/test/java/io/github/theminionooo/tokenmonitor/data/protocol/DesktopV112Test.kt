package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.ui.displayName
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV112Test {
    @Test fun `stored responses preserve the tool totals and the CLI account plan`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.112.0/$it")).readText() }
    }

    @Test fun `released Hubs preserve the tool totals and the CLI account plan`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val stats = HubProtocolParser.decodeStats(read(prefix + "v112-usage-and-limits.json"))
            val today = stats.periods.getValue("today")
            assertEquals(105L, today.totalTokens)
            assertEquals(mapOf("Raven" to 70L, "Augment Code" to 35L), today.clients.mapKeys { it.key.displayName() })

            val account = stats.limits.providers.single()
            assertEquals("antigravity", account.provider)
            assertEquals("cli", account.source)
            assertEquals("Pro", account.plan)
            assertEquals(65.0, account.windows.single().remainingPercent)
        }
    }
}
