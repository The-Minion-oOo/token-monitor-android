package io.github.theminionooo.tokenmonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.domain.FixedRangePublication
import io.github.theminionooo.tokenmonitor.domain.FixedRangeTotals
import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.ui.DashboardContent
import io.github.theminionooo.tokenmonitor.ui.DashboardDestination
import io.github.theminionooo.tokenmonitor.ui.DashboardPeriod
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.ServiceStatusState
import io.github.theminionooo.tokenmonitor.ui.tokenMonitorColors
import io.github.theminionooo.tokenmonitor.ui.tokenMonitorTypography
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test

class HubOllamaToolsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun bothViewsShowTheReportedOllamaSplitAndCodexCost() {
        val stats = HubProtocolParser.decodeStats(
            """
            {"periods":{
              "today":{"totalTokens":120,"clients":{"codex":120},"clientCosts":{"codex":4},"clientModels":{"codex":{"local-model":45,"cloud-model":75}},"codexOllamaTokens":45},
              "month":{"totalTokens":250,"clients":{"codex":240,"ollama":10},"clientCosts":{"codex":4},"clientModels":{"codex":{"direct-model":40,"cloud-model":200},"ollama":{"direct-model":5,"separate-model":5}},"clientModelCosts":{"ollama":{"direct-model":0.25,"separate-model":0.10}},"codexOllamaTokens":90,"codexOllamaModels":{"direct-model":40}},
              "allTime":{"totalTokens":320,"clients":{"codex":320},"clientCosts":{"codex":4},"clientModels":{"codex":{"local-model":120,"cloud-model":200}},"codexOllamaTokens":120,"codexOllamaModels":{"local-model":120}}
            }}
            """.trimIndent(),
        )
        val snapshot = mutableStateOf(HubSnapshot(stats = stats))
        val fixedRanges = mutableStateOf(emptyMap<FixedRangePublication, List<FixedRangeTotals>>())
        val period = mutableStateOf(DashboardPeriod.Today)
        val destination = mutableStateOf(DashboardDestination.Home)
        val filteredTool = mutableStateOf<String?>(null)
        val palette = Palette.from(InterfaceTheme.Default)
        compose.setContent {
            MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
                CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false) {
                    DashboardContent(
                        Modifier.fillMaxSize().background(palette.shell), HubRepositoryState(snapshot = snapshot.value),
                        destination.value, period.value, {}, {}, false,
                        ServiceStatusState(), DisplayOptions(), {},
                        modelFilter = filteredTool.value,
                        fixedRanges = fixedRanges.value,
                        onOpenToolModels = {
                            filteredTool.value = it
                            destination.value = DashboardDestination.Models
                        },
                    )
                }
            }
        }

        val toolsViews = listOf(DashboardDestination.Home, DashboardDestination.Tools)
        for (view in toolsViews) {
            for (range in DashboardPeriod.entries.filter { it.statsKey in stats.periods }) {
                compose.runOnIdle {
                    destination.value = view
                    period.value = range
                }
                compose.onNodeWithText("Ollama").assertIsDisplayed()
                compose.onNodeWithText("Codex").assertIsDisplayed()
                compose.onNodeWithText("\$4.00 · includes Ollama").assertIsDisplayed()
            }
        }

        compose.runOnIdle { period.value = DashboardPeriod.Today }
        compose.onNodeWithText("local-model 45").assertDoesNotExist()
        compose.onNodeWithText("Codex").performClick()
        compose.onNodeWithText("Usage through this tool in the selected period · includes Ollama").assertIsDisplayed()

        val missingModels = "The Hub does not identify models for all Ollama usage through Codex."
        for ((range, total) in listOf(DashboardPeriod.Today to "45", DashboardPeriod.Month to "100", DashboardPeriod.AllTime to "120")) {
            compose.runOnIdle {
                destination.value = DashboardDestination.Tools
                filteredTool.value = null
                period.value = range
            }
            compose.onNodeWithText("Ollama").performClick()
            compose.onNodeWithText("Ollama · Models").assertIsDisplayed()
            compose.onAllNodesWithText(total).onFirst().assertIsDisplayed()
            compose.onAllNodesWithText("Cost not reported").onFirst().assertIsDisplayed()
            compose.onNodeWithText("cloud-model").assertDoesNotExist()
            when (range) {
                DashboardPeriod.Today -> {
                    compose.onNodeWithText(missingModels).assertIsDisplayed()
                    compose.onNodeWithText("local-model").assertDoesNotExist()
                    compose.onNodeWithText("Search models").assertDoesNotExist()
                }
                DashboardPeriod.Month -> {
                    compose.onNodeWithText(missingModels).assertIsDisplayed()
                    compose.onNodeWithText("direct-model").assertIsDisplayed()
                    compose.onNodeWithText("45").assertIsDisplayed()
                    compose.onNodeWithText("\$0.25").assertDoesNotExist()
                    compose.onNodeWithText("\$0.10").assertIsDisplayed()
                }
                DashboardPeriod.AllTime -> {
                    compose.onNodeWithText(missingModels).assertDoesNotExist()
                    compose.onNodeWithText("local-model").assertIsDisplayed()
                }
                else -> error("Unexpected period")
            }
        }

        val legacyStats = HubProtocolParser.decodeStats(
            """{"periods":{"today":{"totalTokens":120,"clients":{"codex":120},"clientCosts":{"codex":4},"clientModels":{"codex":{"stock-model":120}}}}}""",
        )
        for (view in toolsViews) {
            compose.runOnIdle {
                snapshot.value = HubSnapshot(stats = legacyStats)
                period.value = DashboardPeriod.Today
                destination.value = view
                filteredTool.value = null
            }
            compose.onNodeWithText("Codex").assertIsDisplayed()
            compose.onNodeWithText("Ollama").assertDoesNotExist()
            compose.onNodeWithText("\$4.00").assertIsDisplayed()
        }
        compose.onNodeWithText("stock-model 120").assertIsDisplayed()

        val today = LocalDate.now()
        val liveDay = stats.periods.getValue("today").copy(codexOllamaModels = mapOf("local-model" to 45L))
        compose.runOnIdle {
            snapshot.value = HubSnapshot(
                stats = stats.copy(
                    updatedAt = today.atStartOfDay(ZoneId.systemDefault()).plusHours(12).toInstant().toString(),
                    periods = mapOf("today" to liveDay),
                ),
                history = HubHistory(daily = listOf(HistoryPoint(
                    today.minusDays(1).toString(), 80, 1.0,
                    perClient = mapOf("codex" to HistoryAttribution(80, 1.0)),
                    perModel = mapOf("historical-model" to HistoryAttribution(80, 1.0)),
                ))),
            )
            period.value = DashboardPeriod.Last7
        }
        compose.onNodeWithText("Ollama").performClick()
        compose.onNodeWithText("local-model").assertIsDisplayed()
        compose.onNodeWithText("historical-model").assertDoesNotExist()
        compose.runOnIdle {
            destination.value = DashboardDestination.Tools
            filteredTool.value = null
        }
        compose.onNodeWithText("Codex").performClick()
        compose.onNodeWithText("Model details cover only part of this period.").assertIsDisplayed()
        compose.runOnIdle {
            destination.value = DashboardDestination.Tools
            filteredTool.value = null
            period.value = DashboardPeriod.Yesterday
        }
        compose.onNodeWithText("Ollama").assertDoesNotExist()
        compose.onNodeWithText("Codex").performClick()
        compose.onNodeWithText("No tool-to-model breakdown was supplied for this period.").assertIsDisplayed()
        compose.runOnIdle { filteredTool.value = null }
        compose.onNodeWithText("historical-model").assertIsDisplayed()

        val day = today.minusDays(1)
        val old = snapshot.value
        val observed = old.stats.updatedAt
        val revisions = HubProtocolParser.decodeStats("""
            {"fixedRangeRevisions":{"desk":"fixture"},"devices":[{"deviceId":"desk","updatedAt":"$observed"}]}
        """.trimIndent())
        val publication = FixedRangePublication("desk", "fixture", observed)
        val index = HubProtocolParser.decodeFixedRangeIndex("""
            {"revision":"fixture","observedAt":"$observed","ranges":{"yesterday":{
              "start":"$day","end":"$day","totals":{"totalTokens":80,"clients":{"codex":80},
              "models":{"historical-model":80},"clientModels":{"codex":{"historical-model":80}},
              "codexOllamaTokens":35,"codexOllamaModels":{"historical-model":35}}
            }}}
        """.trimIndent(), publication)
        compose.runOnIdle {
            snapshot.value = old.copy(stats = old.stats.copy(
                devices = revisions.devices.map { it.copy(history = old.history) },
                fixedRangeRevisions = revisions.fixedRangeRevisions,
            ))
            fixedRanges.value = mapOf(publication to index)
            destination.value = DashboardDestination.Tools
        }
        compose.onNodeWithText("Ollama").performClick()
        compose.onNodeWithText("Ollama · Models").assertIsDisplayed()
        compose.onNodeWithText("historical-model").assertIsDisplayed()
        compose.onAllNodesWithText("35").onFirst().assertIsDisplayed()
    }
}
