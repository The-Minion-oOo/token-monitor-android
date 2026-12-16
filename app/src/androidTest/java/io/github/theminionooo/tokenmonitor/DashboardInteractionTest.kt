package io.github.theminionooo.tokenmonitor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.network.WireHubSnapshot
import io.github.theminionooo.tokenmonitor.data.network.serviceStatusProviders
import io.github.theminionooo.tokenmonitor.data.network.summarizeServiceProvider
import io.github.theminionooo.tokenmonitor.data.protocol.HubProtocolParser
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences
import io.github.theminionooo.tokenmonitor.data.storage.SnapshotCache
import io.github.theminionooo.tokenmonitor.domain.*
import io.github.theminionooo.tokenmonitor.ui.DisplaySettingsActions
import io.github.theminionooo.tokenmonitor.ui.*
import io.github.theminionooo.tokenmonitor.widget.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import android.view.View
import android.widget.FrameLayout
import android.content.ContextWrapper
import java.time.LocalDate
import java.time.ZoneId

class DashboardInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun yesterdayIsSecondInTheMonthMenuAndRestoresAcrossMidnight() {
        val zone = ZoneId.systemDefault()
        val midnight = LocalDate.of(2026, 3, 9).atStartOfDay(zone).toInstant().toEpochMilli()
        var now by mutableLongStateOf(midnight - 1)
        val snapshot = HubSnapshot(history = HubHistory(daily = listOf(
            HistoryPoint("2026-03-07", 710, 1.0),
            HistoryPoint("2026-03-08", 820, 2.0),
            HistoryPoint("2026-03-09", 930, 3.0),
        )))
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalInteractionMotion provides false, LocalNow provides now) {
                    DashboardScaffold(
                        state = HubRepositoryState(snapshot = snapshot),
                        destination = DashboardDestination.Tools,
                        form = ConnectionFormState(),
                        displayOptions = DisplayOptions(defaultPeriod = "Last7"),
                        serviceStatus = ServiceStatusState(),
                        onChoose = {}, onRefresh = {}, onSaveConnection = { _, _, _, _, _ -> },
                        displayActions = noDisplaySettingsActions, onDisconnect = {},
                        onOpenServicePage = {}, onOpenReleasePage = {}, discovery = HubDiscoveryState(), onFindHomeHub = {},
                    )
                }
            }
        }

        compose.onNodeWithText("7 DAYS").performClick()
        val labels = listOf("This month", "Yesterday", "This week", "Last 7 days", "Last 30 days")
        val positions = labels.map { label ->
            compose.onNodeWithText(label).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        }
        assertTrue(positions.zipWithNext().all { (first, second) -> first < second })
        compose.onNodeWithText("Yesterday").performClick()
        compose.onNodeWithText("YDAY").assertIsDisplayed()
        compose.onNodeWithText("710").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("YDAY").assertIsDisplayed()
        compose.runOnIdle { now = midnight }
        compose.onNodeWithText("820").assertIsDisplayed()
        compose.onNodeWithText("710").assertDoesNotExist()
    }

    @Test fun settingsCanSaveYesterdayAsTheDefaultUsageRange() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName.endsWith(".preview"))
        val preferenceFile = "yesterday_default_period_test"
        val isolated = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences(preferenceFile, mode)
        }
        try {
            isolated.getSharedPreferences(preferenceFile, 0).edit().putString("default_period", "Last30").commit()
            val store = DisplayPreferences(isolated)
            assertEquals("Last30", store.options.value.defaultPeriod)
            compose.setContent {
                val options by store.options.collectAsState()
                MaterialTheme {
                    CompositionLocalProvider(LocalInteractionMotion provides false) {
                        ConnectionScreen(
                            modifier = Modifier.fillMaxSize(), state = HubRepositoryState(hasConnection = true),
                            form = ConnectionFormState(), displayOptions = options, onSaveConnection = { _, _, _, _, _ -> },
                            displayActions = displaySettingsActions(store::setDefaultPeriod), onDisconnect = {},
                            onOpenReleasePage = {}, discovery = HubDiscoveryState(), onFindHomeHub = {},
                        )
                    }
                }
            }
            compose.onNodeWithText("MAIN DASHBOARD").performScrollTo().performClick()
            compose.onNodeWithText("YESTERDAY").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals("Yesterday", DisplayPreferences(isolated).options.value.defaultPeriod)
            }
        } finally {
            context.deleteSharedPreferences(preferenceFile)
        }
    }

    @Test fun devicesWithMissingAndRepeatedIdsAllRemainVisible() {
        val devices = HubProtocolParser.decodeDevices("""{"devices":[
            {"hostname":"Missing A"},{"hostname":"Missing B"},
            {"deviceId":"duplicate","hostname":"Repeated A"},{"deviceId":"duplicate","hostname":"Repeated B"}
        ]}""")
        compose.setContent {
            MaterialTheme { LazyColumn { deviceItems(devices, DashboardPeriod.Today) } }
        }
        for (name in listOf("Missing A", "Missing B", "Repeated A", "Repeated B")) {
            compose.onNodeWithText(name).assertExists()
        }
    }

    @Test fun codexTopUpBalancesAppearOnHomeAndLimitsAndFollowVisibility() {
        val accounts = releasedV108Limits().filter { it.provider == "codex" }.associateBy { it.accountName }
        var account by mutableStateOf(accounts.getValue("funded"))
        var options by mutableStateOf(DisplayOptions())
        compose.setContent {
            MaterialTheme {
                Column {
                    HomeLimits(listOf(account), options)
                    LimitAccountRow(dashboardLimitAccounts(listOf(account), options).single(), options)
                }
            }
        }

        compose.onAllNodesWithText("Top-up credits").assertCountEquals(2)
        compose.onAllNodesWithText("42.50").assertCountEquals(2)
        compose.runOnIdle { account = accounts.getValue("zero") }
        compose.onAllNodesWithText("0.00").assertCountEquals(2)

        compose.runOnIdle {
            val unlimited = accounts.getValue("unlimited")
            account = unlimited.copy(windows = unlimited.windows.filter { it.isCodexTopUp(unlimited.provider) })
        }
        compose.onAllNodesWithText("Unlimited").assertCountEquals(2)
        compose.runOnIdle {
            val key = io.github.theminionooo.tokenmonitor.data.storage.limitItemKey(account.provider, account.windows.single())
            options = DisplayOptions(hiddenLimitItems = setOf(key))
        }
        compose.onNodeWithText("Top-up credits").assertDoesNotExist()
        compose.onNodeWithText("Unlimited").assertDoesNotExist()
    }

    @Test fun antigravityShowsExhaustionOnlyForTheConfirmedBlockedFiveHourQuota() {
        val account = releasedV108Limits().single { it.provider == "antigravity" }
        val options = DisplayOptions()
        compose.setContent {
            MaterialTheme {
                LimitAccountRow(dashboardLimitAccounts(listOf(account), options).single(), options)
            }
        }

        // Two weekly caps are exhausted and only Claude/GPT has a confirmed five-hour block.
        compose.onAllNodesWithText("0% left").assertCountEquals(3)
        compose.onAllNodesWithText("Not reported").assertCountEquals(2)
        compose.onNodeWithText("25% left").assertIsDisplayed()
    }

    private fun releasedV108Limits(): List<LimitAccount> {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val wire = assets.open("protocol/v0.108.0/v108-limits.json").bufferedReader().use { it.readText() }
        return HubProtocolParser.decodeStats(wire).limits.providers
    }

    @Test fun headlessProjectAndCollectedAntigravityPlanAppearInTheDashboard() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val wire = assets.open("protocol/v0.107.0/v107-headless.json").bufferedReader().use { it.readText() }
        val stats = HubProtocolParser.decodeStats(wire)
        compose.setContent {
            MaterialTheme {
                Column {
                    ProjectUsageRow(stats.periods.getValue("today").projects.single(), 1f)
                    LimitAccountRow(stats.limits.providers.single(), DisplayOptions())
                }
            }
        }
        compose.onNodeWithText("Headless fixtures").assertIsDisplayed()
        compose.onNodeWithText("120").assertIsDisplayed()
        compose.onNodeWithText("Starter Quota", substring = true).assertIsDisplayed()
        compose.onNodeWithText("50% left").assertIsDisplayed()
    }

    @Test fun alibabaTeamShowsOnlyTheConfirmedCreditCycleReset() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val wire = assets.open("protocol/v0.106.0/v106-alibaba-team.json").bufferedReader().use { it.readText() }
        val stats = HubProtocolParser.decodeStats(wire)
        val now = java.time.Instant.parse(stats.limits.updatedAt).toEpochMilli()
        val options = DisplayOptions()
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalNow provides now) {
                    Column {
                        for (account in stats.limits.providers) {
                            LimitAccountRow(account, options)
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Bailian Team", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Model Studio Team", substring = true).assertIsDisplayed()
        compose.onAllNodesWithText("68% left").assertCountEquals(2)
        compose.onAllNodesWithText("Reset ", substring = true).assertCountEquals(1)
    }

    @Test fun sharedAntigravityCliPlanLabelAppearsAndClearsInHomeAndLimits() {
        fun reading(plan: String) = HubProtocolParser.decodeStats(
            """
            {"limits":{"providers":[
              {"provider":"antigravity","source":"cli","accountKey":"fixture","status":"ok","planLabel":"$plan",
               "windows":[{"kind":"weekly","label":"Gemini","remainingPercent":75}]}
            ]}}
            """.trimIndent()
        ).limits.providers.single()

        var account by mutableStateOf(reading("Google AI Pro"))
        val options = DisplayOptions()
        compose.setContent {
            MaterialTheme {
                Column {
                    HomeLimits(listOf(account), options)
                    LimitAccountRow(account, options)
                }
            }
        }
        compose.onAllNodesWithText("Google AI Pro", substring = true).assertCountEquals(2)
        compose.onAllNodesWithText("75% left").assertCountEquals(2)

        compose.runOnIdle { account = reading("") }
        compose.onNodeWithText("Google AI Pro", substring = true).assertDoesNotExist()
        compose.onAllNodesWithText("75% left").assertCountEquals(2)
    }

    @Test fun antigravityCliQuotaShowsUnavailableWithTheLastReportedValue() {
        var account by mutableStateOf(HubProtocolParser.decodeStats(
            """
            {"limits":{"providers":[
              {"provider":"antigravity","source":"cli","accountKey":"fixture","status":"ok",
               "windows":[{"kind":"weekly","label":"Gemini","remainingPercent":40}]}
            ]}}
            """.trimIndent()
        ).limits.providers.single())
        val options = DisplayOptions()
        compose.setContent {
            MaterialTheme {
                Column {
                    HomeLimits(listOf(account), options)
                    LimitAccountRow(account, options)
                }
            }
        }
        compose.onAllNodesWithText("40% left").assertCountEquals(2)
        compose.onNodeWithText("Unavailable").assertDoesNotExist()

        compose.runOnIdle { account = account.copy(status = "unavailable") }
        compose.onAllNodesWithText("Unavailable").assertCountEquals(2)
        compose.onAllNodesWithText("40% left").assertCountEquals(2)
    }

    @Test fun modelsSearchUsesDisplayedNamesAndKeepsPeriodTotals() {
        val usage = UsagePeriod(
            totalTokens = 6000, costUsd = 6.0,
            models = mapOf("gpt-example" to 4000L, "qwen-example" to 2000L),
        )
        val snapshot = HubSnapshot(stats = HubStats(periods = mapOf("today" to usage)))
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalInteractionMotion provides false,
                    LocalModelNames provides ModelNames(manual = mapOf("qwen-example" to "Local model"))) {
                    DashboardContent(Modifier.fillMaxSize(), HubRepositoryState(snapshot = snapshot),
                        DashboardDestination.Models, DashboardPeriod.Today, {}, {}, false,
                        ServiceStatusState(), DisplayOptions(compactTokenTotal = false), {})
                }
            }
        }
        val search = compose.onNodeWithContentDescription("Search models")
        compose.onNodeWithText("gpt-example").assertIsDisplayed()
        search.performTextReplacement("  LOCAL  ")
        compose.onNodeWithText("Local model").assertIsDisplayed()
        compose.onNodeWithText("gpt-example").assertDoesNotExist()
        compose.onNodeWithText("6,000").assertIsDisplayed()

        search.performTextReplacement("unknown")
        compose.onNodeWithText("No models match your search.").assertIsDisplayed()
        compose.onNodeWithText("6,000").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("gpt-example").assertIsDisplayed()
    }

    @Test fun sessionsShowReportedToolSubtotalAfterFiltering() {
        val codex = metricSession().copy(id = "shown-codex", client = "codex", totalTokens = 200)
        val hermes = codex.copy(id = "shown-hermes", client = "hermes", totalTokens = 25, costUsd = 0.02)
        val usage = UsagePeriod(
            totalTokens = 4000, costUsd = 4.0,
            clients = mapOf("codex" to 3000L, "hermes" to 1000L),
            clientCosts = mapOf("codex" to 3.0, "hermes" to 1.0),
            sessions = listOf(codex, hermes),
        )
        val snapshot = HubSnapshot(stats = HubStats(periods = mapOf("today" to usage)))
        compose.setContent {
            MaterialTheme {
                DashboardContent(Modifier.fillMaxSize(), HubRepositoryState(snapshot = snapshot),
                    DashboardDestination.Sessions, DashboardPeriod.Today, {}, {}, false,
                    ServiceStatusState(), DisplayOptions(), {})
            }
        }
        val title = "Hermes Agent subtotal"
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.onNode(hasText("Hermes Agent") and hasClickAction()).performClick()
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.onNodeWithText("1,000 · 25% of period tokens").assertIsDisplayed()
        compose.onNodeWithText("$1.00", substring = true).assertIsDisplayed()
        compose.onNodeWithText("All tools").performClick()
        compose.onNodeWithText(title).assertDoesNotExist()
    }

    @Test fun projectsLabelPartialAllTimeTotals() {
        var period by mutableStateOf(DashboardPeriod.Today)
        val snapshot = HubSnapshot(stats = HubStats(projectsIncomplete = true))
        compose.setContent {
            MaterialTheme {
                DashboardContent(Modifier.fillMaxSize(), HubRepositoryState(snapshot = snapshot),
                    DashboardDestination.Projects, period, {}, {}, false,
                    ServiceStatusState(), DisplayOptions(), {})
            }
        }
        val notice = "Some all-time project details are missing from the Hub snapshot."
        compose.onNodeWithText(notice).assertDoesNotExist()
        compose.runOnIdle { period = DashboardPeriod.AllTime }
        compose.onNodeWithText(notice).assertIsDisplayed()
    }

    @Test fun sessionsCanSwitchBetweenNewestAndMostTokens() {
        val newer = metricSession().copy(id = "small", title = "Recently active", client = "codex",
            totalTokens = 200, lastUsedAt = "2026-11-23T14:00:00Z")
        val older = newer.copy(id = "large", title = "Highest usage", totalTokens = 2000,
            lastUsedAt = "2026-11-22T14:00:00Z")
        val snapshot = HubSnapshot(stats = HubStats(periods = mapOf("today" to UsagePeriod(sessions = listOf(newer, older)))))
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalInteractionMotion provides false, LocalSessionTitles provides true) {
                    DashboardContent(Modifier.fillMaxSize(), HubRepositoryState(snapshot = snapshot),
                        DashboardDestination.Sessions, DashboardPeriod.Today, {}, {}, false,
                        ServiceStatusState(), DisplayOptions(), {})
                }
            }
        }
        fun rowTop(title: String) = compose.onNodeWithText(title).getUnclippedBoundsInRoot().top
        assertTrue(rowTop("Highest usage") < rowTop("Recently active"))
        compose.onNodeWithText("Newest").assertIsDisplayed().performClick()
        assertTrue(rowTop("Recently active") < rowTop("Highest usage"))
        compose.onNodeWithText("Most tokens").performClick()
        assertTrue(rowTop("Highest usage") < rowTop("Recently active"))
    }

    @Test fun miniMaxCodeFiltersModelsAndKeepsUntitledSessionFallback() {
        fun asset(name: String) = InstrumentationRegistry.getInstrumentation().context.assets
            .open("protocol/v0.66.0/$name").bufferedReader().use { it.readText() }
        val snapshot = HubProtocolParser.decodeSnapshot(asset("health.json"), asset("stats.json"),
            asset("devices.json"), asset("history.json"), asset("subscriptions.json"), 0)
        var destination by mutableStateOf(DashboardDestination.Tools)
        var modelFilter by mutableStateOf<String?>(null)
        var showTitles by mutableStateOf(true)
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalInteractionMotion provides false, LocalSessionTitles provides showTitles) {
            DashboardContent(Modifier.fillMaxSize(), HubRepositoryState(snapshot = snapshot), destination,
                DashboardPeriod.Today, { destination = it }, {}, false, ServiceStatusState(), DisplayOptions(), {},
                modelFilter = modelFilter,
                onOpenToolModels = { modelFilter = it; destination = DashboardDestination.Models })
        } } }
        compose.onNodeWithText("MiniMax Code").assertIsDisplayed().performClick()
        compose.onNodeWithText("MiniMax Code · Models").assertIsDisplayed()
        compose.onNodeWithText("minimax-m2.5").assertIsDisplayed()
        compose.onNodeWithText("claude-sonnet-4-5").assertDoesNotExist()
        compose.runOnIdle { destination = DashboardDestination.Sessions }
        compose.onNodeWithText("Example Project").assertIsDisplayed()
        compose.onNodeWithText("MiniMax Code · minimax-m2.5", substring = true).assertIsDisplayed()
        compose.runOnIdle { showTitles = false }
        compose.onNodeWithText("MiniMax Code · minimax-m2.5").assertIsDisplayed()
    }

    @Test fun antigravityShowsFreshHubActivityBetweenTokenUpdates() {
        val fixture = InstrumentationRegistry.getInstrumentation().context.assets
            .open("protocol/v0.99.0/v099-session.json").bufferedReader().use { it.readText() }
        val sessions = HubProtocolParser.decodeStats(fixture).periods.getValue("today").sessions
        val antigravity = sessions.single { it.client == "antigravity" }
        val observedAt = java.time.Instant.parse(requireNotNull(antigravity.liveActivity).observedAt).toEpochMilli()
        var now by mutableStateOf(observedAt)
        var showHome by mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalNow provides now, LocalInteractionMotion provides false) {
                    if (showHome) {
                        HomeSessionsModule(HomeSessionInputs(sessions, sessions)) {}
                    } else {
                        androidx.compose.foundation.lazy.LazyColumn { fixtureSessionItems(sessions, DashboardPeriod.Today) }
                    }
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Running", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Running", substring = true).assertIsDisplayed()
        compose.runOnIdle { showHome = false }
        compose.onNodeWithText("Running", substring = true).assertIsDisplayed()
        compose.runOnIdle { now += 30_000 }
        compose.onNodeWithText("Running", substring = true).assertDoesNotExist()
    }

    @Test fun antigravityContextShowsInHomeAndClearsInSessions() {
        fun sessions(file: String) = InstrumentationRegistry.getInstrumentation().context.assets
            .open("protocol/v0.100.0/$file.json").bufferedReader().use { it.readText() }
            .let(HubProtocolParser::decodeStats).periods.getValue("today").sessions

        var rows by mutableStateOf(sessions("v100-session").filter { it.contextWindow > 0 })
        val now = java.time.Instant.parse(rows.single().lastUsedAt).toEpochMilli()
        var showHome by mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalNow provides now, LocalInteractionMotion provides false) {
                    if (showHome) {
                        HomeSessionsModule(HomeSessionInputs(rows, rows)) {}
                    } else {
                        androidx.compose.foundation.lazy.LazyColumn { fixtureSessionItems(rows, DashboardPeriod.Today) }
                    }
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Context 75% left").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Context 75% left").assertIsDisplayed()
        compose.runOnIdle { showHome = false }
        compose.onNodeWithText("Context 25% used").assertIsDisplayed()
        compose.onNodeWithText("75% left").assertIsDisplayed()
        val cleared = sessions("v100-cleared-context")
        compose.runOnIdle { rows = cleared }
        compose.onNodeWithText("Context 25% used").assertDoesNotExist()
        compose.onNodeWithText("75% left").assertDoesNotExist()
    }

    @Test fun serviceStatusScrollsToBothMiniMaxRegionsAndOpensTheSelectedPage() {
        val providers = serviceStatusProviders.map { provider ->
            val body = if (provider.id == "minimax-intl") {
                """
                <feed xmlns="http://www.w3.org/2005/Atom"><entry>
                    <title>International API outage</title>
                    <updated>2026-12-04T10:00:00Z</updated>
                    <summary type="html">&lt;strong&gt;Status:&lt;/strong&gt; monitoring</summary>
                </entry></feed>
                """.trimIndent()
            } else {
                """{"status":{"indicator":"none"}}"""
            }
            summarizeServiceProvider(provider, body, 0)
        }
        val status = ServiceStatusState(snapshot = ServiceStatusSnapshot(providers, 0))
        var openedPage = ""
        compose.setContent {
            MaterialTheme {
                LazyColumn(Modifier.fillMaxSize().testTag("service-status")) {
                    statusItems(HubSnapshot(), HubRepositoryState(), status) { openedPage = it }
                }
            }
        }
        compose.onNodeWithText("Claude").assertIsDisplayed()
        val list = compose.onNodeWithTag("service-status")
        for ((label, page) in listOf(
            "MiniMax (China)" to "https://status.minimaxi.com",
            "MiniMax (International)" to "https://status.minimax.io",
        )) {
            list.performScrollToNode(hasText(label))
            compose.onNodeWithText(label).assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals(page, openedPage) }
        }
        list.performScrollToNode(hasText("International API outage"))
        compose.onNodeWithText("International API outage").assertIsDisplayed()
    }

    private fun metricSession() = SessionUsage("metrics", "Private planning title", "codex", "Example", 100, 1.0,
        listOf("gpt-6-sol"), 1, "", "2026-10-02T11:59:00Z",
        inputTokens = 20, outputTokens = 100, cacheReadTokens = 60, cacheWriteTokens = 20,
        timedOutputTokens = 80, timedDurationMs = 1000, promptCache = PromptCache("2026-10-02T11:59:00Z", 300),
        modelTokens = mapOf("gpt-6-sol" to 100), latestModel = "gpt-6-terra")

    @Test fun homeSessionsCanHideTitlesAndKeepCacheUsageAndSpeed() {
        val now = java.time.Instant.parse("2026-10-02T12:00:00Z").toEpochMilli()
        val snapshot = HubSnapshot(stats = HubStats(periods = mapOf("month" to UsagePeriod(sessions = listOf(metricSession())))))
        var showTitles by mutableStateOf(true)
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalNow provides now, LocalSessionTitles provides showTitles) {
            HomeSessionsModule(HomeSessionInputs(snapshot.month.sessions, snapshot.today.sessions)) {}
        } } }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Private planning title").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Private planning title").assertIsDisplayed()
        compose.onNodeWithText("gpt-6-terra +1", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Cache hit 60% · 80 tok/s").assertIsDisplayed()
        compose.onNodeWithText("Cache estimate", substring = true).assertDoesNotExist()
        compose.runOnIdle { showTitles = false }
        compose.onNodeWithText("Private planning title").assertDoesNotExist()
        compose.onNodeWithText("Codex · gpt-6-terra +1").assertIsDisplayed()
    }

    @Test fun sessionsUseTheSamePrivacyChoiceAndMetrics() {
        val now = java.time.Instant.parse("2026-10-02T12:00:00Z").toEpochMilli()
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalNow provides now, LocalSessionTitles provides false) {
            androidx.compose.foundation.lazy.LazyColumn { fixtureSessionItems(listOf(metricSession()), DashboardPeriod.Today) }
        } } }
        compose.onNodeWithText("Private planning title").assertDoesNotExist()
        compose.onNodeWithText("Codex · gpt-6-terra +1").assertIsDisplayed()
        compose.onNodeWithText("Cache hit 60% · 80 tok/s").assertIsDisplayed()
        compose.onNodeWithText("Cache estimate", substring = true).assertDoesNotExist()
    }

    @Test fun sessionTitlePreferenceDefaultsVisibleAndSurvivesReload() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName.endsWith(".preview"))
        val prefs = context.getSharedPreferences("display_preferences", android.content.Context.MODE_PRIVATE)
        val key = "show_session_titles"
        val existed = prefs.contains(key)
        val original = prefs.getBoolean(key, true)
        try {
            prefs.edit().remove(key).commit()
            val store = io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences(context)
            assertTrue(store.options.value.showSessionTitles)
            store.setShowSessionTitles(false)
            assertFalse(io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences(context).options.value.showSessionTitles)
        } finally {
            if (existed) prefs.edit().putBoolean(key, original).commit() else prefs.edit().remove(key).commit()
        }
    }

    @Test fun sessionsFromDifferentToolsMayShareAnId() {
        val first = SessionUsage("same-id", "Example Codex session", "codex", "", 42, 0.0, emptyList(), 0, "", "")
        val second = first.copy(client = "muse", title = "Example Muse session")
        compose.setContent {
            MaterialTheme { androidx.compose.foundation.lazy.LazyColumn {
                fixtureSessionItems(listOf(first, second), DashboardPeriod.Today)
            } }
        }
        compose.onNodeWithText("Example Codex session").assertIsDisplayed()
        compose.onNodeWithText("Example Muse session").assertIsDisplayed()
        compose.onNodeWithText("Example Codex session").performClick()
        compose.onAllNodesWithContentDescription("Collapse session details").assertCountEquals(1)
        compose.onAllNodesWithContentDescription("Expand session details").assertCountEquals(1)
    }

    @Test fun newHomeModuleDefaultsDoNotResetSavedLayouts() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName.endsWith(".preview"))
        val prefs = context.getSharedPreferences("display_preferences", android.content.Context.MODE_PRIVATE)
        val key = "visible_home_modules"
        val original = prefs.getString(key, null)
        try {
            prefs.edit().remove(key).commit()
            assertTrue("Sessions" in io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences(context).options.value.visibleHomeModules)
            prefs.edit().putString(key, "Devices,Tools,Limits").commit()
            val store = io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences(context)
            assertEquals(listOf("Devices", "Tools", "Limits"), store.options.value.visibleHomeModules)
            store.setHomeModuleVisible("Sessions", true)
            assertEquals(listOf("Devices", "Tools", "Limits", "Sessions"), store.options.value.visibleHomeModules)
            assertEquals(store.options.value.visibleHomeModules, io.github.theminionooo.tokenmonitor.data.storage.DisplayPreferences(context).options.value.visibleHomeModules)
        } finally {
            prefs.edit().putString(key, original).commit()
        }
    }

    @Test fun homeSessionsPreserveTitlesContextAndOpenSessions() {
        val now = java.time.Instant.parse("2026-09-30T12:00:00Z").toEpochMilli()
        val session = SessionUsage("sample", "fix a mixedCase bug", "muse", "Example", 42, 0.0, emptyList(), 0,
            "2026-09-30T11:55:00Z", "2026-09-30T11:59:00Z", contextTokens = 25, contextWindow = 100, turnEnded = false)
        val snapshot = HubSnapshot(stats = HubStats(periods = mapOf("month" to UsagePeriod(sessions = listOf(session)))))
        var chosen: DashboardDestination? = null
        compose.setContent {
            MaterialTheme { CompositionLocalProvider(LocalNow provides now) {
                HomeSessionsModule(HomeSessionInputs(snapshot.month.sessions, snapshot.today.sessions)) { chosen = it }
            } }
        }
        // Session grouping runs on Dispatchers.Default before the row is laid out.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onNodeWithText("fix a mixedCase bug").isDisplayed()
        }
        compose.onNodeWithText("fix a mixedCase bug").assertIsDisplayed()
        compose.onNodeWithText("1 running").assertIsDisplayed()
        compose.onNodeWithText("Context 75% left").assertIsDisplayed()
        compose.onNodeWithText("Muse Code · Running · 1m ago · Example").assertIsDisplayed()
        compose.onNodeWithText("SESSIONS").performClick()
        compose.runOnIdle { assertEquals(DashboardDestination.Sessions, chosen) }
    }

    @Test fun toolsOpenOnlyTheirOwnModelsWithMotion() = checkToolNavigation(true)

    @Test fun toolsOpenOnlyTheirOwnModelsWithoutMotion() = checkToolNavigation(false)

    private fun checkToolNavigation(motion: Boolean) {
        // Use distinct tool totals, model totals, and components so each assertion
        // identifies one value even when the breakdown is visible.
        val usage = UsagePeriod(
            totalTokens = 900,
            costUsd = 10.0,
            clients = mapOf("codex" to 200, "opencode" to 700),
            clientCosts = mapOf("codex" to 2.0, "opencode" to 8.0),
            clientOutputs = mapOf("codex" to 60, "opencode" to 80),
            models = mapOf("gpt-5" to 180, "gpt-4" to 650),
            clientModels = mapOf("codex" to mapOf("gpt-5" to 180), "opencode" to mapOf("gpt-4" to 650)),
        )
        compose.setContent {
            var destination by remember { mutableStateOf(DashboardDestination.Tools) }
            MaterialTheme { CompositionLocalProvider(LocalInteractionMotion provides motion) {
                DashboardScaffold(
                    state = HubRepositoryState(snapshot = HubSnapshot(stats = HubStats(periods = mapOf("today" to usage, "allTime" to usage)))),
                    destination = destination, form = ConnectionFormState(), displayOptions = DisplayOptions(), serviceStatus = ServiceStatusState(),
                    onChoose = { destination = it }, onRefresh = {}, onSaveConnection = { _, _, _, _, _ -> },
                    displayActions = noDisplaySettingsActions,
                    onDisconnect = {}, onOpenServicePage = {}, onOpenReleasePage = {}, discovery = HubDiscoveryState(), onFindHomeHub = {},
                )
            } }
        }
        compose.onNodeWithText("Codex").performClick()
        compose.onNodeWithText("Codex · Models").assertIsDisplayed()
        compose.onNodeWithText("gpt-5").assertIsDisplayed()
        compose.onNodeWithText("200").assertIsDisplayed()
        compose.onNodeWithText("180").assertIsDisplayed()
        compose.onNodeWithText("20% of known estimated cost").assertIsDisplayed()
        compose.onNodeWithText("60").assertIsDisplayed()
        compose.onNodeWithText("gpt-4").assertDoesNotExist()
        compose.onNodeWithText("900").assertDoesNotExist()
        compose.onNodeWithText("CLOSE").assertDoesNotExist()
        compose.onNodeWithText("TOTAL").performClick()
        compose.onNodeWithText("Codex · Models").assertIsDisplayed()
        compose.onNodeWithText("200").assertIsDisplayed()
        compose.onNodeWithText("180").assertIsDisplayed()
        compose.onNodeWithText("20% of known estimated cost").assertIsDisplayed()
        compose.onNodeWithText("60").assertIsDisplayed()
        compose.onNodeWithText("← Back to Tools").performClick()
        compose.onNodeWithText("OpenCode").performClick()
        compose.onNodeWithText("OpenCode · Models").assertIsDisplayed()
        compose.onNodeWithText("gpt-4").assertIsDisplayed()
        compose.onNodeWithText("gpt-5").assertDoesNotExist()
        compose.onNodeWithText("700").assertIsDisplayed()
        compose.onNodeWithText("650").assertIsDisplayed()
        compose.onNodeWithText("80% of known estimated cost").assertIsDisplayed()
        compose.onNodeWithText("80").assertIsDisplayed()
        compose.onNodeWithText("ALL MODELS").performClick()
        compose.onNodeWithText("900").assertIsDisplayed()
        compose.onNodeWithText("gpt-5").assertIsDisplayed()
        compose.onNodeWithText("gpt-4").assertIsDisplayed()
        compose.onNodeWithText("OpenCode · Models").assertDoesNotExist()
        compose.onNodeWithContentDescription("Choose view").performClick()
        compose.onNodeWithText("Tools").performClick()
        compose.onNodeWithText("Codex").performClick()
        compose.onNodeWithText("Codex · Models").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose view").performClick()
        compose.onAllNodesWithText("Models").onLast().performClick()
        compose.onNodeWithText("Codex · Models").assertDoesNotExist()
        compose.onNodeWithText("900").assertIsDisplayed()
        compose.onNodeWithText("gpt-4").assertIsDisplayed()
    }

    @Test fun heatmapOpensAccessibleDayDetailsAtLargeTextSize() {
        val history = listOf(HistoryPoint(LocalDate.now().toString(), 42, 0.12, perModel = mapOf("sample-model" to HistoryAttribution(42, 0.12))))
        compose.setContent {
            MaterialTheme { CompositionLocalProvider(LocalInteractionMotion provides false, LocalDensity provides Density(LocalDensity.current.density, 1.3f), LocalPalette provides Palette.from(InterfaceTheme.Porcelain)) {
                ActivityHeatmapGrid(buildActivityHeatmap(history), history)
            } }
        }
        compose.onNodeWithContentDescription("Activity heatmap. Open daily details or use the day navigation below.").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNodeWithText("sample-model").assertIsDisplayed().performClick()
        compose.onNodeWithText("42 tokens across 1 recorded day").assertIsDisplayed()
    }

    @Test fun heatmapNextStopsAtTodayAndNeverWraps() {
        val today = LocalDate.now()
        val history = listOf(HistoryPoint(today.toString(), 42, 0.12))
        compose.setContent { MaterialTheme { ActivityHeatmapGrid(buildActivityHeatmap(history), history) } }
        // The day bar's chevrons carry the old button labels for screen readers.
        compose.onNodeWithContentDescription("NEXT DAY").assertIsNotEnabled()
        compose.onNodeWithContentDescription("PREVIOUS").performClick()
        compose.onNodeWithContentDescription("NEXT DAY").assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("NEXT DAY").assertIsNotEnabled()
        compose.onNodeWithText("42 ·", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test fun streamCacheSurvivesDiskRoundTripAndWidgetUsesSavedData() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName.endsWith(".preview")) { "Run device tests with -PtokenMonitorPreview=true" }
        fun asset(name: String) = InstrumentationRegistry.getInstrumentation().context.assets.open("protocol/v0.54.0/$name").bufferedReader().use { it.readText() }
        val event = asset("stats-stream.sse").lineSequence().first { it.startsWith("data:") }.removePrefix("data:").trim()
        val cache = SnapshotCache(context)
        cache.save(WireHubSnapshot(asset("health.json"), event, asset("devices.json"), asset("history.json"), asset("subscriptions.json"), 1788513600000L))
        val restored = checkNotNull(cache.read())
        val snapshot = HubProtocolParser.decodeSnapshot(restored.health, restored.stats, restored.devices, restored.history, restored.subscriptions, restored.capturedAt, true)
        assertEquals(125430L, snapshot.today.totalTokens)
        compose.runOnUiThread {
            for (layout in WidgetLayout.entries) {
                val view = UsageWidgetProvider.render(context, snapshot, InterfaceTheme.Porcelain, layout).apply(context, FrameLayout(context))
                assertEquals(if (layout in listOf(WidgetLayout.Compact, WidgetLayout.Wide)) View.GONE else View.VISIBLE, view.findViewById<View>(R.id.widget_limits)?.visibility ?: View.GONE)
                assertEquals(if (layout == WidgetLayout.Large) View.VISIBLE else View.GONE, view.findViewById<View>(R.id.widget_chart)?.visibility ?: View.GONE)
            }
        }
        cache.clear()
    }
}

