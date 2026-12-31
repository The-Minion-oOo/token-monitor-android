package io.github.theminionooo.tokenmonitor.ui.system

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.LiveRateMode
import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.SystemHistory
import io.github.theminionooo.tokenmonitor.domain.SystemReading
import io.github.theminionooo.tokenmonitor.ui.*
import io.github.theminionooo.tokenmonitor.ui.live.FlowRates
import io.github.theminionooo.tokenmonitor.ui.live.flowRate
import io.github.theminionooo.tokenmonitor.ui.live.rememberFlowRates
import kotlinx.coroutines.delay

internal val LocalSystem = compositionLocalOf { SystemState() }
internal val LocalSystemActions = compositionLocalOf { SystemActions() }

/** In the desktop's order and colours. [first] and [second] are what the chart draws. */
internal enum class SystemMetric(private val light: Long, private val dark: Long, val first: (SystemReading) -> Double?, val second: ((SystemReading) -> Double?)? = null) {
    Cpu(0xFF147960, 0xFF71DFBD, { it.cpu }),
    Memory(0xFF7550B3, 0xFFB69AFA, { it.ramShare }),
    Gpu(0xFF2767AB, 0xFF7FBAFF, { it.gpu }),
    Storage(0xFF95620C, 0xFFEBBF72, { it.storage?.usedShare }),
    Network(0xFF006E87, 0xFF5CD4EB, { it.rx }, { it.tx }),
    Disk(0xFFA04B0E, 0xFFFFB072, { it.read }, { it.write });

    val share: Boolean get() = second == null

    /** What puts one computer before another: how busy it is, or everything it moves. */
    fun rank(reading: SystemReading): Double = if (share) first(reading) ?: -1.0
        else listOfNotNull(first(reading), second?.invoke(reading)).takeIf { it.isNotEmpty() }?.sum() ?: -1.0

    fun color(palette: Palette): Color = Color(if (palette.isLight) light else dark).let { palette.depth?.soft(it) ?: it }
}

internal fun SystemMetric.label(): String = when (this) {
    SystemMetric.Cpu -> "CPU"
    SystemMetric.Memory -> appText(R.string.system_memory, "Memory")
    SystemMetric.Gpu -> "GPU"
    SystemMetric.Network -> appText(R.string.system_network, "Network")
    SystemMetric.Storage -> appText(R.string.system_storage, "Storage")
    SystemMetric.Disk -> appText(R.string.system_disk, "Disk I/O")
}

private fun firstLabel(metric: SystemMetric) = if (metric == SystemMetric.Network) appText(R.string.system_down, "Down") else appText(R.string.system_read, "Read")
private fun secondLabel(metric: SystemMetric) = if (metric == SystemMetric.Network) appText(R.string.system_up, "Up") else appText(R.string.system_write, "Write")

/** The two amounts a row spells out, or null for one with a single number. */
private fun rowAmounts(metric: SystemMetric, reading: SystemReading): List<Pair<String, String>>? = when (metric) {
    SystemMetric.Network, SystemMetric.Disk -> listOf(firstLabel(metric) to formatSpeed(metric.first(reading)), secondLabel(metric) to formatSpeed(metric.second?.invoke(reading)))
    SystemMetric.Storage -> reading.storage?.let { listOf(appText(R.string.system_used, "Used") to formatStorage(it.used), appText(R.string.system_available, "Available") to formatStorage(it.free)) }
    else -> null
}

internal fun formatShareOf(value: Double?): String = value?.let { "${Math.round(it)}%" } ?: "—"

/** Memory in the desktop's binary units, with one decimal once it is in GiB. */
internal fun formatMemory(bytes: Double): String {
    val unit = when { bytes >= GIB -> GIB to "GiB"; bytes >= MIB -> MIB to "MiB"; else -> 1024.0 to "KiB" }
    val amount = bytes / unit.first
    val text = if (unit.first == GIB) String.format(java.util.Locale.US, "%.1f", amount).removeSuffix(".0") else Math.round(amount).toString()
    return "$text ${unit.second}"
}

