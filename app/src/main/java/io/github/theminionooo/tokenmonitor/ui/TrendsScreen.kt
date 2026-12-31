package io.github.theminionooo.tokenmonitor.ui

import kotlin.math.abs
import androidx.compose.foundation.shape.RoundedCornerShape
import io.github.theminionooo.tokenmonitor.R
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.ui.recap.RecapTrendsButton
import io.github.theminionooo.tokenmonitor.ui.recap.canRecap
import java.time.LocalDate
import java.util.Locale
import kotlin.math.max

private enum class TrendGroup { Tool, Model }
private enum class TrendStyle { Bars, KLine }
private enum class DashboardTab { Overview, Trends }
private enum class TrendRange(val days: Int?) {
    Seven(7), Thirty(30), Ninety(90), Year(365), All(null);

    // Read on each use, so a language switch relabels the chips.
    val label: String get() = when (this) {
        Seven -> appText(R.string.ui_7_days_ba6e9, "7 DAYS")
        Thirty -> appText(R.string.ui_30_days_f1f09, "30 DAYS")
        Ninety -> appText(R.string.ui_90_days_52ad3, "90 DAYS")
        Year -> appText(R.string.ui_1_year_e8895, "1 YEAR")
        All -> appText(R.string.ui_all_6b428, "ALL")
    }
}

/** [history] is the Hub's daily history, built once per snapshot by the caller and shared by every panel here. */
internal fun LazyListScope.trendItems(snapshot: HubSnapshot, history: List<HistoryPoint>, onOpenRecap: ((String) -> Unit)? = null) {
    if (onOpenRecap != null && canRecap(history)) item { RecapTrendsButton { onOpenRecap("") } }
    item { WeeklyUsageReportButton(history, cached = snapshot.fromCache || snapshot.stale) }
    item { UsageDashboardPanel(history) }
    item { UsageComparisonPanel(history) }
    item { UsageExplorer(history) }
    if (snapshot.history.monthly.isNotEmpty()) {
        item { Text(appText(R.string.ui_monthly_history_3f837, "MONTHLY HISTORY"), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp)) }
        val months = snapshot.history.monthly.takeLast(12).reversed()
        val keys = uniqueKeys(months) { it.label }
        itemsIndexed(months, key = { index, _ -> keys[index] }) { _, point ->
            DesktopDetailRow(monthLabel(point.label), "", formatTokens(point.tokens), displayUsageCost(point.costUsd, point.unpricedTokens), Blue)
        }
    }
    item { UsageExportButton(history) }
}

@Composable
private fun UsageDashboardPanel(history: List<HistoryPoint>) {
    var tabName by rememberSaveable { mutableStateOf(DashboardTab.Overview.name) }
    val tab = DashboardTab.entries.firstOrNull { it.name == tabName } ?: DashboardTab.Overview
    val motionEnabled = LocalInteractionMotion.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ChoiceGroup(
            options = listOf(appText(R.string.ui_overview_f275f, "OVERVIEW") to DashboardTab.Overview.name, appText(R.string.ui_trends_ad4e9, "TRENDS") to DashboardTab.Trends.name),
            selected = tabName,
            onSelect = { tabName = it },
            modifier = Modifier.fillMaxWidth(),
        )
        AnimatedContent(
            targetState = tab,
            transitionSpec = { (fadeIn(tween(if (motionEnabled) 200 else 0, easing = DesktopEaseOut)) + slideInVertically(tween(if (motionEnabled) 240 else 0, easing = DesktopEaseOut)) { it / 28 }) togetherWith fadeOut(tween(if (motionEnabled) 110 else 0)) },
            label = "usage dashboard tab",
        ) { visibleTab ->
            if (visibleTab == DashboardTab.Overview) UsageOverview(history) else TrendsPanel(history)
        }
    }
}

/** Everything the Overview tab derives from the whole history, so it is worked out once per history and not once per frame. */
private class OverviewSummary(
    val stats: List<Pair<String, String>>,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val unpricedTokens: Long,
    val totalTokens: Long,
    val tokensByModel: Map<String, Long>,
    val tokensByTool: Map<String, Long>,
)

