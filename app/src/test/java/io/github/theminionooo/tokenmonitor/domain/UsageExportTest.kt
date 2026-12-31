package io.github.theminionooo.tokenmonitor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageExportTest {
    private fun day(date: String, models: Map<String, HistoryAttribution>, known: Boolean = false) =
        HistoryPoint(date, 1, 0.0, perClient = mapOf("codex" to HistoryAttribution(12, 0.1)), perModel = models, tokenComponentsAvailable = known)

    @Test fun `tools use the desktop's columns`() {
        assertEquals("\uFEFFdate,tool,tokens,cost_usd\r\n2026-12-27,codex,12,0.1\r\n", usageCsv(listOf(day("2026-12-27T00:00", emptyMap())), UsageExport.Tools))
    }

    @Test fun `model rows split tokens only when the split is known`() {
        val rows = usageCsv(listOf(
            day("2026-12-26", mapOf("old" to HistoryAttribution(100, 1.0, unclassifiedTokens = 100), "input" to HistoryAttribution(70, 0.0))),
            day("2026-12-27", mapOf(
                "a,\"b\"" to HistoryAttribution(100, 0.00001, cacheReadTokens = 60, cacheWriteTokens = 10, outputTokens = 20),
                "part" to HistoryAttribution(100, 0.0, outputTokens = 20, unclassifiedTokens = 30),
                "broken" to HistoryAttribution(10, 0.0, outputTokens = 20),
            ), known = true),
        ), UsageExport.Models).removePrefix("\uFEFF").trimEnd().split("\r\n")
        assertEquals("date,model,input_tokens,output_tokens,cache_read_tokens,cache_write_tokens,unclassified_tokens,total_tokens,cost_usd", rows[0])
        assertEquals("2026-12-26,old,0,0,0,0,100,100,1", rows[1])
        assertEquals("2026-12-26,input,70,0,0,0,0,70,0", rows[2])
        assertEquals("2026-12-27,\"a,\"\"b\"\"\",10,20,60,10,0,100,0.00001", rows[3])
        assertEquals("2026-12-27,part,50,20,0,0,30,100,0", rows[4])
        assertEquals("2026-12-27,broken,0,0,0,0,10,10,0", rows[5])
        assertTrue(usageCsv(emptyList(), UsageExport.Models).endsWith("cost_usd\r\n"))
    }
}
