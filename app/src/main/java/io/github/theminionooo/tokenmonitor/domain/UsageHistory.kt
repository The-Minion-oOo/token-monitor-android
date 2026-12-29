package io.github.theminionooo.tokenmonitor.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A preview may omit attribution already fetched from the history endpoint, and never carries message counts. */
fun mergeUsageHistory(saved: List<HistoryPoint>, incoming: List<HistoryPoint>): List<HistoryPoint> {
    val points = saved.associateBy { it.label }.toMutableMap()
    incoming.forEach { next ->
        val old = points[next.label]
        points[next.label] = if (old != null && old.tokens == next.tokens && old.costUsd == next.costUsd && old.unpricedTokens == next.unpricedTokens) {
            val keepComponents = old.tokenComponentsAvailable && !next.tokenComponentsAvailable
            next.copy(
                cacheReadTokens = if (keepComponents) old.cacheReadTokens else next.cacheReadTokens,
                cacheWriteTokens = if (keepComponents) old.cacheWriteTokens else next.cacheWriteTokens,
                outputTokens = if (keepComponents) old.outputTokens else next.outputTokens,
                unclassifiedTokens = if (keepComponents) old.unclassifiedTokens else next.unclassifiedTokens,
                tokenComponentsAvailable = old.tokenComponentsAvailable || next.tokenComponentsAvailable,
                perClient = next.perClient.ifEmpty { old.perClient },
                perModel = next.perModel.ifEmpty { old.perModel },
                messages = maxOf(old.messages, next.messages),
            )
        } else next.copy(messages = maxOf(old?.messages ?: 0, next.messages))
    }
    return points.values.sortedBy { it.label }
}

/** Calendar filtering does not turn absent observations into zero usage. */
fun historyInRange(points: List<HistoryPoint>, start: LocalDate, end: LocalDate): List<HistoryPoint> =
    points.mapNotNull { point ->
        val date = runCatching { LocalDate.parse(point.label.take(10)) }.getOrNull()
        if (date != null && !date.isBefore(start) && !date.isAfter(end)) date to point else null
    }.toMap().toSortedMap().values.toList()

internal fun retainDeviceHistories(incoming: List<DeviceUsage>, previous: List<DeviceUsage>): List<DeviceUsage> {
    if (previous.isEmpty()) return incoming
    val saved = previous.groupBy { it.id }
    val counts = incoming.groupingBy { it.id }.eachCount()
    return incoming.map { device ->
        val id = device.id
        val old = if (id.isNotBlank() && counts[id] == 1) saved[id]?.singleOrNull() else null
        if (old != null && device.history.daily.isEmpty() && device.history.monthly.isEmpty()) {
            device.copy(history = old.history, historyAvailable = device.historyAvailable ?: old.historyAvailable)
        } else device
    }
}

fun snapshotDate(snapshot: HubSnapshot, zone: ZoneId = ZoneId.systemDefault()): LocalDate? =
    runCatching { Instant.parse(snapshot.stats.updatedAt).atZone(zone).toLocalDate() }.getOrNull()
        ?: snapshot.capturedAt.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }

/**
 * Share the same current-day observation across Home, Trends, comparisons, and widgets.
 * The Hub's "today" follows the desktop's calendar and its zone is not sent, so the phone's date is
 * only a guess: the Hub's own newest row says which day the live totals belong to.
 */
fun usageHistory(snapshot: HubSnapshot): List<HistoryPoint> = usageHistory(usageHistoryInput(snapshot))

/** Only values that affect daily history; session activity and transport timestamps within a day do not. */
internal data class UsageHistoryInput(
    val saved: List<HistoryPoint>,
    val preview: List<HistoryPoint>,
    val sourceDate: LocalDate?,
    val live: HistoryPoint?,
)