private fun summarizeOverview(history: List<HistoryPoint>, today: LocalDate, currency: io.github.theminionooo.tokenmonitor.data.storage.UsageCurrency): OverviewSummary {
    val totalTokens = history.sumOf { it.tokens }
    val unpricedTokens = history.sumOf { it.unpricedTokens }
    val tokensByModel = history.flatMap { it.perModel.entries }.groupingBy { it.key }.fold(0L) { sum, entry -> sum + entry.value.tokens }
    val tokensByTool = history.flatMap { it.perClient.entries }.groupingBy { it.key }.fold(0L) { sum, entry -> sum + entry.value.tokens }
    val topModel = tokensByModel.maxByOrNull { it.value }?.key.orEmpty()
    val stats = listOf(
        appText(R.string.ui_total_tokens_7ea54, "TOTAL TOKENS") to formatCompactTokens(totalTokens),
        (if (unpricedTokens > 0) appText(R.string.ui_known_cost_7f342, "KNOWN COST") else appText(R.string.ui_total_cost_b5ba2, "TOTAL COST")) to formatUsageCost(history.sumOf { it.costUsd }, unpricedTokens, compact = true, currency = currency),
        appText(R.string.ui_active_days_9ebaa, "ACTIVE DAYS") to history.count { it.tokens > 0 }.toString(),
        appText(R.string.ui_active_time_4dd80, "ACTIVE TIME") to formatActiveDuration(history.sumOf { it.activeTimeMs }),
        appText(R.string.ui_peak_day_07d84, "PEAK DAY") to formatCompactTokens(history.maxOfOrNull { it.tokens } ?: 0L),
        appText(R.string.ui_messages_85cda, "MESSAGES") to formatCompactTokens(history.sumOf { it.messages }),
        appText(R.string.ui_top_model_890fc, "TOP MODEL") to topModel.ifBlank { "—" },
    )
    return OverviewSummary(
        stats = stats,
        currentStreakDays = currentStreak(history, today),
        longestStreakDays = longestRecordedStreak(history, today),
        unpricedTokens = unpricedTokens,
        totalTokens = totalTokens,
        tokensByModel = tokensByModel,
        tokensByTool = tokensByTool,
    )
}

@Composable
internal fun UsageOverview(history: List<HistoryPoint>) {
    var activityMetricName by rememberSaveable { mutableStateOf(ActivityMetric.Cost.name) }
    val activityMetric = ActivityMetric.entries.firstOrNull { it.name == activityMetricName } ?: ActivityMetric.Cost
    if (history.isEmpty()) {
        MutedCopy(appText(R.string.ui_no_daily_history_is_available_yet_23cff, "No daily history is available yet."), modifier = Modifier.padding(vertical = 12.dp))
        return
    }
    val today = currentPresentationDate()
    val currency = LocalUsageCurrency.current
    val overview = remember(history, today, currency) { summarizeOverview(history, today, currency) }
    val heatmap = remember(history, activityMetric, today) { buildActivityHeatmap(history, endDate = today, metric = activityMetric) }
    val unpricedTokens = overview.unpricedTokens
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverviewStat(
                    appText(R.string.ui_current_streak_54d92, "CURRENT STREAK"),
                    formatTokens(overview.currentStreakDays.toLong()),
                    Modifier.weight(1f),
                )
                OverviewStat(
                    appText(R.string.ui_longest_recorded_streak, "LONGEST STREAK"),
                    formatTokens(overview.longestStreakDays.toLong()),
                    Modifier.weight(1f),
                )
            }
            MutedCopy(appText(R.string.ui_streak_recorded_history, "Streaks are based on recorded history."))
        }
        overview.stats.chunked(2).forEach { rowStats ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowStats.forEach { (label, value) -> OverviewStat(label, value, Modifier.weight(1f)) }
            }
        }
        if (unpricedTokens > 0) {
            MutedCopy(appText(R.string.ui_1_s_tokens_have_no_reported_price_cost_shading_uses_22e1d, "%1\$s tokens have no reported price. Cost shading uses known subtotals; choose Tokens to see all usage.", formatCompactTokens(unpricedTokens)))
        }
        CardGroup {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(appText(R.string.ui_token_activity_3a72e, "TOKEN ACTIVITY"), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            val metrics = listOf(appText(R.string.ui_tokens_00341, "TOKENS") to ActivityMetric.Tokens.name, appText(R.string.ui_cost_75fde, "COST") to ActivityMetric.Cost.name)
            ChoiceGroup(
                options = metrics,
                selected = activityMetricName,
                onSelect = { activityMetricName = it },
                modifier = Modifier.width(segmentedWidth(metrics.map { it.first }, preferred = 150.dp)),
            )
        }
        ActivityHeatmapGrid(heatmap, history)
        }
        CardGroup { OverviewBreakdown(appText(R.string.ui_by_model_available_history_0188e, "BY MODEL · AVAILABLE HISTORY"), overview.tokensByModel, overview.totalTokens, modelRows = true) }
        CardGroup { OverviewBreakdown(appText(R.string.ui_by_tool_available_history_63c3d, "BY TOOL · AVAILABLE HISTORY"), overview.tokensByTool, overview.totalTokens) }
    }
}