internal val noDisplaySettingsActions = displaySettingsActions()

private fun displaySettingsActions(onDefaultPeriodChange: (String) -> Unit = {}) = DisplaySettingsActions(
    onColorfulToolMarksChange = {},
    onCompactTokenTotalChange = {},
    onReduceMotionChange = {},
    onTextScaleChange = {},
    onThemeCodeChange = {},
    onFollowSystemThemeChange = {},
    onShowLiveIndicatorChange = {},
    onShowToolIconsChange = {},
    onRankingMetricChange = {},
    onShowLimitSourceChange = {},
    onShowAccountEmailsChange = {},
    onShowSessionTitlesChange = {},
    onLimitBarMetricChange = {},
    onDefaultPeriodChange = onDefaultPeriodChange,
    onViewVisibleChange = { _, _ -> },
    onHomeModuleVisibleChange = { _, _ -> },
    onMoveView = { _, _ -> },
    onMoveHomeModule = { _, _ -> },
    onTokenNumberAnimationChange = {},
    onHomeListCountChange = { _, _ -> },
)


internal fun androidx.compose.foundation.lazy.LazyListScope.fixtureSessionItems(
    sessions: List<SessionUsage>,
    period: DashboardPeriod,
) = sessionItems(sortSessionRows(groupSessions(sessions), SessionSort.MostTokens), period)
