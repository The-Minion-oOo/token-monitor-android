package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.LimitBarMetric
import io.github.theminionooo.tokenmonitor.data.storage.RankingMetric
import io.github.theminionooo.tokenmonitor.domain.accountNameFor
import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.LimitAccount
import io.github.theminionooo.tokenmonitor.domain.LimitAccountPresentation
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import io.github.theminionooo.tokenmonitor.ui.system.HomeSystem

/*
 * The Home view: desktop-style usage, limits, sessions, devices and activity modules.
 */
internal fun LazyListScope.homeItems(
    snapshot: HubSnapshot,
    usage: UsagePeriod,
    period: DashboardPeriod,
    displayOptions: DisplayOptions,
    onChoose: (DashboardDestination) -> Unit,
    presentation: LimitAccountPresentation?,
) {
    displayOptions.visibleHomeModules.forEach { module ->
        when (module) {
            "Limits" -> item {
                val accounts = snapshot.stats.limits.providers.let { presentation?.applyNames(it) ?: it }
                val shown = homeLimitAccounts(accounts, displayOptions).size
                DesktopModule(appText(R.string.ui_limits_83fa9, "LIMITS"), DashboardDestination.Limits, onChoose,
                    meta = if (displayOptions.showEveryHomeLimit && shown > 1) appText(R.string.home_limit_accounts, "%1\$s accounts", shown) else null) {
                    HomeLimits(accounts, displayOptions)
                }
            }
            "Tools" -> item {
                DesktopModule(appText(R.string.ui_tools_9d0e5, "TOOLS"), DashboardDestination.Tools, onChoose) {
                    val tools = usage.forTools(displayOptions.rankingMetric)
                    HomeBreakdown(
                        tools.usage.clients, tools.usage.clientCosts, displayOptions.rankingMetric,
                        unpriced = tools.usage.clientUnpricedTokens, count = displayOptions.homeListCount("Tools"),
                        codexIncludesOllama = tools.splitsOllama,
                    )
                }
            }
            "Devices" -> item { DesktopModule(appText(R.string.ui_devices_51f4a, "DEVICES"), DashboardDestination.Devices, onChoose) { HomeDevices(snapshot.stats.devices, period = period, aggregateUsage = usage, count = displayOptions.homeListCount("Devices")) } }
            "Models" -> item { DesktopModule(appText(R.string.ui_models_441ba, "MODELS"), DashboardDestination.Models, onChoose) { HomeBreakdown(usage.models, usage.modelCosts, displayOptions.rankingMetric, modelRows = true, unpriced = usage.modelUnpricedTokens, count = displayOptions.homeListCount("Models")) } }
            "Sessions" -> if (period != DashboardPeriod.Yesterday) {
                item { HomeSessionsModule(HomeSessionInputs(snapshot.month.sessions, snapshot.today.sessions), displayOptions.homeListCount("Sessions"), onChoose) }
            }
            DisplayOptions.SYSTEM -> item {
                DesktopModule(displayLabel(DisplayOptions.SYSTEM).uppercase(AppLanguage.locale()), DashboardDestination.System, onChoose) { HomeSystem(snapshot) }
            }
            "Activity" -> item {
                val history = rememberUsageHistory(snapshot, LocalModelNames.current)
                val date = currentPresentationDate()
                val metric = if (displayOptions.homeActivityTokens) ActivityMetric.Tokens else ActivityMetric.Automatic
                val activity = remember(history, date, metric) { history?.let { buildActivityHeatmap(it, date, metric) } }
                DesktopModule(
                    title = appText(R.string.ui_activity_15c51, "ACTIVITY"),
                    destination = DashboardDestination.Trends,
                    onChoose = onChoose,
                    meta = snapshot.history.lifetimeActiveDays?.let {
                        appText(R.string.ui_lifetime_active_days, "Lifetime active days: %1\$s", it)
                    } ?: activity?.let {
                        appText(R.string.ui_1_s_active_day_2_s_e995e, "Active days: %1\$s", it.activeDays, if (it.activeDays == 1) "" else "s")
                    },
                ) {
                    if (activity == null || history == null) MutedCopy(appText(R.string.ui_loading_activity_4c959, "Loading activity…"))
                    else HomeActivity(activity, history)
                }
            }
        }
    }
}

