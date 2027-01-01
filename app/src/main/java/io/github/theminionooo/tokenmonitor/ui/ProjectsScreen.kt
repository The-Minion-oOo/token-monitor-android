package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.layout.Box
import io.github.theminionooo.tokenmonitor.domain.ModelNames

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.theminionooo.tokenmonitor.BuildConfig
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.domain.ProjectUsage
import io.github.theminionooo.tokenmonitor.domain.SessionUsage

/*
 * Projects and Sessions lists.
 */
/** Why a list is empty. A range the Hub has no rows for also offers the periods that do. */
@Composable
private fun UsageListEmpty(message: String, period: DashboardPeriod, onShowPeriod: (DashboardPeriod) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 12.dp)) {
        MutedCopy(message)
        if (period.statsKey == null) FitOrStack(gap = 8.dp) {
            OutlinedButton(onClick = { onShowPeriod(DashboardPeriod.Today) }) { Text(appText(R.string.ui_show_today, "Show today"), maxLines = 1) }
            OutlinedButton(onClick = { onShowPeriod(DashboardPeriod.Month) }) { Text(appText(R.string.ui_show_month, "Show month"), maxLines = 1) }
        }
    }
}

internal fun LazyListScope.projectItems(projects: List<ProjectUsage>, period: DashboardPeriod, searching: Boolean = false, withheld: Boolean = false, onShowPeriod: (DashboardPeriod) -> Unit = {}) {
    if (projects.isEmpty()) item { UsageListEmpty(usageListEmptyMessage(false, period, searching, withheld), period, onShowPeriod) }
    else {
        val maximum = projects.maxOfOrNull { it.totalTokens }?.coerceAtLeast(1L) ?: 1L
        val ranked = projects.sortedByDescending { it.totalTokens }
        val keys = uniqueKeys(ranked) { it.id }
        itemsIndexed(ranked, key = { index, _ -> keys[index] }) { _, project ->
            ProjectUsageRow(project, project.totalTokens.toFloat() / maximum)
        }
    }
}

