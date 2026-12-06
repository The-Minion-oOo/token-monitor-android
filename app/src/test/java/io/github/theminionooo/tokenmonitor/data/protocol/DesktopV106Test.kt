package io.github.theminionooo.tokenmonitor.data.protocol

import java.io.File
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV106Test {
    @Test fun `stored responses preserve plan quotas and confirmed Team resets`() {
        checkResponses { path ->
            requireNotNull(javaClass.getResource("/protocol/v0.106.0/$path")).readText()
        }
    }

    @Test fun `released Node and Worker preserve plan quotas and confirmed Team resets`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { path -> File(requireNotNull(directory), path).readText() }
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val team = HubProtocolParser.decodeStats(read(prefix + "v106-alibaba-team.json")).limits.providers
                .associateBy { it.region }
            assertEquals(setOf("cn", "intl"), team.keys)
            val confirmed = team.getValue("cn")
            val uncertain = team.getValue("intl")
            for (account in team.values) {
                assertEquals("alibaba", account.provider)
                assertEquals("ok", account.status)
                val quota = account.windows.single()
                assertEquals("token-plan-team", quota.productId)
                assertEquals(170_000.0, quota.remaining)
                assertEquals(250_000.0, quota.limit)
                assertEquals(68.0, quota.remainingPercent)
            }
            assertEquals(Instant.parse(confirmed.updatedAt).plus(Duration.ofDays(2)),
                Instant.parse(confirmed.windows.single().resetsAt))
            assertEquals("", uncertain.windows.single().resetsAt)

            val plans = HubProtocolParser.decodeStats(read(prefix + "volc-personal.json")).limits.providers
                .associateBy { it.accountName }
            assertEquals(setOf("Agent Plan", "Coding Plan"), plans.keys)
            val coding = plans.getValue("Coding Plan")
            assertEquals("ok", coding.status)
            assertEquals(listOf(100.0, 87.5, 0.0), coding.windows.map { it.remainingPercent })
            val unavailable = HubProtocolParser.decodeStats(read(prefix + "volc-unavailable.json")).limits.providers
                .associateBy { it.accountName }
            assertEquals("unavailable", unavailable.getValue("Coding Plan").status)
            assertTrue(unavailable.getValue("Coding Plan").windows.isEmpty())
            assertEquals(plans.getValue("Agent Plan").windows, unavailable.getValue("Agent Plan").windows)
            assertEquals("ok", unavailable.getValue("Agent Plan").status)
        }
    }
}
