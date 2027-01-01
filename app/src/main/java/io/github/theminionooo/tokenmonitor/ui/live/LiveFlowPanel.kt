package io.github.theminionooo.tokenmonitor.ui.live

import io.github.theminionooo.tokenmonitor.ui.layerCard
import io.github.theminionooo.tokenmonitor.ui.cardInset
import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.LiveRateMode
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Recent speed for the whole Hub and for each device, from the same matched counters as the Live throughput setting. */
internal class FlowRates(val total: LiveRateReading?, val devices: Map<String, LiveRateReading>)

@Composable
internal fun rememberFlowRates(snapshot: HubSnapshot, active: Boolean, source: String?): FlowRates {
    val total = remember(source, active) { LiveThroughputTracker() }
    val devices = remember(source, active) { HashMap<String, LiveThroughputTracker>() }
    var rates by remember(total) { mutableStateOf(FlowRates(null, emptyMap())) }
    LaunchedEffect(snapshot.capturedAt, total) {
        if (!active || snapshot.fromCache) return@LaunchedEffect
        val now = SystemClock.elapsedRealtime()
        total.offer(snapshot.today, now)
        snapshot.stats.devices.forEach { device -> device.periods["today"]?.let { devices.getOrPut(device.id, ::LiveThroughputTracker).offer(it, now) } }
        // Readings age out one by one, so look again until the last is gone.
        while (true) {
            val at = SystemClock.elapsedRealtime()
            rates = FlowRates(total.reading(at), devices.mapNotNull { (id, tracker) -> tracker.reading(at)?.let { id to it } }.toMap())
            if (rates.total == null && rates.devices.isEmpty()) break
            delay(1_000)
        }
    }
    return rates
}