@Composable
internal fun ProjectUsageRow(project: ProjectUsage, ratio: Float) {
    val expandable = project.totalTokens > 0
    var expanded by rememberSaveable(project.id) { mutableStateOf(false) }
    var modelShares by rememberSaveable(project.id) { mutableStateOf(false) }
    val motionEnabled = LocalInteractionMotion.current
    Column(
        modifier = Modifier.fillMaxWidth().layerCard().then(
            if (expandable) Modifier.clickable { expanded = !expanded } else Modifier,
        ).cardInset().padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val hue = LocalPalette.current.depth?.hue(1)
            if (hue != null) IconTile(hue) { Icon(painterResource(R.drawable.view_project), contentDescription = null, tint = hue, modifier = Modifier.size(18.dp)) }
            else Icon(painterResource(R.drawable.view_project), contentDescription = null, tint = Muted, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                Text(project.label.ifBlank { project.id }, color = Ink, style = MaterialTheme.typography.bodyMedium, maxLines = rowNameLines(), overflow = TextOverflow.Ellipsis)
                val meta = when {
                    project.clients.isNotEmpty() -> project.clients.keys.joinToString { it.displayName() }
                    project.sessionCount > 0 -> appText(R.string.ui_1_s_sessions_5ee6e, "%1\$s sessions", project.sessionCount)
                    else -> appText(R.string.ui_project_total_8d7d3, "Project total")
                }
                Text(meta, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                RowTokenValue(project.totalTokens)
                Text(displayUsageCost(project.costUsd, project.unpricedTokens), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        // The bar keeps its length (share of all projects) and is split by each tool's share of this project.
        if (project.clients.size >= 2) StackedUsageBar(ratio, project.clients.entries.sortedByDescending { it.value }.map { (client, tokens) -> accentFor(client) to tokens.toFloat() })
        else UsageBar(ratio, project.clients.keys.firstOrNull()?.let { accentFor(it) } ?: Purple)
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(if (motionEnabled) 160 else 0)) + expandVertically(tween(if (motionEnabled) 240 else 0, easing = DesktopEaseOut)),
            exit = fadeOut(tween(if (motionEnabled) 100 else 0)) + shrinkVertically(tween(if (motionEnabled) 180 else 0, easing = DesktopEaseOut)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ChoiceGroup(
                    options = listOf(appText(R.string.ui_tools_9d0e5, "TOOLS") to "tools", appText(R.string.ui_models_441ba, "MODELS") to "models"),
                    selected = if (modelShares) "models" else "tools",
                    onSelect = { modelShares = it == "models" },
                )
                projectShares(project, modelShares, LocalModelNames.current).forEach { share ->
                    Row(modifier = Modifier.padding(start = rowIndent()), verticalAlignment = Alignment.CenterVertically) {
                        if (share.unknown) StatusDot(Muted, size = 8.dp)
                        else if (modelShares) ModelMark(share.name, Purple, size = 8.dp)
                        else UpstreamToolMark(share.name, accentFor(share.name), size = 8.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(if (share.unknown || modelShares) share.name else share.name.displayName(), color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(8.dp))
                        Text("${formatCompactTokens(share.tokens)} · ${formatShare(share.tokens.toDouble() / project.totalTokens)}", color = Ink, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        RowDivider()
    }
}

internal fun LazyListScope.sessionItems(
    ranked: List<SessionRow>,
    period: DashboardPeriod,
    searching: Boolean = false,
    withheld: Boolean = false,
    onShowPeriod: (DashboardPeriod) -> Unit = {},
) {
    if (ranked.isEmpty()) item { UsageListEmpty(usageListEmptyMessage(true, period, searching, withheld), period, onShowPeriod) }
    else {
        val maximum = ranked.maxOf { it.totalTokens }.coerceAtLeast(1L)
        val keys = uniqueKeys(ranked) { it.key }
        itemsIndexed(ranked, key = { index, _ -> keys[index] }) { _, row ->
            val ratio = row.totalTokens.toFloat() / maximum
            if (row.grouped) SessionGroupUsageRow(row, ratio)
            else sessionRowPresentation(row, LocalSessionTitles.current, LocalModelNames.current).let { SessionUsageRow(row.display, it.title, it.meta, ratio) }
        }
    }
}

/** A conversation with its subagents and continuations, or a Codex Auto Review or Grok Bot summary. */
@Composable
internal fun SessionGroupUsageRow(row: SessionRow, ratio: Float) {
    var expanded by rememberSaveable(row.key) { mutableStateOf(false) }
    val motionEnabled = LocalInteractionMotion.current
    val now = LocalNow.current
    // The desktop Sessions list shows activity on conversation groups, not on summary rows.
    val activity = if (row.kind == SessionGroupKind.Conversation) sessionRowActivity(row, now) else SessionActivityState.Idle
    val labels = sessionRowPresentation(row, LocalSessionTitles.current, LocalModelNames.current)
    val client = row.display.client
    Column(
        modifier = Modifier.fillMaxWidth().layerCard().clickable { expanded = !expanded }.cardInset().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        SessionHead(
            client, labels.title, activity, labels.meta, row.totalTokens, displayUsageCost(row.costUsd, row.unpricedTokens), expanded,
            if (expanded) appText(R.string.ui_collapse_grouped_sessions_fcc39, "Collapse grouped sessions") else appText(R.string.ui_expand_grouped_sessions_ae201, "Expand grouped sessions"),
        )
        UsageBar(ratio, accentFor(client))
        sessionRowMetricLabels(row, now).takeIf { it.isNotBlank() }?.let {
            Text(if (LocalPalette.current.depth == null) it else wrapBetweenParts(it), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = rowIndent()))
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(if (motionEnabled) 160 else 0)) + expandVertically(tween(if (motionEnabled) 240 else 0, easing = DesktopEaseOut)),
            exit = fadeOut(tween(if (motionEnabled) 100 else 0)) + shrinkVertically(tween(if (motionEnabled) 180 else 0, easing = DesktopEaseOut)),
        ) {
            Column(modifier = Modifier.padding(start = rowIndent()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                row.sessions.map { sessionDevice(it) }.distinct().singleOrNull()?.let {
                    Text("${appText(R.string.session_device, "Device")}: $it", color = Muted, style = MaterialTheme.typography.labelSmall)
                }
                row.members.forEach { member -> SessionMemberLine(member, row.kind, now) }
            }
        }
        RowDivider()
    }
}

/** Each model's part of a session that used several, largest first. */
internal fun sessionModelShares(session: SessionUsage, names: io.github.theminionooo.tokenmonitor.domain.ModelNames): List<Pair<String, Long>> =
    names.fold(session.modelTokens.filterValues { it > 0 }, Long::plus).toList().sortedByDescending { it.second }

@Composable
private fun SessionModelRows(models: List<Pair<String, Long>>) {
    val total = models.sumOf { it.second }
    Text(appText(R.string.ui_models_441ba, "MODELS"), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = rowIndent(), top = 2.dp))
    models.forEach { (model, tokens) ->
        Row(Modifier.padding(start = rowIndent()), verticalAlignment = Alignment.CenterVertically) {
            ModelMark(model, accentFor(model), size = 8.dp)
            Spacer(Modifier.width(7.dp))
            Text(model, color = Ink, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(8.dp))
            Text("${formatCompactTokens(tokens)} · ${formatShare(tokens.toDouble() / total)}", color = Ink, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SessionMemberLine(member: SessionMember, kind: SessionGroupKind?, now: Long) {
    val session = member.session
    val labels = sessionRowLabels(session, LocalSessionTitles.current, LocalModelNames.current)
    val role = if (kind == SessionGroupKind.Conversation) (if (member.main) appText(R.string.ui_main_session_36cd7, "Main session") else appText(R.string.ui_subagent_b639a, "Subagent")) else ""
    Row(verticalAlignment = Alignment.CenterVertically) {
        UpstreamToolMark(session.client, accentFor(session.client), size = 8.dp)
        Spacer(Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
            Text(labels.title, color = Ink, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SessionActivityLine(sessionActivityState(session, now), listOf(role, labels.meta).filter { it.isNotBlank() }.joinToString(" · "))
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
            Text(formatTokens(session.totalTokens), color = Ink, style = MaterialTheme.typography.bodySmall)
            Text(displayUsageCost(session.costUsd, session.unpricedTokens), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        // Lines the figures up with the group's, which leave room for the chevron.
        if (LocalPalette.current.depth == null) Spacer(Modifier.width(20.dp))
    }
}

/** Running keeps the green dot; waiting for a reply gets an orange one and says so. */
@Composable
private fun SessionActivityLine(activity: SessionActivityState, meta: String) {
    val label = sessionActivityLabel(activity)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (label.isNotBlank()) {
            StatusDot(
                when (activity) {
                    SessionActivityState.Running -> Success
                    SessionActivityState.Waiting -> Orange
                    else -> Muted
                },
                size = 6.dp,
            )
            Spacer(Modifier.width(5.dp))
        }
        val waiting = OrangeText
        // One line when it fits; otherwise the details break between two parts, never inside one ("18 me…").
        var twoLines by remember(meta, label) { mutableStateOf(false) }
        val parts = meta.split(" · ").filter { it.isNotBlank() }
        val breakAfter = if (twoLines && parts.size > 1) (parts.size + 1) / 2 - 1 else -1
        Text(
            buildAnnotatedString {
                if (activity == SessionActivityState.Waiting) withStyle(SpanStyle(color = waiting)) { append(label) } else append(label)
                if (label.isNotBlank() && meta.isNotBlank()) append(if (twoLines && parts.size <= 1) "\n" else " · ")
                parts.forEachIndexed { index, part ->
                    if (index > 0) append(if (index - 1 == breakAfter) "\n" else " · ")
                    append(part)
                }
            },
            color = Muted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = if (twoLines) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!twoLines && it.hasVisualOverflow) twoLines = true },
        )
    }
}

/** The icon, title, state and figures of a session or a group. A layered theme gives the title lines of its own. */
@Composable
private fun SessionHead(client: String, title: String, activity: SessionActivityState, meta: String, tokens: Long, cost: String, expanded: Boolean, action: String) {
    val layered = LocalPalette.current.depth != null
    @Composable fun Title(modifier: Modifier = Modifier) = Text(title, modifier = modifier, color = Ink, style = MaterialTheme.typography.bodyMedium, maxLines = rowNameLines(), overflow = TextOverflow.Ellipsis)
    @Composable fun Figures() = Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
        RowTokenValue(tokens)
        Text(cost, color = Muted, style = MaterialTheme.typography.labelSmall)
    }
    @Composable fun Chevron() = Icon(
        imageVector = Icons.Outlined.KeyboardArrowDown, contentDescription = action, tint = Muted,
        modifier = Modifier.size(16.dp).rotate(rememberChevronRotation(expanded)),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        UpstreamToolMark(client, accentFor(client), size = 12.dp, tile = true)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
            if (layered) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Title(Modifier.weight(1f))
                    Spacer(Modifier.width(4.dp))
                    Chevron()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SessionActivityLine(activity, meta) }
                    Spacer(Modifier.width(10.dp))
                    Figures()
                }
            } else {
                Title()
                SessionActivityLine(activity, meta)
            }
        }
        if (!layered) {
            Spacer(Modifier.width(10.dp))
            Figures()
            Spacer(Modifier.width(4.dp))
            Chevron()
        }
    }
}

@Composable
internal fun SessionUsageRow(session: SessionUsage, title: String, meta: String, ratio: Float) {
    var expanded by rememberSaveable(session.client, session.id) { mutableStateOf(false) }
    val motionEnabled = LocalInteractionMotion.current
    val now = LocalNow.current
    val activity = sessionActivityState(session, now)
    val context = sessionContextForRow(session, now)
    Column(
        modifier = Modifier.fillMaxWidth().layerCard().clickable { expanded = !expanded }.cardInset().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        SessionHead(
            session.client, title, activity, meta, session.totalTokens, displayUsageCost(session.costUsd, session.unpricedTokens), expanded,
            if (expanded) appText(R.string.ui_collapse_session_details_ad28d, "Collapse session details") else appText(R.string.ui_expand_session_details_24b9f, "Expand session details"),
        )
        UsageBar(ratio, accentFor(session.client))
        sessionMetricLabels(session, now).takeIf { it.isNotBlank() }?.let {
            Text(if (LocalPalette.current.depth == null) it else wrapBetweenParts(it), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = rowIndent()))
        }
        context?.let { reading ->
            val contextColor = when {
                reading.percentLeft <= 10 -> DangerText
                reading.percentLeft <= 30 -> OrangeText
                else -> Muted
            }
            Row(modifier = Modifier.fillMaxWidth().padding(start = rowIndent()), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(appText(R.string.ui_context_1_s_used_03c26, "Context %1\$s%% used", reading.percentUsed), color = Muted, style = MaterialTheme.typography.labelSmall)
                Text(appText(R.string.ui_1_s_left_e96f9, "%1\$s%% left", reading.percentLeft), color = contextColor, style = MaterialTheme.typography.labelSmall)
            }
            UsageBar(reading.percentUsed / 100f, contextColor)
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(if (motionEnabled) 160 else 0)) + expandVertically(tween(if (motionEnabled) 240 else 0, easing = DesktopEaseOut)),
            exit = fadeOut(tween(if (motionEnabled) 100 else 0)) + shrinkVertically(tween(if (motionEnabled) 180 else 0, easing = DesktopEaseOut)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (session.projectLabel.isNotBlank()) DetailLine(appText(R.string.ui_project_f6f4d, "Project"), session.projectLabel)
                if (session.startedAt.isNotBlank()) DetailLine(appText(R.string.ui_started_faa9e, "Started"), session.startedAt.shortTime())
                sessionDevice(session)?.let { DetailLine(appText(R.string.session_device, "Device"), it) }
                val models = sessionModelShares(session, LocalModelNames.current)
                if (models.size > 1) SessionModelRows(models)
                else if (session.modelNames.isNotEmpty()) DetailLine(displayLabel("Models"), session.modelNames.map(LocalModelNames.current::name).distinct().joinToString())
                DetailLine(appText(R.string.ui_session_f7f19, "Session"), session.id)
                if (session.dotsObservedOnly) Text(
                    appText(R.string.ui_dots_usage_covers_observations_while_the_desktop_was_91afa, "Dots usage covers observations while the desktop was connected, not complete history."),
                    color = Muted, style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    appText(R.string.ui_r2_prompt_text_stays_on_desktop, "Prompt and reply text stays on the desktop and is not synchronized by the v%1\$s Hub.", BuildConfig.UPSTREAM_VERSION),
                    color = Muted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = rowIndent(), top = 2.dp),
                    lineHeight = 15.sp,
                )
            }
        }
        RowDivider()
    }
}
