package io.github.theminionooo.tokenmonitor

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences
import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.HubSubscriptions
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPeriod
import io.github.theminionooo.tokenmonitor.domain.LeaderboardProfile
import io.github.theminionooo.tokenmonitor.domain.LeaderboardSort
import io.github.theminionooo.tokenmonitor.domain.LeaderboardStanding
import io.github.theminionooo.tokenmonitor.domain.LeaderboardPerson
import io.github.theminionooo.tokenmonitor.domain.LeaderboardRow
import io.github.theminionooo.tokenmonitor.domain.LeaderboardShare
import io.github.theminionooo.tokenmonitor.domain.LimitAccount
import io.github.theminionooo.tokenmonitor.domain.Subscription
import io.github.theminionooo.tokenmonitor.ui.AppSheet
import io.github.theminionooo.tokenmonitor.ui.DashboardDestination
import io.github.theminionooo.tokenmonitor.ui.HelpSettings
import io.github.theminionooo.tokenmonitor.ui.HomeLimits
import io.github.theminionooo.tokenmonitor.ui.InterfaceTheme
import io.github.theminionooo.tokenmonitor.ui.LocalInteractionMotion
import io.github.theminionooo.tokenmonitor.ui.LocalNow
import io.github.theminionooo.tokenmonitor.ui.LocalPalette
import io.github.theminionooo.tokenmonitor.ui.Palette
import io.github.theminionooo.tokenmonitor.ui.SheetActions
import io.github.theminionooo.tokenmonitor.ui.SheetButton
import io.github.theminionooo.tokenmonitor.ui.SheetButtonKind
import io.github.theminionooo.tokenmonitor.ui.SubscriptionSummary
import io.github.theminionooo.tokenmonitor.ui.TrendFilterButton
import io.github.theminionooo.tokenmonitor.ui.TrendFilterDialog
import io.github.theminionooo.tokenmonitor.ui.WhatsNewDialog
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardActions
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardProfileState
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardScreen
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LeaderboardState
import io.github.theminionooo.tokenmonitor.ui.leaderboard.LocalLeaderboardPictures
import io.github.theminionooo.tokenmonitor.ui.live.LiveFlowPanel
import io.github.theminionooo.tokenmonitor.ui.tokenMonitorColors
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DesktopV115InteractionTest {
    @get:Rule val compose = createComposeRule()
    private val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val palette = Palette.from(InterfaceTheme.Light)
        MaterialTheme(colorScheme = tokenMonitorColors(palette)) {
            // No picture is fetched in a test.
            CompositionLocalProvider(LocalPalette provides palette, LocalInteractionMotion provides false, LocalNow provides now, LocalLeaderboardPictures provides false, content = content)
        }
    }

    private fun person(rank: Int) = LeaderboardPerson(rank.toLong(), "sample-$rank", "Person $rank")
    private fun row(rank: Int) = LeaderboardRow(person(rank), rank, 1_000_000L - rank, 2.0, listOf(LeaderboardShare("codex", 3), LeaderboardShare("claude", 1)))

    @Test fun theLeaderboardAsksFirstAndKeepsYourRowInView() {
        var state by mutableStateOf(LeaderboardState())
        var opened: LeaderboardPerson? = null
        var declined = 0
        show {
            LeaderboardScreen(state, LeaderboardActions(allow = {
                state = LeaderboardState(allowed = true, loaded = true, me = person(40), mine = row(40), rows = (1..50).map(::row), people = 50, builtAt = now)
            }, decline = { declined++ }, open = { opened = it }))
        }
        compose.onNodeWithText("leaderboard.javis-ai.com", substring = true).assertIsDisplayed()
        compose.onAllNodesWithText("Person 1").assertCountEquals(0)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Not now"))
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1, declined)
        compose.onNodeWithText("Show the leaderboard").performClick()
        compose.onNodeWithText("Person 1").assertIsDisplayed()
        // Far down the list, so it is pinned; once the list reaches it, it shows once.
        compose.onNodeWithText("Person 40").assertIsDisplayed()
        compose.onNodeWithText("YOU").assertIsDisplayed()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Person 42"))
        compose.waitForIdle()
        compose.onAllNodesWithText("Person 40").assertCountEquals(1)
        compose.onNodeWithText("Person 42").performClick()
        assertEquals(person(42), opened)
    }

    @Test fun searchAndProfilesLeaveTheRankingWhereItWas() {
        val ranking = LeaderboardState(allowed = true, loaded = true, more = true, rows = (1..50).map(::row), people = 120, builtAt = now)
        var state by mutableStateOf(ranking.copy(query = ""))
        var pages = 0
        show { LeaderboardScreen(state, LeaderboardActions(more = { pages++ }, open = { state = state.copy(profile = LeaderboardProfileState(it)) }, close = { state = state.copy(profile = null) })) }
        compose.waitForIdle()
        assertEquals("Search must not page through the ranking", 0, pages)
        state = ranking
        compose.waitForIdle()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Person 30"))
        compose.onNodeWithText("Person 30").performClick()
        compose.onNodeWithContentDescription("Back to the leaderboard").performClick()
        compose.onNodeWithText("Person 30").assertIsDisplayed()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Loading more…"))
        compose.waitForIdle()
        assertTrue("The end of the ranking asks for the next page", pages > 0)
    }

    @Test fun aProfileShowsAnotherPeriodAndTheListKeepsItsOwn() {
        val standings = mapOf(LeaderboardPeriod.Week to LeaderboardStanding(3, 8_000, 4.0, 50), LeaderboardPeriod.All to LeaderboardStanding(12, 90_000, 40.0, 70))
        val profile = LeaderboardProfile(person(3), mapOf(LeaderboardSort.Tokens to standings),
            mapOf(LeaderboardPeriod.Week to listOf(LeaderboardShare("codex", 8_000)), LeaderboardPeriod.All to listOf(LeaderboardShare("claude", 90_000))),
            emptyMap(), 5, 2, emptyMap(), null)
        val list = LeaderboardState(allowed = true, loaded = true, period = LeaderboardPeriod.Week, rows = (1..50).map(::row), people = 50, builtAt = now)
        var state by mutableStateOf(list.copy(profile = LeaderboardProfileState(person(3), LeaderboardPeriod.Week, profile, mapOf(LeaderboardPeriod.Week to (2..4).map(::row)))))
        show { LeaderboardScreen(state, LeaderboardActions(close = { state = state.copy(profile = null) }, choosePeriod = { state = state.copy(profile = state.profile!!.copy(period = it)) })) }
        compose.onNodeWithText("#3").assertIsDisplayed()
        compose.onNodeWithText("Codex").assertExists()
        compose.onNodeWithText("ahead of #4", substring = true).assertExists()
        compose.onNodeWithText("ALL").performClick()
        compose.onNodeWithText("#12").assertIsDisplayed()
        compose.onNodeWithText("Claude").assertExists()
        compose.onAllNodesWithText("ahead of", substring = true).assertCountEquals(0)
        compose.onNodeWithText("DAY").performClick()
        compose.onNodeWithText("Not ranked in this period.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to the leaderboard").performClick()
        compose.onNodeWithText("Person 1").assertIsDisplayed()
        assertEquals(LeaderboardPeriod.Week, state.period)
    }

    @Test fun liveFlowJoinsTheDeviceProjectAndSession() {
        val at = Instant.ofEpochMilli(now - 60_000)
        val session = """{"codex:one":{"client":"codex","sessionId":"one","title":"Pairing fix","projectLabel":"Phone app","totalTokens":1200,"lastUsedAt":"$at"}}"""
        val stats = """{"updatedAt":"$at","periods":{"today":{"totalTokens":1200,"sessions":$session},"month":{"sessions":$session}},
            "devices":[{"deviceId":"desk","hostname":"Workstation","updatedAt":"$at","periods":{"today":{"totalTokens":1200,"sessions":$session,"projects":{"phone app":{"label":"Phone app","tokens":1200}}}}}]}"""
        val snapshot = HubProtocolParser.decodeSnapshot("""{"ok":true,"role":"hub"}""", stats, null, null, null, now)
        var chosen: DashboardDestination? = null
        show { LiveFlowPanel(snapshot, active = true, source = "test") { chosen = it } }
        compose.waitUntil("the session is shown", 10_000) { compose.onAllNodesWithText("Pairing fix").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Workstation").assertIsDisplayed()
        compose.onNodeWithText("Phone app").performClick()
        assertEquals(DashboardDestination.Projects, chosen)
        compose.onNodeWithText("Running sessions: 1", substring = true).assertIsDisplayed()
    }

    @Test fun liveFlowNamesASubagentAndTheComputerItRunsOn() {
        val at = Instant.ofEpochMilli(now - 60_000)
        fun session(id: String, client: String, extra: String) = """"$client:$id":{"client":"$client","sessionId":"$id","title":"Work $id","projectLabel":"Phone app","totalTokens":1200,"lastUsedAt":"$at",$extra}"""
        val main = session("main", "codex", """"t3ThreadId":"thread-a"""")
        val far = session("far", "claude", """"t3ThreadId":"thread-b","t3ParentThreadId":"thread-a"""")
        fun device(id: String, name: String, rows: String) = """{"deviceId":"$id","hostname":"$name","updatedAt":"$at","periods":{"today":{"totalTokens":1200,"sessions":{$rows}}}}"""
        val stats = """{"updatedAt":"$at","periods":{"today":{"totalTokens":2400,"sessions":{$main,$far}},"month":{"sessions":{$main,$far}}},"devices":[${device("desk", "Workstation", main)},${device("lap", "Laptop", far)}]}"""
        val snapshot = HubProtocolParser.decodeSnapshot("""{"ok":true,"role":"hub"}""", stats, null, null, null, now)
        show { Column(Modifier.verticalScroll(rememberScrollState())) { LiveFlowPanel(snapshot, active = true, source = "test") {} } }
        compose.waitUntil("the subagent is shown", 10_000) { compose.onAllNodesWithText("Work far", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("1 SUBAGENT").assertExists()
        compose.onNodeWithText("1,200 · Laptop", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Running sessions: 1", substring = true).assertExists()
    }

    @Test fun theAppCarriesItsOwnReleaseNotes() {
        show { WhatsNewDialog {} }
        val current = "${BuildConfig.VERSION_NAME} r${BuildConfig.VERSION_CODE % 1000}"
        compose.waitUntil("the installed version is listed", 10_000) { compose.onAllNodesWithText(current).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Added").assertExists()
        compose.onNodeWithText("v0.114.0 r2").performScrollTo().performClick()
        compose.onNodeWithText("I added Recap", substring = true).assertExists()
        compose.onNodeWithText(current).performScrollTo().performClick()
        compose.onAllNodesWithText("Live Flow shows", substring = true).assertCountEquals(0)
    }

    @Test fun subscriptionsAddUpAndTrendsCanBeFiltered() {
        // The page reads the fixed clock above, so the real date would put a payment in its future.
        val today = Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val plan = Subscription("a", "claude", "Max", 10_000, "USD", today.minusMonths(2).toString(), "month", true)
        val point = HistoryPoint(today.toString(), 9, 1.0, perClient = mapOf("codex" to HistoryAttribution(6), "claude" to HistoryAttribution(3)))
        val snapshot = HubSnapshot(subscriptions = HubSubscriptions(entries = listOf(plan)))
        var chosen by mutableStateOf(emptyList<String>())
        show { Column {
            SubscriptionSummary(snapshot, DisplayOptions())
            TrendFilterButton(chosen, byModel = false) {}
            TrendFilterDialog(listOf(point), false, chosen, { chosen = it }) {}
        } }
        compose.waitUntil("the total is worked out", 10_000) { compose.onAllNodesWithText("$100.00").fetchSemanticsNodes().size == 2 }
        compose.onNodeWithText("ALL").performClick()
        compose.waitUntil("every payment is added up", 10_000) { compose.onAllNodesWithText("$300.00").fetchSemanticsNodes().size == 2 }
        compose.onNodeWithText("Payments: 3").assertExists()
        compose.onNodeWithText("Codex").performClick()
        compose.waitForIdle()
        assertEquals(listOf("codex"), chosen)
        compose.onNodeWithText("Showing: Codex").assertExists()
        compose.onNodeWithText("Show all").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Showing: All tools").assertExists()
    }

    @Test fun aSheetClosesEveryWayAndItsButtonsStackWhenTheyNeedRoom() {
        var closed by mutableStateOf(0)
        var open by mutableStateOf(true)
        var width by mutableStateOf(320.dp)
        var focused by mutableStateOf(false)
        show { Column {
            Box(Modifier.requiredWidth(width)) { SheetActions { SheetButton("Cancel", {}, SheetButtonKind.Plain); SheetButton("Confirm home network", {}) } }
            if (open) AppSheet("Sample", onDismiss = { closed++; open = false }) { focused = LocalWindowInfo.current.isWindowFocused; Text("Body") }
        } }
        fun reopen() { open = true; compose.onNodeWithText("Body").assertIsDisplayed() }
        compose.onNodeWithContentDescription("Close").performClick()
        compose.runOnIdle { assertEquals(1, closed) }
        reopen()
        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle { assertEquals(2, closed) }
        reopen()
        compose.onNodeWithText("Sample").performTouchInput { swipeDown(startY = centerY, endY = centerY + 900f, durationMillis = 200) }
        compose.runOnIdle { assertEquals("A swipe down closes it", 3, closed) }
        reopen()
        // The key goes to whichever window has the focus, which a slow device gives to the sheet late.
        compose.waitUntil("the sheet has the focus", 20_000) { focused }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitUntil("back closes it", 5_000) { closed == 4 }
        val cancel = { compose.onNodeWithText("Cancel").getUnclippedBoundsInRoot() }
        val confirm = { compose.onNodeWithText("Confirm home network").getUnclippedBoundsInRoot() }
        assertTrue("The long label needs its own line", confirm().bottom <= cancel().top)
        width = 700.dp
        compose.waitForIdle()
        assertEquals("With room they share a line", cancel().top, confirm().top)
    }

    @Test fun helpOpensTheGitHubForms() {
        val opened = mutableListOf<String>()
        val browser = object : UriHandler { override fun openUri(uri: String) { opened += uri } }
        show { CompositionLocalProvider(LocalUriHandler provides browser) { Column { HelpSettings(HubRepositoryState(connectionUrl = "https://private-marker.example.com"), DisplayOptions()) } } }
        compose.onNodeWithText("HELP AND FEEDBACK").performClick()
        compose.onNodeWithText("Preview diagnostic report").assertIsDisplayed()
        compose.onNodeWithText("Report a bug").performClick()
        compose.onNodeWithText("Suggest a feature").performClick()
        compose.runOnIdle {
            assertTrue(opened[0].contains("template=bug_report.yml"))
            assertTrue(opened[1].endsWith("template=feature_request.yml"))
            assertFalse("The Hub address stays on the phone", opened.any { "private-marker" in it })
        }
    }

    @Test fun homeShowsEveryLimitOnlyWhenAsked() {
        fun window(label: String) = """{"kind":"weekly","label":"$label","usedPercent":40,"remainingPercent":60}"""
        val accounts: List<LimitAccount> = HubProtocolParser.decodeStats("""{"limits":{"providers":[${listOf("codex", "claude", "copilot", "kiro").joinToString(",") {
            """{"provider":"$it","status":"ok","accountName":"$it@example.com","windows":[${window("One $it")},${window("Two $it")},${window("Three $it")}]}"""
        }}]}}""").limits.providers
        var options by mutableStateOf(DisplayOptions())
        show { HomeLimits(accounts, options) }
        compose.onAllNodesWithText("Three", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("One", substring = true).assertCountEquals(3)
        compose.onAllNodesWithText("codex@example.com", substring = true).assertCountEquals(0)
        compose.onNodeWithText("c***x@example.com", substring = true).assertExists()
        options = DisplayOptions(showEveryHomeLimit = true, showAccountEmails = true)
        compose.waitForIdle()
        compose.onAllNodesWithText("Three", substring = true).assertCountEquals(4)
        compose.onNodeWithText("codex@example.com", substring = true).assertExists()
    }

    @Test fun anUpgradeAddsTheNewViewsOnce() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val isolated = object : android.content.ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int) = super.getSharedPreferences("v115-$name", mode)
        }
        val saved = isolated.getSharedPreferences("display_preferences", Context.MODE_PRIVATE)
        try {
            saved.edit().clear().putString("visible_views", "Home,Limits,Tools").commit()
            val first = DisplayPreferences(isolated)
            assertEquals(listOf("Home", "Limits", "Tools", "Live Flow", "Leaderboard"), first.options.value.visibleViews)
            first.setViewVisible("Leaderboard", false)
            assertFalse("Leaderboard" in DisplayPreferences(isolated).options.value.visibleViews)
            assertTrue("Live Flow" in DisplayPreferences(isolated).options.value.visibleViews)
        } finally {
            saved.edit().clear().commit()
        }
    }
}
