package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.RankingMetric

/*
 * Tools and Models lists with proportional bars and token component details.
 */
internal fun LazyListScope.breakdownItems(
    tokens: Map<String, Long>,
    costs: Map<String, Double>,
    cacheReads: Map<String, Long>,
    outputs: Map<String, Long>,
    unclassified: Map<String, Long>,
    emptyMessage: String,
    rankingMetric: RankingMetric,
    modelRows: Boolean = false,
    showMissingCost: Boolean = false,
    onToolSelected: ((String) -> Unit)? = null,
    unpriced: Map<String, Long> = emptyMap(),
    displayOptions: DisplayOptions = DisplayOptions(),
    modelQuery: String = "",
    toolModels: Map<String, Map<String, Long>> = emptyMap(),
    codexIncludesOllama: Boolean = false,
) {
    val query = modelQuery.trim()
    val visible = if (query.isEmpty()) tokens else tokens.filterKeys { it.contains(query, ignoreCase = true) }
    if (visible.isEmpty()) {
        item {
            val message = if (tokens.isNotEmpty() && query.isNotEmpty())
                appText(R.string.ui_no_models_match_search, "No models match your search.") else emptyMessage
            MutedCopy(message, modifier = Modifier.padding(vertical = 12.dp))
        }
    } else {
        val maximum = tokens.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val ordered = if (modelRows) visible.entries.sortedByDescending { (name, count) -> if (rankingMetric == RankingMetric.Cost) costs[name] ?: 0.0 else count.toDouble() }
            else io.github.theminionooo.tokenmonitor.data.storage.orderedTools(tokens, costs, displayOptions.copy(rankingMetric = rankingMetric))
        // The widget's stacked tool split, shown above the tool rows so the mix reads at a glance.
        if (!modelRows && query.isEmpty() && ordered.size >= 2) item(key = "tool-share") { ToolShareSummary(ordered.map { it.key to it.value }) }
        items(ordered, key = { it.key }) { (name, count) ->
            DesktopUsageRow(
                name = name,
                totalTokens = count,
                detail = breakdownCostDetail(name, costs, unpriced, codexIncludesOllama)
                    ?: if (showMissingCost) appText(R.string.ui_spending_cost_unavailable, "Cost not reported") else "",
                ratio = count.toFloat() / maximum,
                cacheReadTokens = cacheReads[name] ?: 0L,
                outputTokens = outputs[name] ?: 0L,
                unclassifiedTokens = unclassified[name] ?: 0L,
                modelRow = modelRows,
                onToolSelected = onToolSelected,
                topModels = if (modelRows) emptyList() else toolModels[name].orEmpty().entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(2).map { it.key to it.value },
            )
        }
    }
}

@Composable
internal fun DesktopUsageRow(
    name: String,
    totalTokens: Long,
    detail: String,
    ratio: Float,
    cacheReadTokens: Long,
    outputTokens: Long,
    unclassifiedTokens: Long,
    modelRow: Boolean,
    onToolSelected: ((String) -> Unit)? = null,
    topModels: List<Pair<String, Long>> = emptyList(),
) {
    val hasBreakdown = cacheReadTokens > 0 || outputTokens > 0 || unclassifiedTokens > 0
    var expanded by rememberSaveable(name) { mutableStateOf(false) }
    val motionEnabled = LocalInteractionMotion.current
    val rowModifier = if (onToolSelected != null) {
        Modifier.fillMaxWidth().layerCard().clickable(onClickLabel = appText(R.string.ui_models_used_through_1_s_0366e, "Models used through %1\$s", name)) { onToolSelected(name) }.cardInset().padding(vertical = 2.dp)
    } else if (hasBreakdown) {
        Modifier.fillMaxWidth().layerCard().clickable { expanded = !expanded }.cardInset().padding(vertical = 2.dp)
    } else {
        Modifier.fillMaxWidth().layerCard().cardInset().padding(vertical = 2.dp)
    }
    Column(modifier = rowModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (modelRow) ModelMark(name, accentFor(name), size = 10.dp, tile = true)
            else UpstreamToolMark(name, accentFor(name), size = 10.dp, tile = true)
            Spacer(Modifier.width(8.dp))
            Text(if (modelRow) name else name.displayName(), color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = rowNameLines(), overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                RowTokenValue(totalTokens)
                if (detail.isNotBlank()) Text(detail, color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        UsageBar(ratio, accentFor(name))
        // A tool's top models, so the Tools view answers "which models?" without a tap.
        if (topModels.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 3.dp, bottom = 2.dp)) {
            topModels.forEach { (model, tokens) ->
                Text(
                    "$model ${formatCompactTokens(tokens)}", color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).border(1.dp, Line, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = expanded && hasBreakdown,
            enter = fadeIn(tween(if (motionEnabled) 160 else 0)) + expandVertically(tween(if (motionEnabled) 240 else 0, easing = DesktopEaseOut)),
            exit = fadeOut(tween(if (motionEnabled) 100 else 0)) + shrinkVertically(tween(if (motionEnabled) 180 else 0, easing = DesktopEaseOut)),
        ) {
            TokenComponentBreakdown(
                totalTokens = totalTokens,
                cacheReadTokens = cacheReadTokens,
                outputTokens = outputTokens,
                unclassifiedTokens = unclassifiedTokens,
            )
        }
        RowDivider()
    }
}

@Composable
internal fun TokenComponentBreakdown(
    totalTokens: Long,
    cacheReadTokens: Long,
    outputTokens: Long,
    unclassifiedTokens: Long,
) {
    val unclassified = unclassifiedTokens.coerceIn(0L, totalTokens)
    val classified = totalTokens - unclassified
    val cacheRead = cacheReadTokens.coerceIn(0L, classified)
    val output = outputTokens.coerceIn(0L, classified - cacheRead)
    val cacheMiss = (classified - cacheRead - output).coerceAtLeast(0L)
    val input = cacheRead + cacheMiss
    val hit = if (input > 0) cacheRead.toDouble() / input * 100.0 else 0.0
    val miss = if (input > 0) 100.0 - hit else 0.0
    val rows = buildList {
        add(Triple(appText(R.string.ui_input_cache_hit_5b6f7, "Input (Cache Hit)"), cacheRead, hit))
        add(Triple(appText(R.string.ui_input_cache_miss_08248, "Input (Cache Miss)"), cacheMiss, miss))
        add(Triple(appText(R.string.ui_output_4bed3, "Output"), output, null))
        if (unclassified > 0) add(Triple(appText(R.string.ui_unclassified_390c4, "Unclassified"), unclassified, null))
    }
    Column(modifier = Modifier.padding(start = rowIndent(), end = 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        rows.forEach { (label, value, percent) ->
            Row {
                Text(label, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                percent?.let { Text(formatShare(it / 100.0), color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 12.dp)) }
                Text(formatTokens(value), color = Ink, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun ToolShareSummary(tools: List<Pair<String, Long>>) {
    val total = tools.sumOf { it.second }.coerceAtLeast(1L)
    val shown = tools.take(4)
    Column(modifier = Modifier.fillMaxWidth().then(if (LocalPalette.current.depth == null) Modifier.padding(top = 2.dp, bottom = 10.dp) else Modifier.layerCard().cardInset(vertical = 14.dp)), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StackedUsageBar(1f, tools.map { (name, count) -> accentFor(name) to count.toFloat() }, height = 8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            shown.forEach { (name, count) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(accentFor(name), size = 6.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("${name.displayName()} ${formatShare(count.toDouble() / total)}", color = Ink, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}