/** A Home module header mirrors the desktop: title, optional meta, and the icon of the view it opens. */
@Composable
internal fun DesktopModule(
    title: String,
    destination: DashboardDestination,
    onChoose: (DashboardDestination) -> Unit,
    meta: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val depth = LocalPalette.current.depth
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .layerCard()
            .clickable(onClickLabel = appText(R.string.ui_open_1_s_416b5, "Open %1\$s", destination.displayTitle)) { onChoose(destination) }
            .then(if (depth == null) Modifier.padding(bottom = 12.dp) else Modifier.padding(horizontal = 14.dp, vertical = 13.dp)),
        verticalArrangement = Arrangement.spacedBy(if (depth == null) 7.dp else 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            meta?.let { Text(it, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            Spacer(Modifier.width(7.dp))
            Icon(painterResource(destination.iconRes()), contentDescription = null, tint = depth?.hue(destination.ordinal) ?: Muted, modifier = Modifier.size(if (depth == null) 13.dp else 16.dp))
        }
        content()
        RowDivider()
    }
}

/** The accounts Home lists, tightest first: every one with a reading when the setting asks for it, otherwise as many as chosen. */
internal fun homeLimitAccounts(accounts: List<LimitAccount>, displayOptions: DisplayOptions): List<LimitAccount> =
    prioritizeAvailableLimits(dashboardLimitAccounts(accounts, displayOptions)
        .filter { account -> account.windows.any { it.remainingPercent != null || it.usedPercent != null || it.remaining != null || limitReportedAmount(account.provider, it) != null || codexTopUpValue(account.provider, it) != null } })
        .let { if (displayOptions.showEveryHomeLimit) it else it.take(displayOptions.homeLimitAccounts) }

@Composable
internal fun HomeLimits(accounts: List<LimitAccount>, displayOptions: DisplayOptions) {
    val visible = homeLimitAccounts(accounts, displayOptions)
    val everyLimit = displayOptions.showEveryHomeLimit
    if (visible.isEmpty()) {
        MutedCopy(appText(R.string.ui_no_account_limits_available_9054f, "No account limits available"))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        visible.forEach { account ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                UpstreamToolMark(account.provider, if (LocalPalette.current.depth == null) Blue else accentFor(account.provider), size = 6.dp, limitProvider = true, tile = true)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                    Text(limitDisplayProvider(account).ifBlank { appText(R.string.ui_provider_7ceee, "Provider") }.providerLabel(), color = Ink, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val email = account.accountEmail.takeIf { displayOptions.showAccountEmails }.orEmpty()
                    val meta = listOf(account.productLabel, accountNameFor(account.accountName, displayOptions.showAccountEmails), account.plan, alibabaRegionLabel(account), email).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (account.hasUnavailableAntigravityCliQuota()) {
                    Spacer(Modifier.width(10.dp))
                    Text(limitStatusLabel(account.status, account.provider), color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            if (account.windows.isEmpty()) {
                MutedCopy(appText(R.string.ui_no_quota_windows_reported_e8041, "No quota windows reported"), modifier = Modifier.padding(start = if (LocalPalette.current.depth == null) 14.dp else 0.dp))
            } else {
                val (topUps, quotaWindows) = account.windows.partition { it.isCodexTopUp(account.provider) }
                for (windows in ((if (everyLimit) quotaWindows else quotaWindows.take(2)) + topUps).chunked(2)) {
                    Row(modifier = Modifier.padding(start = if (LocalPalette.current.depth == null) 14.dp else 0.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LimitColumnGap)) {
                        windows.forEachIndexed { index, window ->
                            if (index > 0) LimitColumnDivider()
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(limitWindowTitle(account, window), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f).padding(end = LimitLabelGap), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val remainingPercent = quotaRemainingPercent(window)
                                    val amount = codexTopUpValue(account.provider, window)
                                        ?: museAdditionalTokens(account, window)
                                        ?: limitQuotaCount(account, window, showUsed = false)
                                        ?: limitReportedAmount(account.provider, window)?.let { formatWindowAmount(it, window.currency) }
                                        ?: quotaPercentLeft(window)?.let { appText(R.string.ui_1_s_left_e96f9, "%1\$s%% left", it) }
                                        ?: window.remaining?.let { formatWindowAmount(it, window.currency) }
                                        ?: "—"
                                    // Like the desktop Home module, a nearly spent window is flagged in place.
                                    val risk = remainingPercent?.let { (1.0 - it / 100.0).toFloat() } ?: 0f
                                    val tone = quotaColor(risk)
                                    if (tone != Success) {
                                        StatusDot(tone, size = 5.dp)
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(amount, color = quotaTextColor(risk), style = MaterialTheme.typography.labelSmall)
                                }
                                // Home always reads what is left, so its bars do too.
                                if (everyLimit || LocalPalette.current.depth != null) LimitWindowMeter(account.provider, window, LimitBarMetric.Remaining)
                                formatBoundary(window.resetsAt, window.boundaryKind, LocalNow.current).takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeBreakdown(
    tokens: Map<String, Long>,
    costs: Map<String, Double>,
    rankingMetric: RankingMetric,
    modelRows: Boolean = false,
    unpriced: Map<String, Long> = emptyMap(),
    count: Int = 5,
    codexIncludesOllama: Boolean = false,
) {
    if (tokens.isEmpty()) {
        MutedCopy(appText(R.string.ui_no_activity_for_this_period_eeb25, "No activity for this period"))
        return
    }
    val shareStyle = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    val measurer = rememberTextMeasurer()
    val shareWidth = with(LocalDensity.current) {
        measurer.measure(formatPercent(100.0), style = shareStyle, maxLines = 1, softWrap = false).size.width.toDp()
    }
    // Rows keep their old pitch: the title/subtitle gap comes out of the space between rows.
    Column(verticalArrangement = Arrangement.spacedBy(10.dp - TitleSubtitleGap)) {
        val total = tokens.values.sum().coerceAtLeast(1L)
        val display = LocalDisplayOptions.current
        val entries = if (modelRows) tokens.entries.sortedByDescending { (name, value) -> if (rankingMetric == RankingMetric.Cost) costs[name] ?: 0.0 else value.toDouble() }
            else io.github.theminionooo.tokenmonitor.data.storage.orderedTools(tokens, costs, display.copy(rankingMetric = rankingMetric))
        entries.take(count.coerceIn(1, 50)).forEach { (name, count) ->
            HomeListRow(
                name = name,
                primary = formatCompactTokens(count, keepZeros = true),
                secondary = breakdownCostDetail(name, costs, unpriced, codexIncludesOllama).orEmpty(),
                upstreamName = name,
                modelRow = modelRows,
                share = (count.toDouble() / total).toFloat(),
                trailing = {
                    Text(
                        formatShare(count.toDouble() / total),
                        modifier = Modifier.padding(start = 8.dp).width(shareWidth),
                        color = Ink,
                        style = shareStyle,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.End,
                    )
                },
            )
        }
    }
}

@Composable
internal fun HomeDevices(devices: List<DeviceUsage>, period: DashboardPeriod, aggregateUsage: UsagePeriod, count: Int = 3) {
    if (devices.isEmpty()) {
        MutedCopy(appText(R.string.ui_no_devices_have_checked_in_759b6, "No devices have checked in"))
        return
    }
    val date = currentPresentationDate()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp - TitleSubtitleGap)) {
        devices.take(count.coerceIn(1, 50)).forEach { device ->
            val deviceUsage = period.usage(device, date)
            val deviceTokens = deviceUsage.totalTokens.takeIf { it > 0 }
                ?: if (devices.size == 1 && period != DashboardPeriod.Yesterday) aggregateUsage.totalTokens else 0L
            HomeListRow(
                name = device.hostname.ifBlank { device.id },
                primary = if (device.stale) appText(R.string.ui_stale_189cc, "Stale") else formatCompactTokens(deviceTokens),
                secondary = listOf(device.osName, if (device.stale) appText(R.string.ui_stale_189cc, "Stale") else appText(R.string.ui_synced_b2ef6, "Synced")).filter { it.isNotBlank() }.joinToString(" · "),
                color = if (device.stale) Muted else Blue,
                deviceKind = deviceMarkKind(device.deviceKind, device.platform),
                literalName = true,
            )
        }
    }
}

@Composable
internal fun HomeListRow(
    name: String,
    primary: String,
    secondary: String,
    color: Color = Blue,
    upstreamName: String? = null,
    modelRow: Boolean = false,
    literalName: Boolean = false,
    deviceKind: String? = null,
    /** Drawn as a bar in a layered theme. */
    share: Float? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (LocalPalette.current.depth != null) {
        LayeredHomeRow(name, primary, secondary, color, upstreamName, modelRow, literalName, deviceKind, share, trailing)
        return
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        when {
            deviceKind != null -> DeviceHardwareMark(deviceKind, color, size = 12.dp)
            upstreamName == null -> StatusDot(color, size = 8.dp)
            modelRow -> ModelMark(upstreamName, color, size = 8.dp)
            else -> UpstreamToolMark(upstreamName, color, size = 8.dp)
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
            Text(if (literalName || modelRow) name else name.displayName(), color = Ink, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (secondary.isNotBlank()) Text(secondary, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(primary, color = Ink, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        trailing?.invoke()
    }
}

/** The same facts with a tinted icon, and the share as a bar under the name. */
@Composable
private fun LayeredHomeRow(
    name: String, primary: String, secondary: String, color: Color, upstreamName: String?, modelRow: Boolean, literalName: Boolean, deviceKind: String?,
    share: Float?, trailing: (@Composable () -> Unit)?,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        when {
            deviceKind != null -> DeviceHardwareMark(deviceKind, color, size = 12.dp, tile = true)
            upstreamName == null -> StatusDot(color, size = 8.dp)
            modelRow -> ModelMark(upstreamName, accentFor(upstreamName), size = 8.dp, tile = true)
            else -> UpstreamToolMark(upstreamName, accentFor(upstreamName), size = 8.dp, tile = true)
        }
        // A dot row lines up with the plain lines below it and keeps their smaller name; a tile row has no such lines.
        val dot = deviceKind == null && upstreamName == null
        val nameStyle = if (dot) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
        Spacer(Modifier.width(if (dot) 8.dp else 11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (dot) TitleSubtitleGap else 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (literalName || modelRow) name else name.displayName(), color = Ink, style = nameStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(primary, color = Ink, style = nameStyle, fontWeight = FontWeight.SemiBold, maxLines = 1)
                trailing?.invoke()
            }
            if (share != null) UsageBar(share, accentFor(upstreamName ?: name))
            if (secondary.isNotBlank()) Text(secondary, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun HomeActivity(activity: ActivityHeatmap, history: List<HistoryPoint>) {
    val selection = rememberHeatmapDaySelection()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActivityHeatmapGrid(activity, history, selection, showDayBar = false)
        val recent = history.takeLast(45)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(appText(R.string.ui_trend_fbb1c, "TREND"), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(appText(R.string.ui_peak_1_s_4cd6d, "Peak %1\$s", formatCompactTokens(history.maxOfOrNull { it.tokens } ?: 0L)), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        val day = resolveHeatmapDay(activity, selection.selectedDate, currentPresentationDate())
        val marker = day.selected?.let { picked -> recent.indexOfFirst { it.label.take(10) == picked.date.toString() } }?.takeIf { it >= 0 }
        TrendChart(recent.map { it.tokens }, height = 70.dp, markerIndex = marker)
        if (recent.isNotEmpty()) {
            // The heatmap's day lives in the chart's date row, between its first and last dates, instead of a row of its own.
            TrendDayRow(
                first = shortDate(recent.first().label),
                last = shortDate(recent.last().label),
                day = day,
                point = day.selected?.let { picked -> history.firstOrNull { it.label.take(10) == picked.date.toString() } },
                isToday = day.selected?.date == currentPresentationDate(),
                onSelect = { selection.selectedDate = it },
                onDetails = { selection.detailDate = day.selected?.date?.toString() },
            )
        }
    }
}

@Composable
private fun TrendDayRow(
    first: String,
    last: String,
    day: HeatmapDay,
    point: HistoryPoint?,
    isToday: Boolean,
    onSelect: (String) -> Unit,
    onDetails: () -> Unit,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(first, color = Muted, style = MaterialTheme.typography.labelSmall)
        @Composable fun Chevron(target: ActivityHeatmapCell?, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) =
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .clickable(enabled = target != null, role = androidx.compose.ui.semantics.Role.Button) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
                        target?.let { onSelect(it.date.toString()) }
                    }
                    .semantics { contentDescription = description },
            ) { Icon(icon, contentDescription = null, tint = if (target != null) Ink else Muted.copy(alpha = 0.38f), modifier = Modifier.size(18.dp)) }
        // ‹ day › is one centred group that takes all the room between the first and last dates.
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Chevron(day.previous, appText(R.string.ui_previous_049a5, "PREVIOUS"), Icons.AutoMirrored.Outlined.KeyboardArrowLeft)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false).clip(MaterialTheme.shapes.small)
                .clickable(enabled = day.selected != null, onClickLabel = appText(R.string.ui_details_91204, "DETAILS"), onClick = onDetails)
                .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            day.selected?.let { picked ->
                Text(picked.date.format(monthDayFormat), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (isToday) {
                    Spacer(Modifier.width(5.dp))
                    Text(appText(R.string.label_today, "Today"), color = Accent, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        modifier = Modifier.border(1.dp, Accent.copy(alpha = 0.5f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(point?.let { "${formatCompactTokens(it.tokens)} · ${displayShortCost(it.costUsd, it.unpricedTokens)}" } ?: appText(R.string.ui_no_recorded_usage_59dec, "No recorded usage"),
                    color = if (point != null) Ink else Muted, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Chevron(day.next, appText(R.string.ui_next_day_788b4, "NEXT DAY"), Icons.AutoMirrored.Outlined.KeyboardArrowRight)
        }
        Text(last, color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}
