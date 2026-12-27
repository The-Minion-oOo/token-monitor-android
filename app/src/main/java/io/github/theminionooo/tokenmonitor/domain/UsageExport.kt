package io.github.theminionooo.tokenmonitor.domain

import java.math.BigDecimal

/** The desktop's export files, so a spreadsheet made for one reads the other. */
internal enum class UsageExport(val fileName: String) {
    Tools("token-monitor-daily"),
    Models("token-monitor-daily-models"),
}

/** One row per day and tool or model. Only dates, names and figures: no devices, accounts, projects or sessions. */
internal fun usageCsv(history: List<HistoryPoint>, export: UsageExport): String {
    val columns = if (export == UsageExport.Tools) listOf("date", "tool", "tokens", "cost_usd")
        else listOf("date", "model", "input_tokens", "output_tokens", "cache_read_tokens", "cache_write_tokens", "unclassified_tokens", "total_tokens", "cost_usd")
    val rows = history.asSequence().flatMap { day ->
        val date = day.label.take(10)
        if (export == UsageExport.Tools) day.perClient.asSequence().map { (tool, value) -> listOf(date, tool, value.tokens, cost(value)) }
        else day.perModel.asSequence().map { (model, value) -> listOf(date, model) + components(day, value) + value.tokens + cost(value) }
    }
    // The byte order mark makes Excel read the names as UTF-8.
    return (sequenceOf<List<Any>>(columns) + rows).joinToString("\r\n", "\uFEFF", "\r\n") { row -> row.joinToString(",") { csvCell(it.toString()) } }
}

private fun cost(value: HistoryAttribution): String = BigDecimal.valueOf(value.costUsd).stripTrailingZeros().toPlainString()

/** Input, output, cache read, cache write and unclassified tokens. Parts that exceed the total leave all of it unclassified. */
private fun components(day: HistoryPoint, value: HistoryAttribution): List<Long> {
    val known = value.outputTokens + value.cacheReadTokens + value.cacheWriteTokens
    if (known > value.tokens) return listOf(0, 0, 0, 0, value.tokens)
    val rest = value.tokens - known
    // A model without the field reads as fully unclassified, which a day with a known split overrules.
    val unclassified = if (day.tokenComponentsAvailable && value.unclassifiedTokens >= value.tokens) 0 else minOf(rest, value.unclassifiedTokens)
    return listOf(rest - unclassified, value.outputTokens, value.cacheReadTokens, value.cacheWriteTokens, unclassified)
}

private fun csvCell(value: String): String =
    if (value.any { it in ",\"\r\n" }) "\"${value.replace("\"", "\"\"")}\"" else value
