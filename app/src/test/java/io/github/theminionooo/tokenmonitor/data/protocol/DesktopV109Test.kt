package io.github.theminionooo.tokenmonitor.data.protocol

import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV109Test {
    @Test fun `stored Node and Worker reads retain version two subscriptions and stale quotas`() {
        checkResponses { requireNotNull(javaClass.getResource("/protocol/v0.109.0/$it")).readText() }
    }

    @Test fun `released Hubs preserve subscriptions and incremental usage`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { File(requireNotNull(directory), it).readText() }
    }

    @Test fun `legacy binding still works while explicit unbinding hides old identity`() {
        val entries = HubProtocolParser.decodeSubscriptions("""
            {"subscriptions":[
                {"id":"legacy","provider":"codex","binding":{"profileName":"Example","accountEmail":"old@example.com"}},
                {"id":"unbound","provider":"codex","bindingMode":"none","customAccountName":"Studio",
                 "binding":{"profileName":"Old","accountEmail":"never@example.com"},
                 "periods":[{"startDate":"bad","amountMinor":0}]}
            ]}
        """.trimIndent()).entries
        assertEquals("Example", entries[0].binding.profileName)
        assertEquals("old@example.com", entries[0].binding.accountEmail)
        assertEquals("", entries[1].binding.accountEmail)
        assertEquals("", entries[1].binding.profileName)
        assertEquals("Studio", entries[1].customAccountName)
        assertTrue(entries.all { it.periods.isEmpty() })
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val doc = HubProtocolParser.decodeSubscriptions(read(prefix + "v109-subscriptions.json"))
            assertTrue(doc.updatedAt.isNotBlank())
            val service = doc.entries.single { it.id == "v109-service" }
            assertEquals("Example Service", service.customName)
            assertEquals("Studio", service.customAccountName)
            assertEquals("Plus", service.planName)
            assertEquals(14500L, service.amountMinor)
            assertEquals("TRY", service.currency)
            assertEquals(listOf("Plus", "Basic"), service.periods.map { it.planName })
            assertEquals("2026-03-01", service.periods.last().endDate)
            assertEquals(9500L, service.periods.last().amountMinor)
            val topUp = doc.entries.single { it.id == "v109-topup" }
            assertEquals("Workspace", topUp.customAccountName)
            assertEquals(listOf(42000L, 10000L), topUp.topUps.map { it.amountMinor })
            assertEquals(1000L, topUp.topUps.first().creditAmountMinor)
            assertEquals("USD", topUp.topUps.first().creditCurrency)
            assertNull(topUp.topUps.last().creditAmountMinor)

            val stats = HubProtocolParser.decodeStats(read(prefix + "v109-incremental.json"))
            assertEquals(11L, stats.devices.single().periods.getValue("allTime").totalTokens)
            val quota = stats.limits.providers.single()
            assertEquals("synthetic-v109-offline", quota.sourceDeviceId)
            assertTrue(quota.stale)
            assertEquals(75.0, quota.windows.single().remainingPercent)
        }
    }
}
