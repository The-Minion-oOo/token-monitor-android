package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.ui.formatWindowAmount
import io.github.theminionooo.tokenmonitor.ui.providerLabel
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV110Test {
    @Test fun `stored releases preserve provider quotas and device-local rollover`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.110.0/$it")).readText() }
    }

    @Test fun `released Node and Worker responses preserve quotas and rollover`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val accounts = HubProtocolParser.decodeStats(read(prefix + "v110-limits.json")).limits.providers
            assertEquals(3, accounts.size)
            val gemini = accounts.filter { it.provider == "gemini" }.associateBy { it.accountKey }
            assertEquals("Gemini", gemini.getValue("synthetic-gemini-one").provider.providerLabel())
            val first = gemini.getValue("synthetic-gemini-one").windows
            assertEquals(listOf("session", "weekly"), first.map { it.kind })
            assertEquals(listOf(100.0, 50.0), first.map { it.remainingPercent })
            assertEquals(listOf(80.0, 50.0),
                gemini.getValue("synthetic-gemini-two").windows.map { it.remainingPercent })

            val hermes = accounts.single { it.provider == "hermes" }
            assertEquals("Ultra", hermes.plan)
            assertEquals(listOf(75.0, 0.0), hermes.windows.filter { it.showMeter != false }.map { it.remainingPercent })
            val credits = hermes.windows.single { it.metric == "credits" }
            assertEquals(false, credits.showMeter)
            assertNull(credits.remainingPercent)
            assertEquals("USD", credits.currency)
            assertEquals("$1,234.50", formatWindowAmount(requireNotNull(credits.remaining), credits.currency))

            val before = HubProtocolParser.decodeStats(read(prefix + "v110-before-rollover.json")).devices.single()
            val after = HubProtocolParser.decodeStats(read(prefix + "v110-after-rollover.json")).devices.single()
            for (period in listOf("today", "month")) {
                assertEquals(55L, before.periods.getValue(period).totalTokens)
                assertEquals(7L, after.periods.getValue(period).totalTokens)
            }
            assertEquals(62L, after.periods.getValue("allTime").totalTokens)
        }
    }
}