/** Which device works on which project, in which session, right now. */
@Composable
internal fun LiveFlowPanel(snapshot: HubSnapshot, active: Boolean, source: String?, onChoose: (DashboardDestination) -> Unit) {
    val now = LocalNow.current
    val inputs = HomeSessionInputs(snapshot.month.sessions, snapshot.today.sessions)
    var rows by remember { mutableStateOf<List<SessionRow>?>(null) }
    LaunchedEffect(inputs) { rows = withContext(Dispatchers.Default) { groupHomeSessions(inputs.month, inputs.today) } }
    val ended = remember(source) { arrayOf(emptyList<String>()) }
    val flow = remember(ReferenceKey(rows), ReferenceKey(snapshot.stats.devices), now) { liveFlow(rows.orEmpty(), snapshot.stats.devices, now, ended[0]).also { ended[0] = it.ended } }
    val rates = rememberFlowRates(snapshot, active, source)
    val burn = LocalDisplayOptions.current.liveRateMode == LiveRateMode.Burn
    fun rate(reading: LiveRateReading) = if (burn) reading.tokensPerMinute else reading.outputPerSecond

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(displayLabel("Live Flow"), color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                Text(appText(R.string.flow_summary, "Devices: %1\$s · Running sessions: %2\$s", flow.deviceCount, flow.runningCount), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(rates.total?.let { flowSpeed(rate(it)) } ?: "—", color = if (rates.total == null) Muted else Accent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(if (burn) appText(R.string.flow_per_minute, "tokens per minute") else appText(R.string.flow_per_second, "tokens per second"), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (snapshot.today.throughputAvailable) SpeedChart(LocalSpeedHistory.current, burn, flow.runningCount > 0)
        if (rows == null) MutedCopy(appText(R.string.ui_loading_sessions_31640, "Loading sessions…"))
        else if (flow.sessions.isEmpty() && snapshot.today.sessions.isEmpty() && snapshot.today.totalTokens > 0) MutedCopy(appText(R.string.hub_lists_no_sessions, "Your Hub counts usage here, but it doesn't send any sessions."))
        else if (flow.sessions.isEmpty()) MutedCopy(appText(R.string.flow_empty, "No sessions today yet. They appear here as soon as a tool starts working."))
        else {
            FlowMap(flow, rates, ::rate, burn, onChoose)
            if (flow.sessionCount > flow.sessions.size) TextButton(onClick = { onChoose(DashboardDestination.Sessions) }) {
                Text(appText(R.string.flow_all_sessions, "All sessions (%1\$s)", flow.sessionCount), color = Accent)
            }
        }
        val models = rates.total?.models.orEmpty().filter { it.model.isNotBlank() && (if (burn) it.tokensPerMinute else it.outputPerSecond) > 0 }
            .sortedByDescending { if (burn) it.tokensPerMinute else it.outputPerSecond }.take(5)
        if (models.isNotEmpty()) Column(Modifier.layerCard().cardInset(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(appText(R.string.flow_model_speed, "SPEED BY MODEL"), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            val top = models.sumOf { if (burn) it.tokensPerMinute else it.outputPerSecond }
            models.forEach { model ->
                val value = if (burn) model.tokensPerMinute else model.outputPerSecond
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row {
                        Text(LocalModelNames.current.name(model.model), color = Ink, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(flowRate(value, burn), color = Ink, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    UsageBar((value / top).toFloat(), accentFor(model.model))
                }
            }
        }
    }
}

internal fun flowRate(value: Double, burn: Boolean): String =
    if (burn) appText(R.string.ui_r2_tokens_per_minute, "%1\$s tokens/min", formatLiveRate(value)) else appText(R.string.ui_1_s_tok_s_59360, "%1\$s tok/s", formatLiveRate(value))

@Composable
private fun FlowMap(flow: LiveFlow, rates: FlowRates, rate: (LiveRateReading) -> Double, burn: Boolean, onChoose: (DashboardDestination) -> Unit) {
    var map by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val cards = remember { mutableStateMapOf<String, Rect>() }
    val place: (String) -> Modifier = { id -> Modifier.onPlaced { card -> map?.takeIf { it.isAttached }?.let { cards[id] = it.localBoundingBoxOf(card, clipBounds = false) } } }
    val moving = LocalInteractionMotion.current && flow.links.any { it.live }
    val phase = if (moving) rememberInfiniteTransition(label = "live flow").animateFloat(0f, 1f, infiniteRepeatable(tween(1_100, easing = LinearEasing), RepeatMode.Restart), label = "live flow") else null
    val idle = Muted.copy(alpha = 0.45f)
    val colors = flow.links.map { link -> link.tool?.takeIf { link.live }?.let { accentFor(it) } ?: idle }
    val path = remember { Path() }
    Column(
        Modifier.fillMaxWidth().onPlaced { map = it }.drawBehind {
            // Read here, so a moving line redraws without recomposing any card.
            val shift = phase?.value ?: 0f
            flow.links.forEachIndexed { index, link ->
                val from = cards[link.from] ?: return@forEachIndexed
                val to = cards[link.to] ?: return@forEachIndexed
                val (x1, x2) = ports(flow, link, from, to)
                val middle = (from.bottom + to.top) / 2
                path.reset()
                path.moveTo(x1, from.bottom)
                path.cubicTo(x1, middle, x2, middle, x2, to.top)
                val color = colors[index]
                drawPath(path, color.copy(alpha = if (link.live) 0.35f else color.alpha), style = Stroke((if (link.live) 3.5.dp else 1.5.dp).toPx(), cap = StrokeCap.Round))
                if (link.live) {
                    val dash = 12.dp.toPx()
                    val gap = 30.dp.toPx()
                    drawPath(path, color, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), -shift * (dash + gap))))
                }
            }
        },
    ) {
        FlowTier(displayLabel("Devices")) {
            flow.devices.forEach { item ->
                val name = item.device.hostname.ifBlank { item.device.id }
                val reading = rates.devices[item.device.id]
                FlowCard(place("device:${item.device.id}").weight(1f), null, { onChoose(DashboardDestination.Devices) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DeviceHardwareMark(deviceMarkKind(item.device.deviceKind, item.device.platform), Muted, size = 15.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(name, color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(if (item.live || reading != null) Success else Muted, size = 6.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(when {
                            reading != null -> flowRate(rate(reading), burn)
                            item.live -> appText(R.string.ui_running_73989, "Running")
                            else -> appText(R.string.ui_idle_cc1eb, "Idle")
                        }, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        FlowTier(displayLabel("Projects"), linked = true) {
            flow.projects.forEach { project ->
                FlowCard(place("project:${project.key}").weight(1f), project.liveTool?.let { accentFor(it) }, { onChoose(DashboardDestination.Projects) }) {
                    Text(project.name.ifBlank { appText(R.string.flow_no_project, "No project") }, color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(formatCompactTokens(project.tokens), color = Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        FlowTier(displayLabel("Sessions"), linked = true) {
            val titles = LocalSessionTitles.current
            val names = LocalModelNames.current
            flow.sessions.forEach { session ->
                val tool = session.row.display.client
                // Only the lines show this on screen, so a screen reader needs it in words.
                val from = flow.devices.filter { it.device.id in session.devices }.map { it.device.hostname.ifBlank { it.device.id } } + listOfNotNull(flow.projects.firstOrNull { it.key == session.project }?.name?.ifBlank { null })
                FlowCard(place("session:${session.row.key}").weight(1f), if (session.live) accentFor(tool) else null, { onChoose(DashboardDestination.Sessions) }, from.joinToString(", ")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UpstreamToolMark(tool, accentFor(tool), size = 14.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(sessionActivityLabel(session.state).ifBlank { appText(R.string.ui_idle_cc1eb, "Idle") }, color = if (session.live) Success else Muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(sessionRowPresentation(session.row, titles, names).title, color = Ink, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(formatCompactTokens(session.row.totalTokens), color = Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        val branches = flow.sessions.filter { it.helpers.isNotEmpty() }
        val helpers = branches.sumOf { it.helpers.size + it.hidden }
        if (helpers > 0) FlowTier(if (helpers == 1) appText(R.string.ui_1_subagent_cdb57, "1 subagent") else appText(R.string.ui_1_s_subagents_74d31, "%1\$s subagents", helpers), linked = true) {
            branches.forEach { session ->
                val tool = session.row.display.client
                val title = sessionRowPresentation(session.row, LocalSessionTitles.current, LocalModelNames.current).title
                FlowCard(place("helpers:${session.row.key}").weight(1f), if (session.helpers.any { it.live }) accentFor(tool) else null, { onChoose(DashboardDestination.Sessions) }, title, stretch = false) {
                    session.helpers.forEach { FlowHelperLine(it, flow) }
                    if (session.hidden > 0) Text(appText(R.string.flow_more, "%1\$s more", session.hidden), color = Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/** Its name, then what it used and, with more than one computer, where it ran. */
@Composable
private fun FlowHelperLine(helper: FlowHelper, flow: LiveFlow) {
    val state = sessionActivityLabel(helper.state).ifBlank { appText(R.string.ui_idle_cc1eb, "Idle") }
    val open = helper.live || helper.state == SessionActivityState.Waiting
    Row(Modifier.semantics(mergeDescendants = true) { stateDescription = state }) {
        Box(Modifier.padding(top = 5.dp)) { StatusDot(if (helper.live) Success else if (open) Orange else Muted.copy(alpha = 0.6f), size = 6.dp) }
        Spacer(Modifier.width(7.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(sessionRowLabels(helper.session, LocalSessionTitles.current, LocalModelNames.current).title, color = if (open) Ink else Muted, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(formatCompactTokens(helper.tokens), helper.device?.takeIf { flow.deviceCount > 1 }?.let { flow.deviceNames[it] }).joinToString(" · "),
                color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Lines that share a card leave and arrive side by side, in the order of the cards they join. */
private fun ports(flow: LiveFlow, link: FlowLink, from: Rect, to: Rect): Pair<Float, Float> {
    val leaving = flow.links.filter { it.from == link.from }
    val arriving = flow.links.filter { it.to == link.to }
    return Pair(from.left + from.width * (leaving.indexOf(link) + 1) / (leaving.size + 1), to.left + to.width * (arriving.indexOf(link) + 1) / (arriving.size + 1))
}

@Composable
private fun FlowTier(label: String, linked: Boolean = false, cards: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Column {
        // The gap is where the lines run; the label keeps the page's own ground under it.
        if (linked) Spacer(Modifier.height(34.dp))
        Surface(color = LocalPalette.current.shell, shape = RoundedCornerShape(4.dp)) {
            Text(label.uppercase(AppLanguage.locale()), color = Muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp).semantics { heading() })
        }
        Spacer(Modifier.height(if (linked) 16.dp else 8.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp), content = cards)
    }
}

@Composable
private fun FlowCard(modifier: Modifier, accent: Color?, onClick: () -> Unit, joined: String = "", stretch: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(12.dp)
    Surface(color = palette.depth?.cardBottom ?: palette.overlay.compositeOver(palette.recessed), shape = shape, border = BorderStroke(1.dp, accent ?: palette.strongLine), modifier = if (stretch) modifier.fillMaxHeight() else modifier) {
        Box(Modifier.clip(shape).clickable(onClick = onClick).semantics { if (joined.isNotEmpty()) stateDescription = joined }) {
            Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
        }
    }
}
