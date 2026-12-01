package io.github.theminionooo.tokenmonitor.data.protocol

import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV1021Test {
    @Test fun `stored Hub responses preserve Goose dates and the current shared title`() {
        checkResponses { path ->
            requireNotNull(javaClass.getResource("/protocol/v0.102.1/$path")).readText()
        }
    }

    @Test fun `released Node and Worker responses preserve Goose dates and the current shared title`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { path -> File(requireNotNull(directory), path).readText() }
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val usage = HubProtocolParser.decodeHistory(read(prefix + "v1021-history.json")).daily
                .mapNotNull { row -> row.perClient["goose"]?.let { LocalDate.parse(row.label) to it.tokens } }
                .sortedBy { it.first }
            assertEquals(listOf(1790L, 1000L), usage.map { it.second })
            assertEquals(usage[0].first.plusDays(1), usage[1].first)

            val shared = HubProtocolParser.decodeStats(read(prefix + "v1021-titles-shared.json"))
                .periods.getValue("today").sessions.single()
            val revoked = HubProtocolParser.decodeStats(read(prefix + "v1021-titles-revoked.json"))
                .periods.getValue("today").sessions.single()
            assertEquals("v1021-shared-session", shared.id)
            assertEquals("Synthetic title from the current pairing", shared.title)
            assertEquals(40L, shared.totalTokens)
            assertEquals(shared.id, revoked.id)
            assertEquals(shared.totalTokens, revoked.totalTokens)
            assertEquals("", revoked.title)
        }
    }
}
