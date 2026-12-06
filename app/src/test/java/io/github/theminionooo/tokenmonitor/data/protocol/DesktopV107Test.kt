package io.github.theminionooo.tokenmonitor.data.protocol

import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV107Test {
    @Test fun `stored responses preserve headless usage and the collected plan name`() {
        checkResponses { path ->
            requireNotNull(javaClass.getResource("/protocol/v0.107.0/$path")).readText()
        }
    }

    @Test fun `released Hubs preserve headless usage and the collected plan name`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { path -> File(requireNotNull(directory), path).readText() }
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val stats = HubProtocolParser.decodeStats(read(prefix + "v107-headless.json"))
            val today = stats.periods.getValue("today")
            val date = LocalDate.parse(today.sessions.single().lastUsedAt.take(10))
            val monthTokens = if (date.dayOfMonth == 1) 120L else 170L
            for ((period, expected) in listOf(today to 120L, stats.periods.getValue("month") to monthTokens)) {
                assertEquals(expected, period.totalTokens)
                val session = period.sessions.single()
                assertEquals("v107-codex", session.id)
                assertEquals("", session.title)
                assertEquals(expected, session.totalTokens)
                assertEquals("Headless fixtures", session.projectLabel)
                val project = period.projects.single()
                assertEquals("Headless fixtures", project.label)
                assertEquals(expected, project.totalTokens)
                assertEquals(mapOf("ernie-4.5-turbo" to expected), project.models)
            }

            val account = stats.limits.providers.single()
            assertEquals("antigravity", account.provider)
            assertEquals("Starter Quota", account.plan)
            assertEquals(50.0, account.windows.single().remainingPercent)
        }
    }
}
