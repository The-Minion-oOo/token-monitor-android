package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.limitItemKey
import io.github.theminionooo.tokenmonitor.domain.accountNameFor
import io.github.theminionooo.tokenmonitor.domain.StorageReading
import io.github.theminionooo.tokenmonitor.ui.SessionActivityState
import io.github.theminionooo.tokenmonitor.ui.dashboardLimitAccounts
import io.github.theminionooo.tokenmonitor.ui.formatWindowAmount
import io.github.theminionooo.tokenmonitor.ui.groupSessions
import io.github.theminionooo.tokenmonitor.ui.limitWindowTitle
import io.github.theminionooo.tokenmonitor.ui.providerLabel
import io.github.theminionooo.tokenmonitor.ui.quotaPercentLeft
import io.github.theminionooo.tokenmonitor.ui.sessionActivityState
import io.github.theminionooo.tokenmonitor.ui.tokenPassAmounts
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV118Test {
    @Test fun `stored responses carry drives, Vercel money, accounts and helpers`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.118.0/$it")).readText() }
    }

    @Test fun `released Hubs carry drives, Vercel money, accounts and helpers`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    @Test fun `drives that make no sense are left out and the computer stays`() {
        for (storage in listOf("null", "7", "{}", """{"total":0,"free":0}""", """{"total":5,"free":6}""", """{"total":5,"free":-1}""", """{"total":"5","free":1}""", """{"total":5}""")) {
            val row = HubProtocolParser.decodeSystemReadings("""{"devices":[{"deviceId":"desk","ram":1,"total":2,"ageMs":0,"storage":$storage}]}""", now = 0).single()
            assertNull(storage, row.storage)
        }
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val drives = HubProtocolParser.decodeSystemReadings(read(prefix + "v118-system.json"), now = 0).associate { it.deviceId to it.storage }
            assertEquals(mapOf("synthetic-v118-desk" to StorageReading(994_662_584_320.0, 380_184_330_240.0), "synthetic-v118-older" to null), drives)

            val stats = HubProtocolParser.decodeStats(read(prefix + "v118-stats.json"))
            val now = Instant.parse(stats.updatedAt).toEpochMilli()
            val accounts = stats.limits.providers
            // Two logins of one tool stay two accounts.
            assertEquals(setOf("first@example.com" to 75, "second@example.com" to 20),
                accounts.filter { it.provider == "antigravity" }.map { it.accountEmail to quotaPercentLeft(it.windows.single()) }.toSet())

            val shown = dashboardLimitAccounts(accounts, DisplayOptions()).filter { it.provider == "antigravity" }
            assertEquals(setOf("f***t@example.com", "s***d@example.com"), shown.map { accountNameFor(it.accountName, showEmails = false) }.toSet())
            assertEquals("One login needs no name", listOf(""), dashboardLimitAccounts(shown.take(1).map { it.copy(accountName = "") }, DisplayOptions()).map { it.accountName })
            assertEquals("The full email is shown once", listOf("", ""), dashboardLimitAccounts(accounts, DisplayOptions(showAccountEmails = true)).filter { it.provider == "antigravity" }.map { it.accountName })

            val (metered, open) = accounts.filter { it.provider == "vercel" }.sortedByDescending { it.windows.size }
            assertEquals("Vercel", metered.provider.providerLabel())
            assertEquals(listOf("5-hour" to 79, "Token Pass" to 72, "Gateway Credits" to null), metered.windows.map { limitWindowTitle(metered, it) to quotaPercentLeft(it) })
            assertEquals(listOf(null, "$3.60 / $5.00", null), metered.windows.map { tokenPassAmounts("vercel", it, showUsed = false) })
            assertEquals("$1.40 / $5.00", tokenPassAmounts("vercel", metered.windows[1], showUsed = true))
            assertEquals(listOf("$0.00", "-$2.50"), open.windows.map { formatWindowAmount(requireNotNull(it.remaining), it.currency) })
            assertEquals(listOf(null, null), open.windows.map { tokenPassAmounts("vercel", it, showUsed = false) })
            assertEquals("Each can be hidden by itself", 3, metered.windows.map { limitItemKey("vercel", it) }.toSet().size)

            val sessions = stats.periods.getValue("today").sessions
            val row = groupSessions(sessions.filter { it.client == "opencode" }).single()
            assertEquals("v118-parent", row.display.id)
            assertEquals(1, row.subagentCount)
            assertEquals(100L, row.totalTokens)

            val done = sessions.single { it.id == "v118-done" }
            assertEquals("idle", done.liveActivity?.state)
            assertEquals(SessionActivityState.Finished, sessionActivityState(done, now))
            assertEquals(SessionActivityState.Idle, sessionActivityState(done.copy(turnEnded = false), now))
            assertEquals(SessionActivityState.Running, sessionActivityState(done.copy(liveActivity = done.liveActivity?.copy(state = "running")), now))
        }
    }
}