internal fun usageHistoryInput(snapshot: HubSnapshot, includeLive: Boolean = true): UsageHistoryInput {
    if (!includeLive) return UsageHistoryInput(snapshot.history.daily, snapshot.stats.historyPreview.daily, null, null)

    fun attribution(tokens: Map<String, Long>, costs: Map<String, Double>, reads: Map<String, Long>, outputs: Map<String, Long>, writes: Map<String, Long>, unknown: Map<String, Long>, unpriced: Map<String, Long>) =
        tokens.mapValues { (key, value) -> HistoryAttribution(value, costs[key] ?: 0.0, reads[key] ?: 0, writes[key] ?: 0, outputs[key] ?: 0, unknown[key] ?: 0, unpriced[key] ?: 0) }
    val live = snapshot.stats.periods["today"]?.let { period ->
        HistoryPoint(
            label = "", tokens = period.totalTokens, costUsd = period.costUsd,
            perClient = attribution(period.clients, period.clientCosts, period.clientCacheReads, period.clientOutputs, period.clientCacheWrites, period.clientUnclassifiedTokens, period.clientUnpricedTokens),
            perModel = attribution(period.models, period.modelCosts, period.modelCacheReads, period.modelOutputs, period.modelCacheWrites, period.modelUnclassifiedTokens, period.modelUnpricedTokens),
            unpricedTokens = period.unpricedTokens,
            // Stats carry messages per session only; the day's own count comes with the full history.
            messages = period.sessions.sumOf { it.messageCount.toLong() },
            clientModels = period.clientModels,
            clientModelCosts = period.clientModelCosts,
            clientModelUnpricedTokens = period.clientModelUnpricedTokens,
            codexOllamaTokens = period.codexOllamaTokens,
            codexOllamaModels = period.codexOllamaModels,
        )
    }
    return UsageHistoryInput(snapshot.history.daily, snapshot.stats.historyPreview.daily, snapshotDate(snapshot), live)
}

internal fun usageHistory(input: UsageHistoryInput): List<HistoryPoint> {
    val history = mergeUsageHistory(input.saved, input.preview).associateBy { it.label.take(10) }.toMutableMap()
    val phoneDay = input.sourceDate ?: return history.values.sortedBy { it.label }
    val live = input.live ?: return history.values.sortedBy { it.label }
    val latest = history.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.maxOrNull()
    val day = when {
        latest == null || latest == phoneDay -> phoneDay
        // The desktop is already on a later date than the phone.
        latest > phoneDay -> latest
        // The phone is a day ahead (or a freshness frame moved updatedAt past midnight) but the totals are still the Hub's last row.
        latest == phoneDay.minusDays(1) && live.tokens > 0 && history[latest.toString()]?.tokens == live.tokens -> latest
        else -> phoneDay
    }
    val existing = history[day.toString()]
    if (live.tokens == 0L && existing != null && existing.tokens > 0) return history.values.sortedBy { it.label }
    history[day.toString()] = live.copy(
        label = day.toString(),
        // Neither count shrinks during a day, so the larger one is the newer one.
        messages = maxOf(existing?.messages ?: 0, live.messages), activeTimeMs = existing?.activeTimeMs ?: 0,
    )
    return history.values.sortedBy { it.label }
}

data class UsageComparison(val current: List<HistoryPoint>, val previous: List<HistoryPoint>, val days: Int) {
    val complete: Boolean get() = current.size == days && previous.size == days
    val tokenDelta: Long get() = current.sumOf { it.tokens } - previous.sumOf { it.tokens }
    val percentChange: Double? get() = previous.sumOf { it.tokens }.takeIf { complete && it > 0 }?.let { tokenDelta * 100.0 / it }
    fun drivers(byModel: Boolean): List<Pair<String, Long>> {
        if (!complete || (current + previous).any { point ->
            (if (byModel) point.perModel else point.perClient).values.sumOf { it.tokens } != point.tokens
        }) return emptyList()
        fun totals(points: List<HistoryPoint>) = points.flatMap { (if (byModel) it.perModel else it.perClient).entries }
            .groupBy { it.key }.mapValues { (_, entries) -> entries.sumOf { it.value.tokens } }
        val recent = totals(current)
        val earlier = totals(previous)
        return (recent.keys + earlier.keys).map { it to ((recent[it] ?: 0) - (earlier[it] ?: 0)) }
            .sortedByDescending { kotlin.math.abs(it.second.toDouble()) }
    }
}

/** Equal, completed calendar windows. Today is excluded to avoid comparing a partial day. */
fun compareUsage(points: List<HistoryPoint>, today: LocalDate, days: Int = 7): UsageComparison {
    require(days > 0)
    return UsageComparison(
        historyInRange(points, today.minusDays(days.toLong()), today.minusDays(1)),
        historyInRange(points, today.minusDays(days * 2L), today.minusDays(days + 1L)), days,
    )
}
