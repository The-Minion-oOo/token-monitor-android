package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.domain.AllTimeProjects
import androidx.compose.runtime.produceState
import io.github.theminionooo.tokenmonitor.domain.allTimeProjects
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.ui.live.LiveFlowPanel
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.TokenNumberAnimation
import io.github.theminionooo.tokenmonitor.domain.FixedRangePublication
import io.github.theminionooo.tokenmonitor.domain.FixedRangeTotals
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import kotlinx.coroutines.Dispatchers
import io.github.theminionooo.tokenmonitor.ui.recap.RecapInvite
import io.github.theminionooo.tokenmonitor.ui.recap.rememberRecapOffer
import io.github.theminionooo.tokenmonitor.ui.system.systemItems
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

/*
 * Routes the selected view to its screen and draws the total panel above every list.
 */
@Composable
internal fun DashboardContent(
    modifier: Modifier,
    state: HubRepositoryState,
    destination: DashboardDestination,
    period: DashboardPeriod,
    onChoose: (DashboardDestination) -> Unit,
    onRefresh: () -> Unit,
    homeReturnVisible: Boolean,
    serviceStatus: ServiceStatusState,
    displayOptions: DisplayOptions,
    onOpenServicePage: (String) -> Unit,
    modelFilter: String? = null,
    onClearModelFilter: () -> Unit = {},
    onOpenToolModels: (String) -> Unit = {},
    onHeaderTotal: (DashboardDestination, HeaderTotal?) -> Unit = { _, _ -> },
    onShowPeriod: (DashboardPeriod) -> Unit = {},
    homeNetwork: HomeNetworkRequest? = null,
    fixedRanges: Map<FixedRangePublication, List<FixedRangeTotals>> = emptyMap(),
    allTimeProjects: Map<String, List<io.github.theminionooo.tokenmonitor.domain.ProjectUsage>> = emptyMap(),
    onOpenRecap: ((String) -> Unit)? = null,
) {
    val snapshot = state.snapshot
    val showSessionTitles = LocalSessionTitles.current
    val hubMoved = LocalHubMove.current.shown
    if (snapshot == null) {
        EmptyDashboard(modifier, state.message, { onChoose(DashboardDestination.Settings) }, hasConnection = state.hasConnection, secretRejected = state.secretRejected, onRetry = onRefresh, homeNetwork = homeNetwork)
        return
    }
    val accountPresentation = state.limitAccountPresentation
        ?.takeIf { it.revision == snapshot.stats.limitAccountPresentationRevision }
    // Direct periods already have shared decoded data; no whole-snapshot comparison is needed.
    val names = LocalModelNames.current
    val date = if (period.statsKey == null) currentPresentationDate() else null
    val rawUsage = if (date == null) period.usage(snapshot) else {
        val input = period.historyInput(snapshot)
        val deviceHistory = if (fixedRanges.isEmpty()) null else ReferenceKey(snapshot.stats.devices)
        remember(input, period, date, fixedRanges, deviceHistory) {
            val history = period.rollingUsage(input, date)
            period.withFixedRangeAttribution(snapshot, history, date, fixedRanges)
        }
    }
    val rawUsageKey = ReferenceKey(rawUsage)
    val usage = remember(rawUsageKey, names) { names.usage(rawUsage) }
    val trendHistory = if (destination == DashboardDestination.Trends) rememberUsageHistory(snapshot, LocalModelNames.current) else null
    BackHandler(destination == DashboardDestination.Models && modelFilter != null) {
        onChoose(DashboardDestination.Tools)
    }
    val filteredTool = modelFilter.takeIf { destination == DashboardDestination.Models }
    val splitOllama = if (filteredTool == "ollama") remember(rawUsageKey, displayOptions.rankingMetric) {
        rawUsage.forTools(displayOptions.rankingMetric).takeIf { it.splitsOllama }?.usage
    } else null
    val spending = if (filteredTool != null && splitOllama == null) remember(rawUsageKey, period, filteredTool) {
        rawUsage.toolSpending(filteredTool, fromHistory = period.statsKey == null)
    } else null
    val modelUsage = if (filteredTool == null) usage else remember(rawUsageKey, filteredTool, names, displayOptions.rankingMetric) {
        val reported = rawUsage.modelsForTool(filteredTool)
        if (splitOllama == null) names.usage(reported) else {
            val combined = names.usage(reported.copy(
                totalTokens = splitOllama.clients.getValue("ollama"),
                costUsd = 0.0,
                unpricedTokens = 0,
                models = splitOllama.clientModels["ollama"].orEmpty(),
            ))
            // A direct model cost cannot describe a merged row that includes Codex usage.
            val movedModels = rawUsage.codexOllamaModels.keys.map(names::name)
            combined.copy(
                modelCosts = combined.modelCosts - movedModels,
                modelUnpricedTokens = combined.modelUnpricedTokens - movedModels,
            )
        }
    }
    val ollamaModelNote = if (splitOllama != null && rawUsage.codexOllamaModels.values.sum() < rawUsage.codexOllamaTokens) {
        appText(R.string.ui_ollama_codex_models_unreported, "The Hub does not identify models for all Ollama usage through Codex.")
    } else null
    val listState = rememberSaveable(destination, modelFilter, saver = LazyListState.Saver) { LazyListState() }
    // Once the big total scrolls off, the header carries a small copy of it.
    val totalScrolledAway by remember(listState) {
        derivedStateOf {
            // Most of the big number is out of sight; a short list can stop with a sliver of it still on screen.
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            listState.firstVisibleItemIndex > 0 || (first != null && first.index == 0 && listState.firstVisibleItemScrollOffset > first.size * 0.6f)
        }
    }
    val shownCost = if (filteredTool != null) spending?.costUsd else usage.costUsd
    val headerTotal = if (totalScrolledAway && destination.showsTotal) HeaderTotal(modelUsage.totalTokens,
        if (shownCost != null || modelUsage.unpricedTokens > 0) displayShortCost(shownCost ?: 0.0, modelUsage.unpricedTokens) else appText(R.string.ui_spending_cost_unavailable, "Cost not reported")) else null
    LaunchedEffect(destination, headerTotal) { onHeaderTotal(destination, headerTotal) }
    DisposableEffect(destination) { onDispose { onHeaderTotal(destination, null) } }
    var search by rememberSaveable(destination) { mutableStateOf("") }
    var sessionTool by rememberSaveable(destination) { mutableStateOf("") }
    var sessionSort by rememberSaveable { mutableStateOf(SessionSort.MostTokens) }
    val sessionTools = if (destination == DashboardDestination.Sessions) {
        remember(SessionToolInputs(usage.sessions)) { sessionToolIds(usage.sessions) }
    } else emptyList()
    val selectedSessionTool = sessionToolSelection(sessionTool, sessionTools)
    LaunchedEffect(selectedSessionTool) { if (sessionTool != selectedSessionTool) sessionTool = selectedSessionTool }
    val searchingSessions = search.isNotBlank() || selectedSessionTool.isNotEmpty()
    val rankedSessions = if (destination == DashboardDestination.Sessions) {
        val sessions = usage.sessions
        val evidence = HomeSessionInputs(snapshot.month.sessions, snapshot.today.sessions)
        var grouped by remember(state.activeProfileId, period) {
            mutableStateOf<List<SessionRow>?>(null, referentialEqualityPolicy())
        }
        LaunchedEffect(state.activeProfileId, period, SessionToolInputs(sessions), evidence) {
            grouped = withContext(Dispatchers.Default) { groupSessions(sessions, evidence.today + evidence.month) }
        }
        remember(ReferenceKey(grouped), selectedSessionTool, search, showSessionTitles, names, sessionSort) {
            grouped?.let { rows ->
                val filtered = filterSessionRows(rows, selectedSessionTool)
                val matches = searchSessionRows(filtered, searchingSessions, { it.matchesSearch(search, showSessionTitles, names) },
                    search, showSessionTitles, names)
                sortSessionRows(matches, sessionSort)
            }
        }
    } else null
    val listed = if (destination == DashboardDestination.Projects && period == DashboardPeriod.AllTime) {
        // These lists are paged because they are long, so joining them stays off the main thread.
        val joined by produceState<AllTimeProjects?>(null, ReferenceKey(snapshot.stats), allTimeProjects) {
            value = withContext(Dispatchers.Default) { snapshot.stats.allTimeProjects(allTimeProjects) }
        }
        joined ?: AllTimeProjects(usage.projects, !snapshot.stats.projectsIncomplete)
    } else null
    val pageProjects = listed?.projects ?: usage.projects
    val deviceLists = snapshot.stats.devices
    val sessionDevices by produceState(emptyMap<String, String>(), destination == DashboardDestination.Sessions, ReferenceKey(deviceLists)) {
        value = if (destination == DashboardDestination.Sessions) withContext(Dispatchers.Default) { sessionDeviceNames(deviceLists) } else emptyMap()
    }
    val recapOffer = if (destination == DashboardDestination.Home && onOpenRecap != null) rememberRecapOffer(snapshot, names) else null
    // The layered themes draw the chosen period under Home's total.
    val line = if (destination == DashboardDestination.Home && LocalPalette.current.depth != null) {
        val history = rememberUsageHistory(snapshot, LocalModelNames.current)
        val today = currentPresentationDate()
        remember(ReferenceKey(history), ReferenceKey(snapshot.history.monthly), snapshot.month.totalTokens, period, today) {
            history?.let { periodLine(period, it, snapshot.history.monthly, snapshot.month.totalTokens, today) }
        }
    } else null
    val pullState = rememberPullToRefreshState()
    CompositionLocalProvider(LocalSessionDevices provides sessionDevices) { PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = state.refreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = Recessed,
                color = Accent,
            )
        },
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp,
            bottom = FooterClearance + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(if (LocalPalette.current.depth == null && destination in listOf(DashboardDestination.Models, DashboardDestination.Projects, DashboardDestination.Tools)) 4.dp else 10.dp),
    ) {
        val showsTotal = destination.showsTotal
        if (showsTotal) item {
            TotalPanel(
                modelUsage,
                displayOptions.compactTokenTotal,
                reportedCost = shownCost,
                line = line?.let { it to periodLineLabel(period, it) },
            )
        }
        if (showsTotal && displayOptions.liveRateMode != io.github.theminionooo.tokenmonitor.data.storage.LiveRateMode.Off) item {
            LiveRatePanel(snapshot, displayOptions, state.streamActive, state.connectionUrl)
        }
        if (destination == DashboardDestination.Models && filteredTool != null) item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(appText(R.string.ui_1_s_models_93aed, "%1\$s · Models", filteredTool.displayName()), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearModelFilter) { Text(appText(R.string.ui_all_models_92372, "ALL MODELS")) }
                }
                val detail = appText(R.string.ui_usage_through_this_tool_in_the_selected_period_92a0a, "Usage through this tool in the selected period")
                Text(
                    when {
                        ollamaModelNote != null && modelUsage.models.isNotEmpty() -> ollamaModelNote
                        filteredTool == "codex" && usage.codexOllamaTokens > 0 -> includingOllama(detail)
                        else -> detail
                    },
                    color = Muted,
                    style = MaterialTheme.typography.labelSmall,
                )
                if (ollamaModelNote == null && period.statsKey == null && modelUsage.models.isNotEmpty() && modelUsage.models.values.sum() < modelUsage.totalTokens) {
                    Text(
                        appText(R.string.ui_model_detail_partial_range, "Model details cover only part of this period."),
                        color = Muted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                TextButton(onClick = { onChoose(DashboardDestination.Tools) }) { Text(appText(R.string.ui_back_to_tools_87019, "← Back to Tools")) }
            }
        }
        if (spending != null) item { ToolSpendingPanel(spending) }
        if (hubMoved) item { HubMovedNotice() }
        else if (state.message != null && !state.streamActive && state.message != hubReconnectingNotice()) item {
            if (homeNetwork != null) HomeNetworkNotice(homeNetwork) else StatusMessage(state.message, state.snapshot.stale)
        }
        if (destination != DashboardDestination.Home && homeReturnVisible && modelFilter == null) item { BackToHomeRow { onChoose(DashboardDestination.Home) } }
        if ((destination == DashboardDestination.Sessions && usage.sessions.isNotEmpty()) || (destination == DashboardDestination.Projects && pageProjects.isNotEmpty())) {
            item { CompactSearchField(search, { search = it }, if (destination == DashboardDestination.Sessions) {
                if (showSessionTitles) appText(R.string.ui_search_title_id_tool_model_or_project_63387, "Search title, ID, tool, model, or project") else appText(R.string.ui_search_id_tool_model_or_project_b45a9, "Search ID, tool, model, or project")
            } else appText(R.string.ui_search_project_id_or_tool_0bdf0, "Search project, ID, or tool")) }
        }
        if (destination == DashboardDestination.Models && (ollamaModelNote == null || modelUsage.models.isNotEmpty())) {
            item { CompactSearchField(search, { search = it }, appText(R.string.ui_search_models, "Search models")) }
        }
        if (destination == DashboardDestination.Sessions && usage.sessions.isNotEmpty()) {
            item {
                TactileSegmentedControl(
                    options = listOf(
                        appText(R.string.ui_session_sort_most_tokens, "Most tokens") to SessionSort.MostTokens,
                        appText(R.string.ui_session_sort_newest, "Newest") to SessionSort.Newest,
                    ),
                    selected = sessionSort,
                    onSelect = { sort ->
                        if (sort != sessionSort) {
                            sessionSort = sort
                            listState.requestScrollToItem(0)
                        }
                    },
                )
            }
        }
        if (destination == DashboardDestination.Sessions && sessionTools.size > 1) {
            item { SessionToolFilter(sessionTools, selectedSessionTool) { sessionTool = it } }
        }
        if (selectedSessionTool.isNotEmpty()) {
            item { SessionToolSubtotal(rawUsage, selectedSessionTool, fromHistory = period.statsKey == null) }
        }
        if (recapOffer != null && onOpenRecap != null) item { RecapInvite(recapOffer, onOpenRecap) }
        when (destination) {
            DashboardDestination.Home -> homeItems(snapshot, usage, period, displayOptions, onChoose, accountPresentation)
            DashboardDestination.Tools -> {
                val tools = usage.forTools(displayOptions.rankingMetric)
                breakdownItems(
                    displayOptions = displayOptions,
                    tokens = tools.usage.clients,
                    costs = tools.usage.clientCosts,
                    unpriced = tools.usage.clientUnpricedTokens,
                    cacheReads = tools.usage.clientCacheReads,
                    outputs = tools.usage.clientOutputs,
                    unclassified = tools.usage.clientUnclassifiedTokens,
                    onToolSelected = onOpenToolModels,
                    toolModels = tools.usage.clientModels,
                    emptyMessage = appText(R.string.ui_no_tool_activity_is_available_for_this_period_6ac2a, "No tool activity is available for this period."),
                    rankingMetric = displayOptions.rankingMetric,
                    codexIncludesOllama = tools.splitsOllama,
                )
            }
            DashboardDestination.Status -> statusItems(snapshot, state, serviceStatus, displayOptions.hiddenServices, onCheckNow = onRefresh, onOpenServicePage = onOpenServicePage)
            DashboardDestination.Devices -> deviceItems(snapshot.stats.devices, period, date)
            DashboardDestination.Models -> breakdownItems(
                tokens = modelUsage.models,
                costs = modelUsage.modelCosts,
                unpriced = modelUsage.modelUnpricedTokens,
                cacheReads = modelUsage.modelCacheReads,
                outputs = modelUsage.modelOutputs,
                unclassified = modelUsage.modelUnclassifiedTokens,
                emptyMessage = ollamaModelNote
                    ?: if (modelFilter != null) appText(R.string.ui_no_tool_to_model_breakdown_was_supplied_for_this_per_7d538, "No tool-to-model breakdown was supplied for this period.") else appText(R.string.ui_no_model_activity_is_available_for_this_period_34210, "No model activity is available for this period."),
                rankingMetric = displayOptions.rankingMetric,
                modelRows = true,
                showMissingCost = filteredTool != null,
                modelQuery = search,
            )
            DashboardDestination.Projects -> {
                val partial = listed?.complete == false
                val projects = pageProjects.filter { it.matchesSearch(search) }
                if (partial) {
                    item { MutedCopy(appText(R.string.ui_projects_all_time_incomplete,
                        "Some all-time project details are missing from the Hub snapshot.")) }
                }
                if (!partial || projects.isNotEmpty() || search.isNotBlank()) {
                    projectItems(projects, period, search.isNotBlank() && pageProjects.isNotEmpty(), pageProjects.isEmpty() && usage.totalTokens > 0, onShowPeriod)
                }
            }
            DashboardDestination.Sessions -> {
                if (rankedSessions == null) item {
                    MutedCopy(appText(R.string.ui_loading_sessions_31640, "Loading sessions…"))
                } else sessionItems(rankedSessions, period, searchingSessions && usage.sessions.isNotEmpty(), usage.sessions.isEmpty() && usage.totalTokens > 0, onShowPeriod)
            }
            DashboardDestination.Limits -> limitItems(snapshot, displayOptions, accountPresentation)
            DashboardDestination.Trends -> if (trendHistory == null) item { MutedCopy(appText(R.string.ui_loading_activity_4c959, "Loading activity…")) }
                else trendItems(snapshot, trendHistory, onOpenRecap)
            DashboardDestination.LiveFlow -> item { LiveFlowPanel(snapshot, state.streamActive, state.connectionUrl, onChoose) }
            DashboardDestination.System -> systemItems(snapshot, state.streamActive, state.connectionUrl)
            // The leaderboard is a page of its own, and Settings a screen.
            DashboardDestination.Leaderboard, DashboardDestination.Settings -> Unit
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
    } }
}

