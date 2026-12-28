package io.github.theminionooo.tokenmonitor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.ui.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import io.github.theminionooo.tokenmonitor.domain.PromptCache
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Draws real pages in the layered pair on a narrow phone, where a shadow or a tile could push text out. */
class CalmThemeInteractionTest {
    @get:Rule val compose = createComposeRule()
    private val captured = Instant.parse("2026-09-07T18:00:00Z").toEpochMilli()

    @Test fun calmPagesShowTheSameFactsByNightAndByDay() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        fun asset(name: String) = assets.open("showcase/$name.json").bufferedReader().use { it.readText() }
        val snapshot = HubProtocolParser.decodeSnapshot(asset("health"), asset("stats"), asset("devices"), asset("history"), asset("subscriptions"), captured, false)
        val state = HubRepositoryState(hasConnection = true, snapshot = snapshot, streamActive = true)
        var theme by mutableStateOf(InterfaceTheme.CalmDark)
        var destination by mutableStateOf(DashboardDestination.Home)
        compose.setContent {
            val palette = Palette.from(theme)
            MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
                CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false, LocalNow provides captured, LocalColorfulToolMarks provides true) {
                    Box(Modifier.requiredWidth(340.dp).requiredHeight(620.dp).pageBackground(palette).testTag("page")) {
                        DashboardScaffold(state = state, destination = destination, form = ConnectionFormState(), displayOptions = DisplayOptions(themeCode = theme.code), serviceStatus = ServiceStatusState(),
                            onChoose = { destination = it }, onRefresh = {}, onSaveConnection = { _, _, _, _, _ -> }, displayActions = noDisplaySettingsActions,
                            onDisconnect = {}, onOpenServicePage = {}, onOpenReleasePage = {}, discovery = HubDiscoveryState(), onFindHomeHub = {})
                    }
                }
            }
        }
        val facts = mapOf(DashboardDestination.Home to "MODELS", DashboardDestination.Tools to "Claude", DashboardDestination.Models to "gpt-5.6-sol",
            DashboardDestination.Trends to "TOKEN ACTIVITY", DashboardDestination.Settings to "APPEARANCE")
        for (next in listOf(InterfaceTheme.CalmDark, InterfaceTheme.CalmLight)) for ((page, fact) in facts) {
            compose.runOnIdle { theme = next; destination = page }
            var problem: Throwable? = null
            runCatching { compose.waitUntil(10_000) { runCatching {
                // Settings is a plain scrolling column; the other pages are lists.
                if (page == DashboardDestination.Settings) compose.onNodeWithText(fact).performScrollTo()
                else compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(fact))
            }.onFailure { problem = it }.isSuccess } }
                .onFailure { throw AssertionError("$page never showed $fact", problem) }
            compose.onAllNodesWithText(fact).onFirst().assertIsDisplayed()
            val pixels = compose.onNodeWithTag("page").captureToImage()
            assertTrue("$page was drawn", pixels.width > 0)
        }
    }

    @Test fun aSessionLinesUpAndKeepsItsWholeNameOnANarrowPhone() {
        val at = Instant.ofEpochMilli(captured - 300_000).toString()
        val title = "Garden Planner Android - Code Review"
        val session = SessionUsage("one", title, "claude", "Garden", 380_800_000, 190.0, listOf("claude-sonnet-4-5"), 9, at, at, contextTokens = 102_000, contextWindow = 200_000,
            inputTokens = 2, cacheReadTokens = 97, cacheWriteTokens = 1, outputTokens = 22_200, timedOutputTokens = 22_200, timedDurationMs = 200_000, promptCache = PromptCache(at, 3600))
        var onHome by mutableStateOf(true)
        compose.setContent {
            val palette = Palette.from(InterfaceTheme.CalmDark)
            MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
                // A 380 dp phone, less the page's edges. Its density is fixed too, because text widths round to whole pixels.
                CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false, LocalNow provides captured, LocalDensity provides Density(2.43f, 1f)) {
                    Box(Modifier.requiredWidth(352.dp)) {
                        if (onHome) HomeSessionsModule(HomeSessionInputs(listOf(session), listOf(session)), onChoose = {})
                        else SessionUsageRow(session, title, "Claude · claude-sonnet-4-5 · high", 1f)
                    }
                }
            }
        }
        fun layout(text: String): Pair<Float, TextLayoutResult> {
            val node = compose.onNode(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNode()
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
            return node.boundsInRoot.left to results.single()
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithText(title, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val (nameLeft, name) = layout(title)
        val (metricsLeft, metrics) = layout("min\u00A0left")
        assertEquals("The lines below start under the name", nameLeft, metricsLeft, 1f)
        assertFalse("The name is whole", name.hasVisualOverflow)
        // Every line starts with a whole part, never with the tail of one.
        val text = metrics.layoutInput.text.text
        for (line in 1 until metrics.lineCount) assertEquals("· ", text.substring(metrics.getLineStart(line) - 2, metrics.getLineStart(line)))
        compose.runOnIdle { onHome = false }
        compose.waitForIdle()
        assertFalse("The Sessions page shows it whole too", layout(title).second.hasVisualOverflow)
    }
}
