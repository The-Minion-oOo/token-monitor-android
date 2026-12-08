package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.limitItemKey
import io.github.theminionooo.tokenmonitor.ui.codexTopUpValue
import io.github.theminionooo.tokenmonitor.ui.dashboardLimitAccounts
import io.github.theminionooo.tokenmonitor.ui.isCodexTopUp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV108Test {
    @Test fun `stored responses distinguish Codex balances and a blocked Antigravity quota`() {
        checkResponses { requireNotNull(javaClass.getResource("/protocol/v0.108.0/$it")).readText() }
    }

    @Test fun `released Hubs preserve Codex balances and the Antigravity block reason`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { File(requireNotNull(directory), it).readText() }
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val accounts = HubProtocolParser.decodeStats(read(prefix + "v108-limits.json")).limits.providers
            val codex = accounts.filter { it.provider == "codex" }.associateBy { it.accountName }
            for ((name, value) in mapOf("funded" to "42.50", "zero" to "0.00", "unlimited" to "Unlimited")) {
                val account = codex.getValue(name)
                val wallet = account.windows.single { it.isCodexTopUp(account.provider) }
                assertEquals(value, codexTopUpValue(account.provider, wallet))
                assertNull(wallet.remainingPercent)
                assertEquals(false, wallet.showMeter)
                assertEquals(listOf("session", "weekly"), account.windows.filter { it != wallet }.map { it.kind })
                val hidden = DisplayOptions(hiddenLimitItems = setOf(limitItemKey(account.provider, wallet)))
                assertFalse(dashboardLimitAccounts(listOf(account), hidden).single().windows.any { it.isCodexTopUp("codex") })
            }
            assertEquals(2L, codex.getValue("funded").resetCredits?.availableCount)
            for (name in listOf("omitted", "invalid")) {
                assertTrue(codex.getValue(name).windows.none { it.isCodexTopUp("codex") })
            }

            val antigravity = accounts.single { it.provider == "antigravity" }
            val label = "Claude/GPT 5-hour"
            val original = antigravity.windows.single { it.label == label }
            assertNull(original.usedPercent)
            assertFalse(requireNotNull(original.showMeter))
            val visible = dashboardLimitAccounts(listOf(antigravity), DisplayOptions()).single().windows
                .associateBy { it.label }
            val blocked = visible.getValue(label)
            assertEquals(100.0, blocked.usedPercent)
            assertEquals(0.0, blocked.remainingPercent)
            assertEquals(true, blocked.showMeter)
            assertEquals("", blocked.resetsAt)
            for (missing in listOf("Gemini 5-hour", "Gemini 4 Argon 5-hour")) {
                assertNull(visible.getValue(missing).remainingPercent)
                assertEquals(false, visible.getValue(missing).showMeter)
            }
            val weekly = antigravity.windows.single { it.label == "Claude/GPT weekly" }
            val hiddenWeekly = DisplayOptions(hiddenLimitItems = setOf(limitItemKey("antigravity", weekly)))
            assertEquals(blocked, dashboardLimitAccounts(listOf(antigravity), hiddenWeekly).single().windows.single { it.label == label })
        }
    }
}
