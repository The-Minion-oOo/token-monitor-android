package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.ui.displayName
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV104Test {
    @Test fun `stored responses keep shared plans and updated usage attribution`() {
        checkResponses { path ->
            requireNotNull(javaClass.getResource("/protocol/v0.104.0/$path")).readText()
        }
    }

    @Test fun `released Node and Worker responses preserve shared plans and updated usage attribution`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        checkResponses { path -> File(requireNotNull(directory), path).readText() }
    }

    private fun checkResponses(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val plan = HubProtocolParser.decodeStats(read(prefix + "v104-plan.json"))
            val cleared = HubProtocolParser.decodeStats(read(prefix + "v104-plan-cleared.json"))
            val presentation = requireNotNull(decodeLimitAccountPresentation(read(prefix + "v104-account-presentation.json")))
            val accounts = presentation.applyNames(plan.limits.providers)
            val laptop = accounts.single { it.sourceDeviceId == "synthetic-v103-laptop" }
            assertEquals("Synthetic laptop", laptop.accountName)
            assertEquals("Google AI Pro", laptop.plan)
            assertEquals("", accounts.single { it.accountKey != laptop.accountKey }.plan)
            val reset = cleared.limits.providers.single { it.accountKey == laptop.accountKey }
            assertEquals("", reset.plan)
            assertEquals(laptop.windows, reset.windows)

            val periods = HubProtocolParser.decodeStats(read(prefix + "v104-usage.json")).periods
            val today = periods.getValue("today")
            val models = today.clientModels.getValue("antigravity")
            assertEquals(mapOf("gemini-4-neon" to 140L), models)
            assertEquals(100L, today.clients.getValue("devin"))
            val sessions = today.sessions.associateBy { it.id }
            assertEquals("Devin", sessions.getValue("v104-devin-cli").client.displayName())
            assertEquals(75L, sessions.getValue("v104-devin-cli").totalTokens)
            assertEquals(25L, sessions.getValue("v104-devin-desktop").totalTokens)
            val vibe = sessions.getValue("v104-vibe-dated")
            assertEquals(200L, vibe.totalTokens)
            assertEquals(100L, vibe.outputTokens)
            assertFalse(sessions.containsKey("v104-vibe-undated"))
            assertEquals(250L, periods.getValue("allTime").models.getValue("synthetic-v104-vibe-model"))

            val day = HubProtocolParser.decodeHistory(read(prefix + "v104-history.json")).daily.single()
            assertEquals(140L, day.perModel.getValue("gemini-4-neon").tokens)
            assertEquals(100L, day.perClient.getValue("devin").tokens)
            assertEquals(200L, day.perModel.getValue("synthetic-v104-vibe-model").tokens)
        }
    }
}
