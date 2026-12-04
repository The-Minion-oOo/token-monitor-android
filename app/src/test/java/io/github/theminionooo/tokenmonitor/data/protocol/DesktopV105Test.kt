package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.data.network.ServiceStatusFormat
import io.github.theminionooo.tokenmonitor.data.network.serviceStatusProviders
import io.github.theminionooo.tokenmonitor.data.network.summarizeServiceProvider
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV105Test {
    @Test fun `saved fixtures preserve independent MiniMax regional status`() {
        val fixture = requireNotNull(javaClass.getResource("/protocol/v0.105.0/v105-minimax-status.json"))
        checkMiniMaxStatuses(fixture.readText())
    }

    @Test fun `released desktop selectors and status summaries match Android`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned desktop contract harness", !directory.isNullOrBlank())
        checkMiniMaxStatuses(File(requireNotNull(directory), "v105-minimax-status.json").readText())
    }

    private fun checkMiniMaxStatuses(raw: String) {
        val cases = Json.parseToJsonElement(raw).jsonArray
        assertEquals(4, cases.size)
        for (entry in cases) {
            val row = entry.jsonObject
            val provider = serviceStatusProviders.single { it.id == row.getValue("id").jsonPrimitive.content }
            assertEquals(row.getValue("summaryUrl").jsonPrimitive.content, provider.summaryUrl)
            val format = if (row.getValue("format").jsonPrimitive.content == "atom-feed") {
                ServiceStatusFormat.Atom
            } else {
                ServiceStatusFormat.Statuspage
            }
            assertEquals(format, provider.format)
            val status = summarizeServiceProvider(provider, row.getValue("body").jsonPrimitive.content, 0L)
            assertEquals(row.getValue("health").jsonPrimitive.content, status.health.name.lowercase())
            assertEquals(row.getValue("description").jsonPrimitive.content, status.description)
            assertEquals(row.getValue("affectedComponents").jsonPrimitive.int, status.affectedComponents)
            assertEquals(row.getValue("incidentCount").jsonPrimitive.int, status.incidentCount)
            assertEquals(row.getValue("maintenanceCount").jsonPrimitive.int, status.maintenanceCount)
        }
    }
}
