package io.github.theminionooo.tokenmonitor.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.theminionooo.tokenmonitor.BuildConfig
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.HubRepositoryState
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.LimitBarMetric
import io.github.theminionooo.tokenmonitor.data.storage.RankingMetric
import io.github.theminionooo.tokenmonitor.data.storage.TokenNumberAnimation
import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.LimitAccount
import io.github.theminionooo.tokenmonitor.domain.ProjectUsage
import io.github.theminionooo.tokenmonitor.domain.SessionUsage
import io.github.theminionooo.tokenmonitor.domain.ServiceHealth
import io.github.theminionooo.tokenmonitor.domain.ServiceProviderStatus
import io.github.theminionooo.tokenmonitor.domain.Subscription
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import java.time.LocalDate
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.max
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
) {
    val snapshot = state.snapshot
    val showSessionTitles = LocalSessionTitles.current
    if (snapshot == null) {
        EmptyDashboard(modifier, state.message, { onChoose(DashboardDestination.Settings) }, hasConnection = state.hasConnection)
        return
    }
    val accountPresentation = state.limitAccountPresentation
        ?.takeIf { it.revision == snapshot.stats.limitAccountPresentationRevision }
    // Direct periods already have shared decoded data; no whole-snapshot comparison is needed.
    val names = LocalModelNames.current
    val rawUsage = if (period.statsKey != null) period.usage(snapshot)
        else remember(snapshot, period) { period.usage(snapshot) }
    val aliasInputs = ModelAliasInputs(snapshot)
    val usage = remember(aliasInputs, period, names) { names.usage(rawUsage) }
    val trendHistory = if (destination == DashboardDestination.Trends) rememberUsageHistory(snapshot, LocalModelNames.current) else null
    BackHandler(destination == DashboardDestination.Models && modelFilter != null) {
        onChoose(DashboardDestination.Tools)
    }
    val filteredTool = modelFilter.takeIf { destination == DashboardDestination.Models }
    val spending = if (filteredTool != null) remember(aliasInputs, period, filteredTool) {
        rawUsage.toolSpending(filteredTool, fromHistory = period.statsKey == null)
    } else null
    val modelUsage = if (filteredTool == null) usage else remember(aliasInputs, period, filteredTool, names) {
        names.usage(rawUsage.modelsForTool(filteredTool))
    }
    val listState = rememberSaveable(destination, modelFilter, saver = LazyListState.Saver) { LazyListState() }
    var search by rememberSaveable(destination) { mutableStateOf("") }
    var sessionTool by rememberSaveable(destination) { mutableStateOf("") }
    var sessionSort by rememberSaveable { mutableStateOf(SessionSort.MostTokens) }
    val sessionTools = if (destination == DashboardDestination.Sessions) {
        remember(SessionToolInputs(usage.sessions)) { sessionToolIds(usage.sessions) }
    } else emptyList()
    val selectedSessionTool = sessionToolSelection(sessionTool, sessionTools)
    LaunchedEffect(selectedSessionTool) { if (sessionTool != selectedSessionTool) sessionTool = selectedSessionTool }
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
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
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (destination in listOf(DashboardDestination.Models, DashboardDestination.Projects, DashboardDestination.Tools)) 4.dp else 10.dp),
    ) {
        item {
            TotalPanel(
                if (spending != null) modelUsage else usage,
                displayOptions.compactTokenTotal,
                reportedCost = if (spending != null) spending.costUsd else usage.costUsd,
            )
        }
        if (displayOptions.liveRateMode != io.github.theminionooo.tokenmonitor.data.storage.LiveRateMode.Off) item {
            LiveRatePanel(snapshot, displayOptions, state.streamActive, state.connectionUrl)
        }
        if (destination == DashboardDestination.Models && filteredTool != null) item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(appText(R.string.ui_1_s_models_93aed, "%1\$s · Models", filteredTool.displayName()), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearModelFilter) { Text(appText(R.string.ui_all_models_92372, "ALL MODELS")) }
                }
                Text(appText(R.string.ui_usage_through_this_tool_in_the_selected_period_92a0a, "Usage through this tool in the selected period"), color = Muted, style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = { onChoose(DashboardDestination.Tools) }) { Text(appText(R.string.ui_back_to_tools_87019, "← Back to Tools")) }
            }
        }
        if (spending != null) item { ToolSpendingPanel(spending) }
        if (state.message != null && !state.streamActive) item { StatusMessage(state.message, state.snapshot.stale) }
        if (destination != DashboardDestination.Home && homeReturnVisible && modelFilter == null) item { BackToHomeRow { onChoose(DashboardDestination.Home) } }
        if (destination == DashboardDestination.Sessions || destination == DashboardDestination.Projects) {
            item { CompactSearchField(search, { search = it }, if (destination == DashboardDestination.Sessions) {
                if (showSessionTitles) appText(R.string.ui_search_title_id_tool_model_or_project_63387, "Search title, ID, tool, model, or project") else appText(R.string.ui_search_id_tool_model_or_project_b45a9, "Search ID, tool, model, or project")
            } else appText(R.string.ui_search_project_id_or_tool_0bdf0, "Search project, ID, or tool")) }
        }
        if (destination == DashboardDestination.Models) {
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
        when (destination) {
            DashboardDestination.Home -> homeItems(snapshot, usage, period, displayOptions, onChoose, accountPresentation)
            DashboardDestination.Tools -> breakdownItems(
                displayOptions = displayOptions,
                tokens = usage.clients,
                costs = usage.clientCosts,
                unpriced = usage.clientUnpricedTokens,
                cacheReads = usage.clientCacheReads,
                outputs = usage.clientOutputs,
                unclassified = usage.clientUnclassifiedTokens,
                onToolSelected = onOpenToolModels,
                emptyMessage = appText(R.string.ui_no_tool_activity_is_available_for_this_period_6ac2a, "No tool activity is available for this period."),
                rankingMetric = displayOptions.rankingMetric,
            )
            DashboardDestination.Status -> statusItems(snapshot, state, serviceStatus, onOpenServicePage)
            DashboardDestination.Devices -> deviceItems(snapshot.stats.devices, period)
            DashboardDestination.Models -> breakdownItems(
                tokens = modelUsage.models,
                costs = modelUsage.modelCosts,
                unpriced = modelUsage.modelUnpricedTokens,
                cacheReads = modelUsage.modelCacheReads,
                outputs = modelUsage.modelOutputs,
                unclassified = modelUsage.modelUnclassifiedTokens,
                emptyMessage = if (modelFilter != null) appText(R.string.ui_no_tool_to_model_breakdown_was_supplied_for_this_per_7d538, "No tool-to-model breakdown was supplied for this period.") else appText(R.string.ui_no_model_activity_is_available_for_this_period_34210, "No model activity is available for this period."),
                rankingMetric = displayOptions.rankingMetric,
                modelRows = true,
                showMissingCost = spending != null,
                modelQuery = search,
            )
            DashboardDestination.Projects -> {
                val partial = period == DashboardPeriod.AllTime && snapshot.stats.projectsIncomplete
                val projects = usage.projects.filter { it.matchesSearch(search) }
                if (partial) {
                    item { MutedCopy(appText(R.string.ui_projects_all_time_incomplete,
                        "Some all-time project details are missing from the Hub snapshot.")) }
                }
                if (!partial || projects.isNotEmpty() || search.isNotBlank()) {
                    projectItems(projects, period, search.isNotBlank())
                }
            }
            DashboardDestination.Sessions -> sessionItems(
                usage.sessions, period, search.isNotBlank() || selectedSessionTool.isNotEmpty(),
                evidence = snapshot.today.sessions + snapshot.month.sessions,
                matches = { it.matchesSearch(search, showSessionTitles, names) },
                query = search,
                toolFilter = selectedSessionTool,
                showTitles = showSessionTitles,
                names = names,
                sort = sessionSort,
            )
            DashboardDestination.Limits -> limitItems(snapshot, displayOptions, accountPresentation)
            DashboardDestination.Trends -> if (trendHistory == null) item { MutedCopy(appText(R.string.ui_loading_activity_4c959, "Loading activity…")) }
                else trendItems(snapshot, trendHistory)
            DashboardDestination.Settings -> Unit
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
    }
}

@Composable
internal fun TotalPanel(usage: UsagePeriod, compact: Boolean, reportedCost: Double? = usage.costUsd) {
    // Digit roll changes only the glyphs that differ; Count up keeps the earlier counting total and cost.
    val roll = LocalTokenNumberAnimation.current == TokenNumberAnimation.Roll
    val tokens = if (roll) usage.totalTokens else rememberRollingValue(usage.totalTokens.toDouble()).roundToLong()
    val cost = if (roll) reportedCost ?: 0.0 else rememberRollingValue(reportedCost ?: 0.0)
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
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
