package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.runtime.Composable
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.RankingMetric
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod

internal data class ToolUsagePresentation(val usage: UsagePeriod, val splitsOllama: Boolean = false)

internal fun UsagePeriod.forTools(rankingMetric: RankingMetric): ToolUsagePresentation {
    if (rankingMetric != RankingMetric.Tokens) return ToolUsagePresentation(this)
    val codex = clients["codex"] ?: return ToolUsagePresentation(this)
    val moved = minOf(codexOllamaTokens, codex)
    val ollama = clients["ollama"] ?: 0L
    if (moved <= 0 || ollama > Long.MAX_VALUE - moved) return ToolUsagePresentation(this)

    val split = clients.toMutableMap()
    // Retain the reported Codex cost even if Ollama accounts for all its tokens.
    val hasCodexCost = "codex" in clientCosts || (clientUnpricedTokens["codex"] ?: 0) > 0
    if (moved == codex && !hasCodexCost) split.remove("codex") else split["codex"] = codex - moved
    split["ollama"] = ollama + moved

    // The Hub has no model or component totals for the moved tokens.
    val affected = listOf("codex", "ollama")
    return ToolUsagePresentation(
        copy(
            clients = split,
            clientModels = clientModels - affected,
            clientCacheReads = clientCacheReads - affected,
            clientOutputs = clientOutputs - affected,
            clientUnclassifiedTokens = clientUnclassifiedTokens - affected,
        ),
        splitsOllama = true,
    )
}

internal fun includingOllama(value: String): String =
    appText(R.string.ui_including_ollama, "%1\$s · includes Ollama", value)

@Composable
internal fun breakdownCostDetail(
    name: String,
    costs: Map<String, Double>,
    unpriced: Map<String, Long>,
    codexIncludesOllama: Boolean,
): String? {
    val missing = unpriced[name] ?: 0
    if (name !in costs && missing == 0L) return null
    val detail = displayUsageCost(costs[name] ?: 0.0, missing)
    return if (codexIncludesOllama && name == "codex") includingOllama(detail) else detail
}
