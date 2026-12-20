package io.github.theminionooo.tokenmonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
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
import org.junit.Rule
import org.junit.Test

class HubOllamaToolsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun bothViewsShowTheReportedOllamaSplitAndCodexCost() {
        val stats = HubProtocolParser.decodeStats(
            """
            {"periods":{
              "today":{"totalTokens":120,"clients":{"codex":120},"clientCosts":{"codex":4},"clientModels":{"codex":{"local-model":45,"cloud-model":75}},"codexOllamaTokens":45},
              "month":{"totalTokens":250,"clients":{"codex":240,"ollama":10},"clientCosts":{"codex":4},"clientModels":{"ollama":{"direct-model":10}},"clientModelCosts":{"ollama":{"direct-model":0.25}},"codexOllamaTokens":90},
              "allTime":{"totalTokens":320,"clients":{"codex":320},"clientCosts":{"codex":4},"codexOllamaTokens":120}
            }}
            """.trimIndent(),
        )
        val snapshot = mutableStateOf(HubSnapshot(stats = stats))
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

        val missingModels = "The Hub does not identify models for the Codex portion of Ollama usage."
        for ((range, total) in listOf(DashboardPeriod.Today to "45", DashboardPeriod.Month to "100", DashboardPeriod.AllTime to "120")) {
            compose.runOnIdle {
                destination.value = DashboardDestination.Tools
                filteredTool.value = null
                period.value = range
            }
            compose.onNodeWithText("Ollama").performClick()
            compose.onNodeWithText("Ollama · Models").assertIsDisplayed()
            compose.onNodeWithText(total).assertIsDisplayed()
            compose.onNodeWithText("Cost not reported").assertIsDisplayed()
            compose.onNodeWithText(missingModels).assertIsDisplayed()
            compose.onNodeWithText("local-model").assertDoesNotExist()
            if (range == DashboardPeriod.Month) {
                compose.onNodeWithText("direct-model").assertIsDisplayed()
                compose.onNodeWithText("\$0.25").assertIsDisplayed()
            } else {
                compose.onNodeWithText("Search models").assertDoesNotExist()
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
    }
}