@Composable
private fun OverviewStat(label: String, value: String, modifier: Modifier = Modifier) {
    val depth = LocalPalette.current.depth
    Surface(color = if (depth == null) Overlay else Color.Transparent, border = if (depth == null) BorderStroke(1.dp, Line) else null, shape = MaterialTheme.shapes.small, modifier = if (depth == null) modifier else modifier.depthCard(depth, RoundedCornerShape(14.dp), 5.dp)) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun OverviewBreakdown(title: String, values: Map<String, Long>, totalTokens: Long, modelRows: Boolean = false) {
    if (values.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(title, color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        values.entries.sortedByDescending { it.value }.take(5).forEach { (name, tokens) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (modelRows) ModelMark(name, accentFor(name), size = 8.dp)
                    else UpstreamToolMark(name, accentFor(name), size = 8.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(if (modelRows) name else name.displayName(), color = Ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatCompactTokens(tokens), color = Ink, style = MaterialTheme.typography.bodySmall)
                    Text(String.format(Locale.US, "  %.1f%%", tokens.toDouble() / totalTokens.coerceAtLeast(1L) * 100.0), color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                UsageBar(tokens.toFloat() / values.values.maxOrNull().orEmptyAtLeastOne(), accentFor(name))
            }
        }
    }
}

private fun Long?.orEmptyAtLeastOne(): Long = (this ?: 1L).coerceAtLeast(1L)


@Composable
private fun TrendsPanel(history: List<HistoryPoint>) {
    var groupName by rememberSaveable { mutableStateOf(TrendGroup.Tool.name) }
    var styleName by rememberSaveable { mutableStateOf(TrendStyle.Bars.name) }
    var rangeName by rememberSaveable { mutableStateOf(TrendRange.Thirty.name) }
    val group = TrendGroup.entries.firstOrNull { it.name == groupName } ?: TrendGroup.Tool
    val style = TrendStyle.entries.firstOrNull { it.name == styleName } ?: TrendStyle.Bars
    val range = TrendRange.entries.firstOrNull { it.name == rangeName } ?: TrendRange.Thirty
    val today = currentPresentationDate()
    var tools by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var models by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val chosen = if (group == TrendGroup.Model) models else tools
    var choosing by rememberSaveable { mutableStateOf(false) }
    val trend = remember(history, range, group, today, chosen) {
        prepareTrends(history, group == TrendGroup.Model, range.days?.let { today.minusDays(it - 1L) }, today, chosen.toSet())
    }
    val total = trend.totalTokens.coerceAtLeast(1L)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val groups = listOf(appText(R.string.ui_by_tool_c2917, "BY TOOL") to TrendGroup.Tool.name, appText(R.string.ui_by_model_5d75a, "BY MODEL") to TrendGroup.Model.name)
        val styles = listOf(appText(R.string.ui_bars_1b402, "BARS") to TrendStyle.Bars.name, appText(R.string.ui_k_line_1dd2b, "K-LINE") to TrendStyle.KLine.name)
        ChoiceGroupPair(
            firstLabels = groups.map { it.first },
            secondLabels = styles.map { it.first },
            first = { modifier -> ChoiceGroup(options = groups, selected = groupName, onSelect = { groupName = it }, modifier = modifier) },
            second = { modifier -> ChoiceGroup(options = styles, selected = styleName, onSelect = { styleName = it }, modifier = modifier) },
        )
        ChoiceGroup(
            options = TrendRange.entries.map { it.label to it.name },
            selected = rangeName,
            onSelect = { rangeName = it },
            modifier = Modifier.fillMaxWidth(),
        )
        TrendFilterButton(chosen, group == TrendGroup.Model) { choosing = true }
        if (choosing) TrendFilterDialog(history, group == TrendGroup.Model, chosen, { if (group == TrendGroup.Model) models = it else tools = it }) { choosing = false }
        CardGroup {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) {
                Text(formatCompactTokens(trend.totalTokens), color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(appText(R.string.ui_1_s_recorded_days_2_s_adaa3, "%1\$s recorded days · %2\$s", trend.days.size, displayUsageCost(trend.days.sumOf { it.costUsd }, trend.days.sumOf { it.unpricedTokens })), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Text(if (group == TrendGroup.Tool) appText(R.string.ui_by_tool_c2917, "BY TOOL") else appText(R.string.ui_by_model_5d75a, "BY MODEL"), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        if (style == TrendStyle.Bars) {
            StackedTrendChart(trend = trend, height = 178.dp)
        } else {
            CandleTrendChart(trend = trend, height = 178.dp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(trend.start.toString(), color = Muted, style = MaterialTheme.typography.labelSmall)
            Text(trend.end.toString(), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        if (trend.missingDays > 0) Text(appText(R.string.ui_1_s_days_have_no_observation_gaps_are_left_blank_636e3, "%1\$s days have no observation; gaps are left blank.", trend.missingDays), color = Muted, style = MaterialTheme.typography.labelSmall)
        if (style == TrendStyle.KLine) Text(appText(R.string.ui_each_candle_covers_up_to_1_s_consecutive_recorded_da_a073f, "Each candle covers up to %1\$s consecutive recorded days: first, last, highest and lowest daily totals.", trendCandleDays(trend.calendarDays)), color = Muted, style = MaterialTheme.typography.labelSmall)
        if (style == TrendStyle.Bars && trend.days.any { it.inconsistentAttribution }) Text(appText(R.string.ui_some_reported_breakdowns_conflict_with_their_daily_t_f9fb6, "Some reported breakdowns conflict with their daily totals. Those days are shown as unattributed."), color = Muted, style = MaterialTheme.typography.labelSmall)
        if (style == TrendStyle.Bars) {
            val colors = trendSeriesColors(LocalPalette.current, trend.series)
            trend.series.forEachIndexed { index, series ->
                val value = trend.days.sumOf { it.segments[series] ?: 0L }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(colors[index], size = 8.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(series.name?.let { if (series.other || group == TrendGroup.Model) it else it.displayName() } ?: appText(R.string.ui_unattributed_61047, "Unattributed"), color = Ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatCompactTokens(value), color = Ink, style = MaterialTheme.typography.bodySmall)
                    Text(String.format(Locale.US, "  %.1f%%", value.toDouble() / total * 100.0), color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        }
    }
}

@Composable
internal fun StackedTrendChart(trend: TrendPresentation, height: androidx.compose.ui.unit.Dp) {
    val reveal = rememberChartReveal(Triple(trend.start, trend.end, trend.series))
    val palette = LocalPalette.current
    val colors = remember(palette, trend.series) { trendSeriesColors(palette, trend.series) }
    Canvas(modifier = Modifier.fillMaxWidth().height(height).semantics { contentDescription = trendChartDescription(trend, false) }) {
        if (trend.days.isEmpty()) return@Canvas
        val maximum = max(1f, trend.days.maxOf { it.tokens }.toFloat()) / reveal.coerceAtLeast(0.001f)
        val slot = size.width / trend.calendarDays
        val barWidth = slot * 0.66f
        repeat(4) { tick ->
            val y = size.height * tick / 3f
            drawLine(palette.line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        trend.days.forEach { day ->
            if (day.tokens == 0L) {
                val left = trend.dayOffset(day.date) * slot + (slot - barWidth) / 2f
                drawLine(palette.muted, Offset(left, size.height - 1.dp.toPx()), Offset(left + barWidth, size.height - 1.dp.toPx()), strokeWidth = 1.dp.toPx())
            }
            var bottom = size.height
            trend.series.forEachIndexed { seriesIndex, series ->
                val value = day.segments[series] ?: 0L
                if (value <= 0) return@forEachIndexed
                val segmentHeight = size.height * value.toFloat() / maximum
                val left = trend.dayOffset(day.date) * slot + (slot - barWidth) / 2f
                drawRect(colors[seriesIndex], topLeft = Offset(left, bottom - segmentHeight), size = Size(barWidth, segmentHeight))
                bottom -= segmentHeight
            }
        }
    }
}

@Composable
internal fun CandleTrendChart(trend: TrendPresentation, height: androidx.compose.ui.unit.Dp) {
    val reveal = rememberChartReveal(trend.start to trend.end)
    val palette = LocalPalette.current
    val candles = remember(trend) { trendCandles(trend) }
    Canvas(modifier = Modifier.fillMaxWidth().height(height).alpha(reveal).semantics { contentDescription = trendChartDescription(trend, true) }) {
        if (trend.days.isEmpty()) return@Canvas
        val maximum = max(1f, trend.days.maxOf { it.tokens }.toFloat())
        val dayWidth = size.width / trend.calendarDays
        repeat(4) { tick ->
            val y = size.height * tick / 3f
            drawLine(palette.line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        fun y(value: Long) = size.height - size.height * value.toFloat() / maximum
        candles.forEach { candle ->
            val first = trend.dayOffset(candle.first)
            val last = trend.dayOffset(candle.last)
            val x = (first + last + 1) * dayWidth / 2f
            val bodyWidth = (last - first + 1) * dayWidth * 0.45f
            val color = if (candle.close >= candle.open) palette.chart else palette.orange
            drawLine(color, Offset(x, y(candle.high)), Offset(x, y(candle.low)), strokeWidth = 1.dp.toPx())
            val bodyHeight = max(2.dp.toPx(), kotlin.math.abs(y(candle.open) - y(candle.close)))
            val top = minOf(y(candle.open), y(candle.close)).coerceAtMost(size.height - bodyHeight)
            drawRect(color, topLeft = Offset(x - bodyWidth / 2f, top), size = Size(bodyWidth, bodyHeight))
        }
    }
}

private fun trendSeriesColor(palette: Palette, index: Int): Color =
    listOf(Color(0xFF4FA6B5), Color(0xFFCF7C5C), Color(0xFF8B8B87), palette.purple, palette.yellow, palette.blue, palette.success, palette.danger)[index % 8]

/**
 * One colour per series. A layered theme gives a tool or model the colour it has on every other page, unless an
 * earlier series in the same chart already looks like that.
 */
internal fun trendSeriesColors(palette: Palette, series: List<TrendSeries>): List<Color> {
    val depth = palette.depth ?: return series.mapIndexed { index, item -> if (item.name == null) palette.muted else trendSeriesColor(palette, index) }
    val used = mutableListOf<Color>()
    fun free(color: Color) = used.none { abs(it.red - color.red) + abs(it.green - color.green) + abs(it.blue - color.blue) < 0.22f }
    return series.map { item ->
        val own = item.name?.takeUnless { item.other }?.let(palette::toolColor)
        val color = when {
            item.name == null -> palette.muted
            own != null && free(own) -> own
            else -> (depth.hues + palette.accent + palette.ink).firstOrNull(::free) ?: depth.hue(used.size)
        }
        color.also { used += it }
    }
}