/** Drives in decimal gigabytes, as their makers count them. */
internal fun formatStorage(bytes: Double): String = String.format(java.util.Locale.US, "%.1f", bytes / 1e9).removeSuffix(".0") + " GB"

/** Speeds in decimal units, as network and disk makers count them. */
internal fun formatSpeed(bytes: Double?): String {
    if (bytes == null) return "—"
    val (unit, name) = when { bytes >= 999.5e6 -> 1e9 to "GB/s"; bytes >= 999.5e3 -> 1e6 to "MB/s"; bytes >= 999.5 -> 1e3 to "KB/s"; else -> 1.0 to "B/s" }
    val value = bytes / unit
    return (if (unit == 1.0 || value >= 9.95) Math.round(value).toString() else String.format(java.util.Locale.US, "%.1f", value)) + " " + name
}

private const val MIB = 1024.0 * 1024
private const val GIB = 1024.0 * MIB

/** Ticks while readings age; stands still while the page is paused. */
@Composable
private fun rememberSecond(pausedAt: Long?): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(pausedAt) { while (pausedAt == null) { now = System.currentTimeMillis(); delay(1_000) } }
    return pausedAt ?: now
}

internal fun DeviceUsage.shownName(): String = hostname.ifBlank { id }

/** The sharing computers by name, or the busiest first. A computer without the reading goes last. */
internal fun systemOrder(state: SystemState, names: Map<String, String>, by: SystemMetric?): List<String> {
    val byName = state.sharing.filter { state.history.latest(it) != null }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { names[it] ?: it })
    return if (by == null) byName else byName.sortedByDescending { by.rank(requireNotNull(state.history.latest(it))) }
}

