package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.ui.dashboardLimitAccounts
import io.github.theminionooo.tokenmonitor.ui.limitDisplayProvider
import io.github.theminionooo.tokenmonitor.ui.providerLabel
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV111Test {
    @Test fun `stored responses preserve the blocked quota reset and Muse sources`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.111.0/$it")).readText() }
    }

    @Test fun `released Hubs preserve the blocked quota reset and Muse sources`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val accounts = HubProtocolParser.decodeStats(read(prefix + "v111-limits.json")).limits.providers
            val antigravity = accounts.single { it.provider == "antigravity" }
            val shown = dashboardLimitAccounts(accounts, DisplayOptions())
                .single { it.provider == "antigravity" }.windows.associateBy { it.label }
            val original = antigravity.windows.single { it.label == "Claude/GPT 5-hour" }
            val blocked = shown.getValue(original.label)
            assertTrue(original.resetsAt.isNotBlank())
            assertEquals(original.resetsAt, blocked.resetsAt)
            assertEquals(0.0, blocked.remainingPercent)
            assertEquals(true, blocked.showMeter)
            assertEquals("", blocked.resetDescription)
            assertNull(shown.getValue("Gemini 5-hour").remainingPercent)

            val web = accounts.single { it.provider == "muse" && it.source == "web" }
            val placeholder = accounts.single { it.provider == "muse" && it.source == "cli" }
            assertEquals("Muse", limitDisplayProvider(web).providerLabel())
            assertEquals("Muse Code", limitDisplayProvider(placeholder).providerLabel())
            assertEquals(listOf(web), dashboardLimitAccounts(listOf(web, placeholder), DisplayOptions()))
            assertEquals(listOf(placeholder), dashboardLimitAccounts(listOf(placeholder), DisplayOptions()))
            val retained = placeholder.copy(stale = true, windows = web.windows)
            assertEquals(listOf(web, retained), dashboardLimitAccounts(listOf(web, retained), DisplayOptions()))
            val failure = web.copy(status = "unavailable")
            assertEquals(listOf(failure, placeholder), dashboardLimitAccounts(listOf(failure, placeholder), DisplayOptions()))
        }
    }
}
