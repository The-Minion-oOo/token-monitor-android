package io.github.theminionooo.tokenmonitor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.domain.*
import io.github.theminionooo.tokenmonitor.ui.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class PresentationInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun ompTitlesAndPartialTimingKeepTheirMeaning() {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val wire = instrumentation.context.assets.open("protocol/v0.73.0/stats.json").bufferedReader().use { it.readText() }
        val snapshot = HubSnapshot(stats = io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser.decodeStats(wire))
        var destination by mutableStateOf(DashboardDestination.Sessions)
        var home by mutableStateOf(false)
        val palette = Palette.from(InterfaceTheme.Default)
        compose.setContent { MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false) {
                if (home) Column(Modifier.fillMaxSize().background(palette.shell)) { HomeSessionsModule(HomeSessionInputs(snapshot.month.sessions, snapshot.today.sessions)) {} }
                else DashboardContent(Modifier.fillMaxSize().background(palette.shell), HubRepositoryState(snapshot = snapshot), destination,
                    DashboardPeriod.Today, {}, {}, false, ServiceStatusState(), DisplayOptions(), {})
            }
        } }
        fun capture(name: String) {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            instrumentation.targetContext.openFileOutput(name, 0).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.onNodeWithText("A1: Sample task").assertIsDisplayed()
        compose.onNodeWithText("\uE0A0 A1: Sample task").assertDoesNotExist()
        compose.onAllNodesWithText("100 tok/s").assertCountEquals(2)
        compose.onNodeWithText("200 tok/s").assertDoesNotExist()
        capture("v073-sessions.png")
        compose.onNodeWithText("Sample conversation").performClick()
        compose.onNodeWithContentDescription("Collapse grouped sessions").assertExists()
        capture("v073-members.png")
        compose.runOnIdle { home = true }
        compose.onNodeWithText("A1: Sample task").assertIsDisplayed()
        capture("v073-home.png")
        compose.runOnIdle { home = false; destination = DashboardDestination.Limits }
        compose.onNodeWithText("87% left").assertIsDisplayed()
        compose.onNodeWithText("100% left").assertIsDisplayed()
        capture("v073-cursor.png")
    }

    @Test fun cursorIncludedUsageAndGroupedMetricsMatchDesktop() {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val wire = instrumentation.context.assets.open("protocol/v0.72.0/stats.json").bufferedReader().use { it.readText() }
        val snapshot = HubSnapshot(stats = io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser.decodeStats(wire))
        var destination by mutableStateOf(DashboardDestination.Limits)
        var home by mutableStateOf(false)
        val palette = Palette.from(InterfaceTheme.Default)
        compose.setContent { MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false) {
                if (home) Column(Modifier.fillMaxSize().background(palette.shell)) { HomeSessionsModule(HomeSessionInputs(snapshot.month.sessions, snapshot.today.sessions)) {} }
                else DashboardContent(Modifier.fillMaxSize().background(palette.shell), HubRepositoryState(snapshot = snapshot), destination,
                    DashboardPeriod.Today, {}, {}, false, ServiceStatusState(), DisplayOptions(), {})
            }
        } }
        fun capture(name: String) {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            instrumentation.targetContext.openFileOutput(name, 0).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.onAllNodesWithText("Weekly").assertCountEquals(2)
        compose.onNodeWithText("Monthly").assertIsDisplayed()
        compose.onNodeWithText("63% left").assertIsDisplayed()
        compose.onNodeWithText("Prepaid Balance").assertIsDisplayed()
        compose.onNodeWithText("$14.46").assertIsDisplayed()
        compose.onNodeWithText("14% left").assertDoesNotExist()
        capture("v072-cursor.png")
        compose.runOnIdle { destination = DashboardDestination.Sessions }
        compose.onNodeWithText("Sample conversation").assertIsDisplayed()
        compose.onNodeWithText("10 messages", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Cache hit 33% · 40 tok/s").assertIsDisplayed()
        capture("v072-sessions.png")
        compose.onNodeWithText("Sample conversation").performClick()
        compose.onNodeWithContentDescription("Collapse grouped sessions").assertExists()
        compose.onAllNodesWithText("Main session", substring = true, useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithText("Subagent", substring = true, useUnmergedTree = true).assertIsDisplayed()
        capture("v072-session-members.png")
        compose.runOnIdle { home = true }
        compose.onNodeWithText("Cache hit 33% · 40 tok/s").assertIsDisplayed()
        capture("v072-home-sessions.png")
    }

    @Test fun gooseAndNotionKeepTheirLabelsAndSeparateAllowances() {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val wire = instrumentation.context.assets.open("protocol/v0.71.0/stats.json").bufferedReader().use { it.readText() }
        val snapshot = HubSnapshot(stats = io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser.decodeStats(wire))
        var destination by mutableStateOf(DashboardDestination.Tools)
        val palette = Palette.from(InterfaceTheme.Default)
        compose.setContent { MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false) {
                DashboardContent(Modifier.fillMaxSize().background(palette.shell), HubRepositoryState(snapshot = snapshot), destination,
                    DashboardPeriod.Today, {}, {}, false, ServiceStatusState(), DisplayOptions(), {})
            }
        } }
        fun capture(name: String) {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            instrumentation.targetContext.openFileOutput(name, 0).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.onNodeWithText("Goose").assertIsDisplayed()
        capture("v071-goose.png")
        compose.runOnIdle { destination = DashboardDestination.Limits }
        compose.onAllNodesWithText("Notion AI").assertCountEquals(2)
        compose.onNodeWithText("Business", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Rolling").assertIsDisplayed()
        compose.onAllNodesWithText("Monthly").assertCountEquals(2)
        compose.onNodeWithText("75% left").assertIsDisplayed()
        compose.onNodeWithText("60% left").assertIsDisplayed()
        compose.onNodeWithText("90% left").assertIsDisplayed()
        capture("v071-notion.png")
        compose.onNodeWithText("Sign in again").performScrollTo().assertIsDisplayed()
        capture("v071-workbuddy.png")
    }

    @Test fun unpricedCostsAndObservedSessionsRemainExplicit() {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val wire = instrumentation.context.assets.open("protocol/v0.68.0/stats.json").bufferedReader().use { it.readText() }
        val snapshot = HubSnapshot(stats = io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser.decodeStats(wire))
        var destination by mutableStateOf(DashboardDestination.Tools)
        val palette = Palette.from(InterfaceTheme.Default)
        compose.setContent { MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false) {
                DashboardContent(Modifier.fillMaxSize().background(palette.shell), HubRepositoryState(snapshot = snapshot), destination,
                    DashboardPeriod.Today, {}, {}, false, ServiceStatusState(), DisplayOptions(), {})
            }
        } }
        fun capture(name: String) {
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            instrumentation.targetContext.openFileOutput(name, 0).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.onAllNodesWithText("$1.25 + 400 unpriced").assertCountEquals(2)
        compose.onAllNodesWithText("$1.25 + 400 unpriced")[1].assertIsDisplayed()
        capture("unpriced-tools.png")
        compose.runOnIdle { destination = DashboardDestination.Models }
        compose.onNodeWithText("— (400 unpriced)").assertIsDisplayed()
        capture("unpriced-models.png")
        compose.runOnIdle { destination = DashboardDestination.Sessions }
        compose.onNodeWithText("Dots · observed only").assertIsDisplayed()
        compose.onNodeWithText("— (400 unpriced)").assertIsDisplayed()
        capture("unpriced-sessions.png")
    }

    @Test fun mimoProductsRemainSeparateAndWalletIsNotAQuota() {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val wire = instrumentation.context.assets.open("protocol/v0.67.0/stats.json").bufferedReader().use { it.readText() }
        val snapshot = HubSnapshot(stats = io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser.decodeStats(wire))
        val (console, membership) = snapshot.stats.limits.providers
        val palette = Palette.from(InterfaceTheme.Default)
        compose.setContent { MaterialTheme(colorScheme = tokenMonitorColors(palette), typography = tokenMonitorTypography(1)) {
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false) {
            DashboardContent(Modifier.fillMaxSize().background(palette.shell), HubRepositoryState(snapshot = snapshot), DashboardDestination.Limits,
                DashboardPeriod.Today, {}, {}, false, ServiceStatusState(), DisplayOptions(), {})
        } } }
        compose.onNodeWithText("Console · Example account · Pay-as-you-go", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Desktop Membership · Example account · Pro", substring = true).assertIsDisplayed()
        compose.onNodeWithText("75% left").assertIsDisplayed()
        compose.onNodeWithText("¥42.00").assertIsDisplayed()
        compose.onNodeWithText("42% left").assertDoesNotExist()
        compose.onNodeWithText("Month spend", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Today spend (tracked)", substring = true).assertIsDisplayed()
        org.junit.Assert.assertNotEquals(limitAccountIdentity(console), limitAccountIdentity(membership))
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        instrumentation.targetContext.openFileOutput("mimo-products.png", 0).use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun sessionSearchRespectsTitlePrivacyAndCanBeCleared() {
        val session = SessionUsage("search-42", "Private planning title", "codex", "Example", 100, 0.0, listOf("gpt-6"), 1, "", "")
        val snapshot = HubSnapshot(stats = HubStats(periods = mapOf("month" to UsagePeriod(sessions = listOf(session)))))
        var titles by mutableStateOf(true)
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalSessionTitles provides titles, LocalInteractionMotion provides false) {
            DashboardContent(Modifier.fillMaxSize(), HubRepositoryState(snapshot = snapshot), DashboardDestination.Sessions,
                DashboardPeriod.Month, {}, {}, false, ServiceStatusState(), DisplayOptions(), {})
        } } }
        compose.onNode(hasSetTextAction()).performTextInput("planning")
        compose.onNodeWithText("Private planning title").assertIsDisplayed()
        compose.runOnIdle { titles = false }
        compose.onNodeWithText("No sessions match this search.").assertIsDisplayed()
        compose.onNodeWithText("Private planning title").assertDoesNotExist()
        compose.onNodeWithContentDescription("Clear search", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Codex · gpt-6").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("search-42")
        compose.onNodeWithText("Codex · gpt-6").assertIsDisplayed()
    }

    @Test fun segmentedControlsExposeTheirSelectionAtLargeTextSize() {
        compose.setContent { MaterialTheme {
            var selected by remember { mutableStateOf("first") }
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.3f), LocalInteractionMotion provides false) {
                ChoiceGroup(listOf("FIRST" to "first", "SECOND" to "second"), selected, { selected = it })
            }
        } }
        compose.onNodeWithText("FIRST").assertIsSelected()
        compose.onNodeWithText("SECOND").assertIsNotSelected().performClick().assertIsSelected()
        compose.onNodeWithText("FIRST").assertIsNotSelected()
    }

    @Test fun aDayWithUnpricedTokensMarksItsCostAsIncomplete() {
        val today = LocalDate.now()
        val history = listOf(HistoryPoint(today.toString(), tokens = 12_000, costUsd = 1.25, unpricedTokens = 4_000))
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalInteractionMotion provides false) {
                Column {
                    HomeActivity(buildActivityHeatmap(history, today), history)
                    ActivityHeatmapGrid(buildActivityHeatmap(history, today), history)
                }
            }
        } }
        // Once in Home's date row and once in the heatmap's own day bar.
        compose.onAllNodesWithText("$1.25 + ?", substring = true, useUnmergedTree = true).assertCountEquals(2)
    }

    @Test fun segmentedLabelsStayWholeAtTheLargestTextSize() {
        val ranges = listOf("7 DAYS", "30 DAYS", "90 DAYS", "1 YEAR", "ALL")
        var selected by mutableStateOf("ALL")
        val measured = mutableMapOf<String, Int>()
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f), LocalInteractionMotion provides false) {
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                ranges.forEach { measured[it] = measurer.measure(it, MaterialTheme.typography.labelMedium).size.width }
                androidx.compose.foundation.layout.Box(Modifier.width(320.dp)) {
                    ChoiceGroup(ranges.map { it to it }, selected, { selected = it })
                }
            }
        } }
        // The chosen range is scrolled into view, and no label is drawn narrower than its words.
        compose.onNodeWithText("ALL").assertIsDisplayed().assertIsSelected()
        ranges.forEach { range ->
            compose.onNodeWithText(range).performScrollTo().assertIsDisplayed()
            org.junit.Assert.assertTrue(range, compose.onNodeWithText(range).fetchSemanticsNode().size.width >= measured.getValue(range))
        }
        compose.onNodeWithText("7 DAYS").performScrollTo().performClick().assertIsSelected()
    }

    @Test fun bothTrendChartsDescribeMissingDaysAndPreserveRecordedTotals() {
        val start = LocalDate.of(2026, 10, 1)
        val trend = prepareTrends(listOf(HistoryPoint(start.toString(), 100, 0.0), HistoryPoint(start.plusDays(2).toString(), 200, 0.0)), false, start, start.plusDays(6))
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalInteractionMotion provides false) {
            Column {
                StackedTrendChart(trend, 178.dp)
                CandleTrendChart(trend, 178.dp)
            }
        } } }
        compose.onNodeWithContentDescription(trendChartDescription(trend, false)).assertIsDisplayed()
        compose.onNodeWithContentDescription(trendChartDescription(trend, true)).assertIsDisplayed()
    }
}
