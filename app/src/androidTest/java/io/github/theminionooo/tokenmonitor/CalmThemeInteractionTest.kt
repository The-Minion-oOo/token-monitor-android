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
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.ui.*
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
}
