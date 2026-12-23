package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.ui.limitAttention
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV103Test {
    @Test fun `stored responses keep Antigravity sign-in and retained quotas distinct`() {
        checkResponses { path ->
            requireNotNull(javaClass.getResource("/protocol/v0.103.0/$path")).readText()
        }
    }

    @Test fun `released Node and Worker responses preserve Antigravity quota sources and availability`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { path -> File(requireNotNull(directory), path).readText() }
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val signedOut = HubProtocolParser.decodeStats(read(prefix + "v103-antigravity-signed-out.json"))
                .limits.providers.single()
            assertEquals("antigravity", signedOut.provider)
            assertEquals("notConfigured", signedOut.status)
            assertTrue(signedOut.windows.isEmpty())

            val stats = HubProtocolParser.decodeStats(read(prefix + "v103-antigravity-quota.json"))
            val rows = stats.limits.providers.associateBy { it.sourceDeviceId }
            assertEquals(setOf("synthetic-v103-desktop", "synthetic-v103-laptop"), rows.keys)
            val retained = rows.getValue("synthetic-v103-desktop")
            val fresh = rows.getValue("synthetic-v103-laptop")
            assertNotEquals(retained.accountKey, fresh.accountKey)
            assertEquals(listOf("cli", "cli"), listOf(retained.source, fresh.source))
            assertEquals(listOf("", ""), listOf(retained.accountEmail, fresh.accountEmail))
            assertEquals("unavailable", retained.status)
            assertEquals("ok", fresh.status)
            assertEquals(0.0, retained.windows.single().remainingPercent)
            assertEquals(75.0, fresh.windows.single().remainingPercent)

            val now = Instant.parse(retained.updatedAt).toEpochMilli()
            assertEquals(Instant.ofEpochMilli(now).plusSeconds(86_400), Instant.parse(retained.windows.single().resetsAt))
            assertEquals(listOf("Antigravity: saved quota; refresh to confirm"), limitAttention(HubSnapshot(stats = stats), now).map { it.text })
        }
    }
}