@Composable
internal fun TotalPanel(usage: UsagePeriod, compact: Boolean, reportedCost: Double? = usage.costUsd, line: Pair<PeriodLine, String>? = null) {
    // Digit roll changes only the glyphs that differ; Count up keeps the earlier counting total and cost.
    val roll = LocalTokenNumberAnimation.current == TokenNumberAnimation.Roll
    val tokens = if (roll) usage.totalTokens else rememberRollingValue(usage.totalTokens.toDouble()).roundToLong()
    val cost = if (roll) reportedCost ?: 0.0 else rememberRollingValue(reportedCost ?: 0.0)
    Column(modifier = Modifier.fillMaxWidth().layerCard().cardInset(horizontal = 16.dp, vertical = 12.dp).padding(vertical = 4.dp)) {
        Text(appText(R.string.ui_total_tokens_7ea54, "TOTAL TOKENS"), color = Muted, style = MaterialTheme.typography.labelMedium)
        RollingTokenText(
            value = tokens,
            text = if (compact) formatCompactTokens(tokens) else formatTokens(tokens),
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Medium),
            color = Ink,
            modifier = Modifier.padding(top = 5.dp),
            // The gaps above and below double as the room a rolling glyph fades into.
            fadeTop = 5.dp,
            fadeBottom = 4.dp,
            overflow = TextOverflow.Ellipsis,
        )
        val costText = if (reportedCost != null || usage.unpricedTokens > 0) displayUsageCost(cost, usage.unpricedTokens)
            else appText(R.string.ui_spending_cost_unavailable, "Cost not reported")
        Text(costText, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        line?.let { (drawn, label) -> PeriodLineChart(drawn, label) }
    }
}

@Composable
internal fun BackToHomeRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(painterResource(R.drawable.action_arrow_left), contentDescription = null, tint = Muted, modifier = Modifier.size(14.dp))
        Text(appText(R.string.ui_back_to_home_ce747, "Back to Home"), color = Muted, style = MaterialTheme.typography.labelMedium)
    }
}