internal fun LazyListScope.systemItems(snapshot: HubSnapshot, active: Boolean, source: String?) {
    item { SystemPanel(snapshot, active, source) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SystemPanel(snapshot: HubSnapshot, active: Boolean, source: String?) {
    val state = LocalSystem.current
    val actions = LocalSystemActions.current
    val now = rememberSecond(state.pausedAt)
    val rates = rememberFlowRates(snapshot, active && state.pausedAt == null, source)
    val devices = snapshot.stats.devices.associateBy { it.id }
    val names = devices.mapValues { it.value.shownName() }
    var sort by rememberSaveable { mutableStateOf<SystemMetric?>(null) }
    val live = systemOrder(state, names, sort)
    // A pause also stops the order from changing.
    val held = remember(state.pausedAt, sort) { live }
    val shown = if (state.pausedAt == null) live else held

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(displayLabel(DisplayOptions.SYSTEM), color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                if (shown.isNotEmpty()) Text(appText(R.string.system_sharing, "Computers sharing: %1\$s", shown.size), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Row {
                if (shown.size > 1) SortMenu(sort) { sort = it }
                if (shown.isNotEmpty()) TextButton(onClick = { actions.pause(state.pausedAt == null) }) {
                    Text(if (state.pausedAt == null) appText(R.string.system_pause, "Pause") else appText(R.string.system_resume, "Resume"), color = Accent)
                }
            }
        }
        if (shown.isEmpty()) SystemHelp(state)
        else {
            if (state.problem == SystemProblem.Unreachable) Text(appText(R.string.system_unreachable, "The Hub isn't answering right now. These are the last readings."), color = OrangeText, style = MaterialTheme.typography.bodySmall)
            shown.forEach { id -> key(id) { SystemCard(id, names[id] ?: id, devices[id], state.history, now, rates) } }
            val quiet = names.filterKeys { it !in state.sharing }.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
            if (quiet.isNotEmpty()) Text(appText(R.string.system_not_sharing, "Not sharing: %1\$s. On that computer, turn on System monitor and then Share totals with Hub.", quiet.joinToString(", ")),
                color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SortMenu(sort: SystemMetric?, onSort: (SystemMetric?) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(appText(R.string.system_sort, "Sort: %1\$s", sort.sortLabel()), color = Muted) }
    AnchoredMenu(open, { open = false }, above = false, alignEnd = true) {
        (listOf<SystemMetric?>(null) + SystemMetric.entries).forEach { choice -> MenuRow(choice.sortLabel(), selected = choice == sort) { open = false; onSort(choice) } }
    }
}

private fun SystemMetric?.sortLabel(): String = this?.label() ?: appText(R.string.system_name, "Name")

/** Why there is nothing to see, and how to change that. */
@Composable
private fun SystemHelp(state: SystemState) {
    val reason = when {
        state.problem == SystemProblem.Unsupported -> appText(R.string.system_old_hub, "Your Hub needs desktop v0.117.0 or newer for this.")
        state.problem == SystemProblem.NeedsSecret -> appText(R.string.system_needs_secret, "The Hub shares computer status only when it has a secret. Set one in the desktop's Multi-device Sync settings, then pair this phone again.")
        state.problem == SystemProblem.Unreachable -> appText(R.string.system_no_answer, "The Hub isn't answering right now. This page keeps trying.")
        !state.loaded -> appText(R.string.system_loading, "Asking your Hub…")
        else -> null
    }
    if (reason != null) Text(reason, color = Ink, style = MaterialTheme.typography.bodyMedium)
    if (!state.loaded && state.problem == null || state.problem == SystemProblem.Unreachable) return
    Column(Modifier.fillMaxWidth().layerCard().cardInset(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (reason == null) Text(appText(R.string.system_nobody, "No computer shares its status yet"), color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        listOf(
            appText(R.string.system_step_update, "Update the Hub and each computer to desktop v0.117.0 or newer."),
            appText(R.string.system_step_monitor, "On each computer, open Settings, then General, and turn on System monitor under Experimental features."),
            appText(R.string.system_step_share, "In its Sync settings, turn on Share totals with Hub."),
        ).forEachIndexed { index, step ->
            Row {
                Text("${index + 1}.", color = Accent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(22.dp))
                Text(step, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(appText(R.string.system_privacy, "Only the totals reach the Hub. App names, temperatures and hardware details stay on the computer."), color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SystemCard(id: String, name: String, device: DeviceUsage?, history: SystemHistory, now: Long, rates: FlowRates) {
    val reading = history.latest(id) ?: return
    var metric by rememberSaveable(id) { mutableStateOf<SystemMetric?>(null) }
    val running = device?.periods?.get("today")?.sessions.orEmpty().count { sessionActivityState(it, now) == SessionActivityState.Running }
    val burn = LocalDisplayOptions.current.liveRateMode == LiveRateMode.Burn
    val rate = rates.devices[id]
    Column(Modifier.fillMaxWidth().layerCard().cardInset(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            DeviceHardwareMark(deviceMarkKind(device?.deviceKind.orEmpty(), device?.platform.orEmpty()), if (LocalPalette.current.depth != null) Blue else Ink, size = 16.dp, tile = true)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                Text(name, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                Text(listOfNotNull(
                    if (running > 0) appText(R.string.system_running, "Running sessions: %1\$s", running) else null,
                    rate?.let { flowRate(if (burn) it.tokensPerMinute else it.outputPerSecond, burn) },
                    formatRelativeAge(reading.at, now),
                ).joinToString(" · "), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        // An older desktop doesn't report its drives. They fill too slowly for a chart.
        SystemMetric.entries.filter { it != SystemMetric.Storage || reading.storage != null }.forEach { item ->
            key(item) {
                MetricRow(item, reading, open = metric == item, onClick = if (item == SystemMetric.Storage) null else ({ metric = if (metric == item) null else item }))
                if (metric == item) MetricChart(item, history.byDevice[id].orEmpty())
            }
        }
        RowDivider()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricRow(metric: SystemMetric, reading: SystemReading, open: Boolean, onClick: (() -> Unit)?) {
    val color = metric.color(LocalPalette.current)
    val state = if (open) appText(R.string.system_chart_shown, "Chart shown") else appText(R.string.system_chart_hidden, "Chart hidden")
    Column(
        Modifier.fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(onClickLabel = appText(R.string.system_chart, "Show or hide the chart"), onClick = onClick))
            .semantics(mergeDescendants = true) { if (onClick != null) stateDescription = state }.padding(vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(color, size = 7.dp)
            Spacer(Modifier.width(8.dp))
            Text(metric.label(), color = Ink, style = MaterialTheme.typography.bodySmall, fontWeight = if (open) FontWeight.SemiBold else null)
            Spacer(Modifier.width(10.dp).weight(1f))
            val amounts = rowAmounts(metric, reading)
            when {
                metric == SystemMetric.Memory -> Text("${formatMemory(reading.ram)} / ${formatMemory(reading.total)}", color = Ink, style = MaterialTheme.typography.bodySmall)
                // One below the other when both don't fit, never broken inside.
                amounts != null -> FlowRow(Modifier.weight(3f), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    amounts.forEach { (label, amount) ->
                        Text("$label $amount", color = Ink, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                }
                else -> Text(formatShareOf(metric.first(reading)), color = Ink, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (metric.share) metric.first(reading)?.let { UsageBar((it / 100).toFloat(), color) }
    }
}

/** The line breaks where a computer was silent, instead of guessing what it did. */
internal fun chartRuns(readings: List<SystemReading>, value: (SystemReading) -> Double?): List<List<Pair<Long, Double>>> {
    val runs = mutableListOf<MutableList<Pair<Long, Double>>>()
    var last: Long? = null
    for (reading in readings) {
        val shown = value(reading)
        if (shown == null) { last = null; continue }
        if (last == null || reading.at - last > SystemHistory.GAP_MS) runs += mutableListOf<Pair<Long, Double>>()
        runs.last() += reading.at to shown
        last = reading.at
    }
    return runs
}

/** The next round number, so the scale doesn't change with every reading. */
internal fun speedScale(peak: Double): Double {
    if (peak <= 1_000.0) return 1_000.0
    val magnitude = Math.pow(10.0, Math.floor(Math.log10(peak)))
    return listOf(1.0, 2.0, 5.0, 10.0).first { peak <= it * magnitude * (1 + 1e-9) } * magnitude
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricChart(metric: SystemMetric, all: List<SystemReading>) {
    var minutes by rememberSaveable(metric) { mutableStateOf(5) }
    val end = all.last().at
    val start = end - minutes * 60_000L
    // One point before the left edge lets the line come in from outside.
    val from = all.indexOfFirst { it.at >= start }.let { if (it > 0) it - 1 else it }.coerceAtLeast(0)
    val readings = all.drop(from)
    val inside = all.filter { it.at >= start }
    val firsts = inside.mapNotNull(metric.first)
    val seconds = metric.second?.let { inside.mapNotNull(it) }.orEmpty()
    val color = metric.color(LocalPalette.current)
    val faint = Ink.copy(alpha = 0.55f)
    val grid = Line
    val scale = if (metric.share) 100.0 else speedScale((firsts + seconds).maxOrNull() ?: 0.0)
    fun shown(value: Double?) = if (metric.share) formatShareOf(value) else formatSpeed(value)
    val average = firsts.takeIf { it.isNotEmpty() }?.average()
    val peak = (firsts + seconds).maxOrNull()
    val spoken = appText(R.string.system_chart_spoken, "%1\$s over the last %2\$s minutes. Average %3\$s, highest %4\$s.", metric.label(), minutes, shown(average), shown(peak))
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (inside.size < 2) Text(appText(R.string.system_collecting, "Collecting readings. The chart starts when you open this page, because the Hub keeps only the latest reading."), color = Muted, style = MaterialTheme.typography.labelSmall)
        else Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = spoken }) {
            for (step in 0..2) drawLine(grid, Offset(0f, size.height * step / 2), Offset(size.width, size.height * step / 2), 1.dp.toPx())
            fun trace(value: (SystemReading) -> Double?, ink: Color, filled: Boolean) = chartRuns(readings, value).forEach { run ->
                fun x(at: Long) = (at - start).toFloat() / (end - start) * size.width
                fun y(amount: Double) = size.height * (1 - (amount / scale).coerceIn(0.0, 1.0)).toFloat()
                if (run.size == 1) { if (run[0].first >= start) drawCircle(ink, 2.dp.toPx(), Offset(x(run[0].first), y(run[0].second))); return@forEach }
                val path = Path().apply { run.forEachIndexed { index, (at, amount) -> if (index == 0) moveTo(x(at), y(amount)) else lineTo(x(at), y(amount)) } }
                if (filled) drawPath(Path().apply { addPath(path); lineTo(x(run.last().first), size.height); lineTo(x(run.first().first), size.height); close() }, ink.copy(alpha = 0.16f))
                drawPath(path, ink, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            clipRect {
                metric.second?.let { trace(it, faint, filled = false) }
                trace(metric.first, color, filled = true)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (metric.share) {
                Figure(appText(R.string.system_average, "Average"), shown(average))
                Figure(appText(R.string.system_highest, "Highest"), shown(peak))
                if (metric == SystemMetric.Memory) Figure(appText(R.string.system_available, "Available"), formatMemory(all.last().run { total - ram }))
            } else {
                Figure(firstLabel(metric), shown(average), color)
                Figure(secondLabel(metric), shown(seconds.takeIf { it.isNotEmpty() }?.average()), faint)
                Figure(appText(R.string.system_scale, "Scale"), shown(scale))
            }
        }
        TactileSegmentedControl(listOf(5, 15).map { appText(R.string.system_minutes, "%1\$s min", it) to it }, minutes, onSelect = { minutes = it })
    }
}

@Composable
private fun Figure(name: String, value: String, mark: Color? = null) = Row(verticalAlignment = Alignment.CenterVertically) {
    if (mark != null) { StatusDot(mark, size = 6.dp); Spacer(Modifier.width(5.dp)) }
    Text("$name ", color = Muted, style = MaterialTheme.typography.labelSmall)
    Text(value, color = Ink, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
}

/** Home's short version: one line of shares for each computer. */
@Composable
internal fun HomeSystem(snapshot: HubSnapshot) {
    val state = LocalSystem.current
    val names = snapshot.stats.devices.associate { it.id to it.shownName() }
    val shown = systemOrder(state, names, null)
    if (shown.isEmpty()) {
        MutedCopy(if (!state.loaded && state.problem == null) appText(R.string.system_loading, "Asking your Hub…") else appText(R.string.system_home_empty, "No readings yet. Tap to see how to share them."))
        return
    }
    val palette = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        shown.forEach { id ->
            val reading = state.history.latest(id)
            if (reading != null) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(names[id] ?: id, color = Ink, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(SystemMetric.Cpu, SystemMetric.Memory, SystemMetric.Gpu).forEach { metric ->
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row {
                                Text(metric.label(), color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(formatShareOf(metric.first(reading)), color = Ink, style = MaterialTheme.typography.labelSmall)
                            }
                            metric.first(reading)?.let { UsageBar((it / 100).toFloat(), metric.color(palette)) }
                        }
                    }
                }
                reading.storage?.let { storage ->
                    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(SystemMetric.Storage.label(), color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(appText(R.string.system_storage_free, "%1\$s available", formatStorage(storage.free)), color = Muted, style = MaterialTheme.typography.labelSmall)
                            Text(formatShareOf(storage.usedShare), color = Ink, style = MaterialTheme.typography.labelSmall)
                        }
                        UsageBar((storage.usedShare / 100).toFloat(), SystemMetric.Storage.color(palette))
                    }
                }
            }
        }
    }
}
