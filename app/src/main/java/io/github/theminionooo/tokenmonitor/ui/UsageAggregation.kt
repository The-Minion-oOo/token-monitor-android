package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.domain.DeviceUsage
import io.github.theminionooo.tokenmonitor.domain.FixedRangePublication
import io.github.theminionooo.tokenmonitor.domain.FixedRangeTotals
import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.UsagePeriod
import io.github.theminionooo.tokenmonitor.domain.UsageHistoryInput
import io.github.theminionooo.tokenmonitor.domain.usageHistory
import io.github.theminionooo.tokenmonitor.domain.historyInRange
import io.github.theminionooo.tokenmonitor.domain.usageHistoryInput
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

internal enum class DashboardPeriod(private val englishLabel: String, val statsKey: String? = null) {
    Today("DAY", "today"),
    Month("MONTH", "month"),
    Yesterday("YDAY"),
    Week("WEEK"),
    Last7("7 DAYS"),
    Last30("30 DAYS"),
    AllTime("TOTAL", "allTime");

    val label: String get() = displayLabel(englishLabel)

    fun usage(snapshot: HubSnapshot): UsagePeriod = when (this) {
        Today -> snapshot.today
        Month -> snapshot.month
        Yesterday, Week, Last7, Last30 -> rollingUsage(historyInput(snapshot), LocalDate.now())
        AllTime -> snapshot.allTime
    }

    fun historyInput(snapshot: HubSnapshot): UsageHistoryInput =
        usageHistoryInput(snapshot, includeLive = this != Yesterday)

    fun rollingUsage(input: UsageHistoryInput, date: LocalDate): UsagePeriod {
        // A cached or cross-zone snapshot can still report its previous "today".
        val history = usageHistory(if (this == Yesterday && input.live != null) input.copy(live = null) else input)
        return aggregateHistoryPoints(history, historyRange(date))
    }

    fun usage(device: DeviceUsage, date: LocalDate = LocalDate.now()): UsagePeriod = when (this) {
        Today -> device.periods["today"] ?: UsagePeriod()
        Month -> device.periods["month"] ?: UsagePeriod()
        Yesterday -> aggregateHistoryPoints(device.history.daily, historyRange(date))
        Week, Last7, Last30 -> aggregateDeviceHistory(device, historyRange(date))
        AllTime -> device.periods["allTime"] ?: UsagePeriod()
    }

    fun withFixedRangeAttribution(
        snapshot: HubSnapshot,
        history: UsagePeriod,
        date: LocalDate,
        indexes: Map<FixedRangePublication, List<FixedRangeTotals>>,
    ): UsagePeriod {
        if (statsKey != null || indexes.isEmpty()) return history
        val window = historyRange(date)
        val held = indexes.entries.associateBy { it.key.deviceId }
        val devices = snapshot.stats.devices.map { device ->
            usage(device, date) to held[device.id]?.let { (publication, ranges) -> ranges.usageFor(device, publication, window) }
        }
        if (devices.none { (_, fixed) -> fixed != null }) return history
        val baseline = devices.fold(UsagePeriod()) { sum, (fallback, _) -> sum + fallback }
        // A current device scan can revise its history. Replace each device at most once, and only
        // when the device history reconstructs the aggregate being replaced.
        if (!baseline.hasSameTokenTotals(history)) return history
        return devices.fold(UsagePeriod()) { sum, (fallback, fixed) -> sum + (fixed ?: fallback) }
    }

    internal fun historyRange(date: LocalDate): ClosedRange<LocalDate> = when (this) {
        Month -> date.withDayOfMonth(1)..date
        Yesterday -> date.minusDays(1).let { it..it }
        Week -> startOfCurrentWeek(date)..date
        Last7 -> date.minusDays(6)..date
        Last30 -> date.minusDays(29)..date
        else -> error("$this has no range of days")
    }

    companion object {
        val rangeChoices = listOf(Month, Yesterday, Week, Last7, Last30)
    }
}

/**
 * An index describes one upload. After a newer one, its completed days still hold and the device's live
 * Today replaces the day that was in progress. Anything else returns to dated history.
 */
private fun List<FixedRangeTotals>.usageFor(
    device: DeviceUsage,
    publication: FixedRangePublication,
    window: ClosedRange<LocalDate>,
): UsagePeriod? {
    val indexedToday = maxOfOrNull { it.end } ?: return null
    if (publication.observedAt == device.updatedAt) {
        if (window.endInclusive <= indexedToday) return usageIn(window)
        // The device has been asleep since its last day, so its index covers all it can have used. Dated
        // history can still hold a later row after a time zone change.
        if (historyInRange(device.history.daily, indexedToday.plusDays(1), window.endInclusive).any { it.tokens > 0 }) return null
        return if (indexedToday < window.start) UsagePeriod() else usageIn(window.start..indexedToday)
    }
    if (window.endInclusive < indexedToday) return usageIn(window)
    if (window.endInclusive != indexedToday || device.usageDate() != indexedToday) return null
    val live = device.periods["today"] ?: return null
    if (window.start == indexedToday) return UsagePeriod() + live
    return usageIn(window.start..indexedToday.minusDays(1))?.plus(live)
}

/** False while the held index can carry this device through its newer uploads. */
internal fun Map<FixedRangePublication, List<FixedRangeTotals>>.needsFixedRange(
    device: DeviceUsage,
    publication: FixedRangePublication,
    expired: Boolean,
): Boolean {
    val (held, ranges) = entries.firstOrNull { it.key.deviceId == device.id } ?: return true
    if (held.observedAt == publication.observedAt) return held.revision != publication.revision
    val today = device.usageDate()
    return expired || ranges.none { it.start == today && it.end == today }
}

private fun DeviceUsage.usageDate(): LocalDate? =
    runCatching { java.time.Instant.parse(updatedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }.getOrNull()

private fun List<FixedRangeTotals>.usageIn(window: ClosedRange<LocalDate>): UsagePeriod? {
    firstOrNull { it.start == window.start && it.end == window.endInclusive }?.let { return it.usage }
    val days = filter { it.start == it.end && it.key == it.start.toString() }.associateBy { it.start }
    return generateSequence(window.start) { it.plusDays(1) }.takeWhile { it <= window.endInclusive }
        .fold(UsagePeriod()) { total, date -> total + (days[date]?.usage ?: return null) }
}

private fun UsagePeriod.hasSameTokenTotals(other: UsagePeriod): Boolean =
    totalTokens == other.totalTokens &&
        clients.filterValues { it != 0L } == other.clients.filterValues { it != 0L } &&
        models.filterValues { it != 0L } == other.models.filterValues { it != 0L }

private fun aggregateDeviceHistory(device: DeviceUsage, range: ClosedRange<LocalDate>): UsagePeriod {
    val sourceDate = device.usageDate()
    val current = device.periods["today"]
    if (sourceDate == null || current == null || sourceDate !in range) {
        return aggregateHistoryPoints(device.history.daily, range)
    }
    val retained = aggregateHistoryPoints(device.history.daily.filterNot { it.label.take(10) == sourceDate.toString() }, range)
    return retained + current
}

internal fun periodRangeLabel(period: DashboardPeriod): String = when (period) {
    DashboardPeriod.Month -> displayLabel("This month")
    DashboardPeriod.Yesterday -> displayLabel("Yesterday")
    DashboardPeriod.Week -> displayLabel("This week")
    DashboardPeriod.Last7 -> displayLabel("Last 7 days")
    DashboardPeriod.Last30 -> displayLabel("Last 30 days")
    else -> period.label
}

private fun startOfCurrentWeek(today: LocalDate): LocalDate {
    val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    var cursor = today
    while (cursor.dayOfWeek != firstDay) cursor = cursor.minusDays(1)
    return cursor
}

private fun aggregateHistoryPoints(points: List<HistoryPoint>, range: ClosedRange<LocalDate>): UsagePeriod {
    val selected = historyInRange(points, range.start, range.endInclusive)
    var clientModels = emptyMap<String, Map<String, Long>>()
    var clientModelCosts = emptyMap<String, Map<String, Double>>()
    var clientModelUnpricedTokens = emptyMap<String, Map<String, Long>>()
    var ollama = emptyMap<String, Long>()
    val clientTotals = mutableMapOf<String, HistoryAttribution>()
    val modelTotals = mutableMapOf<String, HistoryAttribution>()
    selected.forEach { point ->
        point.perClient.forEach { (key, value) -> clientTotals.mergeAttribution(key, value) }
        point.perModel.forEach { (key, value) -> modelTotals.mergeAttribution(key, value) }
        clientModels = mergeToolModels(clientModels, point.clientModels, Map<String, Long>::plusCounts)
        clientModelCosts = mergeToolModels(clientModelCosts, point.clientModelCosts, Map<String, Double>::plusCosts)
        clientModelUnpricedTokens = mergeToolModels(clientModelUnpricedTokens, point.clientModelUnpricedTokens, Map<String, Long>::plusCounts)
        if (point.codexOllamaModels.isNotEmpty()) ollama = ollama.plusCounts(point.codexOllamaModels)
    }
    return UsagePeriod(
        totalTokens = selected.sumOf { it.tokens },
        costUsd = selected.sumOf { it.costUsd },
        unpricedTokens = selected.sumOf { it.unpricedTokens },
        clientUnpricedTokens = clientTotals.mapValues { it.value.unpricedTokens },
        modelUnpricedTokens = modelTotals.mapValues { it.value.unpricedTokens },
        clients = clientTotals.mapValues { it.value.tokens },
        clientCosts = clientTotals.mapValues { it.value.costUsd },
        models = modelTotals.mapValues { it.value.tokens },
        modelCosts = modelTotals.mapValues { it.value.costUsd },
        clientCacheReads = clientTotals.mapValues { it.value.cacheReadTokens },
        clientCacheWrites = clientTotals.mapValues { it.value.cacheWriteTokens },
        clientOutputs = clientTotals.mapValues { it.value.outputTokens },
        clientUnclassifiedTokens = clientTotals.mapValues { it.value.unclassifiedTokens },
        modelCacheReads = modelTotals.mapValues { it.value.cacheReadTokens },
        modelCacheWrites = modelTotals.mapValues { it.value.cacheWriteTokens },
        modelOutputs = modelTotals.mapValues { it.value.outputTokens },
        modelUnclassifiedTokens = modelTotals.mapValues { it.value.unclassifiedTokens },
        clientModels = clientModels,
        clientModelCosts = clientModelCosts,
        clientModelUnpricedTokens = clientModelUnpricedTokens,
        codexOllamaTokens = selected.sumOf { it.codexOllamaTokens },
        codexOllamaModels = ollama,
    )
}

private fun MutableMap<String, HistoryAttribution>.mergeAttribution(key: String, value: HistoryAttribution) {
    val current = get(key) ?: HistoryAttribution()
    put(
        key,
        HistoryAttribution(
            tokens = current.tokens + value.tokens,
            costUsd = current.costUsd + value.costUsd,
            cacheReadTokens = current.cacheReadTokens + value.cacheReadTokens,
            cacheWriteTokens = current.cacheWriteTokens + value.cacheWriteTokens,
            outputTokens = current.outputTokens + value.outputTokens,
            unclassifiedTokens = current.unclassifiedTokens + value.unclassifiedTokens,
            unpricedTokens = current.unpricedTokens + value.unpricedTokens,
        ),
    )
}

private operator fun UsagePeriod.plus(other: UsagePeriod): UsagePeriod = UsagePeriod(
    throughputAvailable = throughputAvailable && other.throughputAvailable,
    timedTokens = timedTokens + other.timedTokens,
    timedOutputTokens = timedOutputTokens + other.timedOutputTokens,
    timedDurationMs = timedDurationMs + other.timedDurationMs,
    totalTokens = totalTokens + other.totalTokens,
    costUsd = costUsd + other.costUsd,
    unpricedTokens = unpricedTokens + other.unpricedTokens,
    clientUnpricedTokens = clientUnpricedTokens.plusCounts(other.clientUnpricedTokens),
    modelUnpricedTokens = modelUnpricedTokens.plusCounts(other.modelUnpricedTokens),
    clients = clients.plusCounts(other.clients),
    clientCosts = clientCosts.plusCosts(other.clientCosts),
    models = models.plusCounts(other.models),
    modelCosts = modelCosts.plusCosts(other.modelCosts),
    clientCacheReads = clientCacheReads.plusCounts(other.clientCacheReads),
    clientCacheWrites = clientCacheWrites.plusCounts(other.clientCacheWrites),
    clientOutputs = clientOutputs.plusCounts(other.clientOutputs),
    clientUnclassifiedTokens = clientUnclassifiedTokens.plusCounts(other.clientUnclassifiedTokens),
    modelCacheReads = modelCacheReads.plusCounts(other.modelCacheReads),
    modelCacheWrites = modelCacheWrites.plusCounts(other.modelCacheWrites),
    modelOutputs = modelOutputs.plusCounts(other.modelOutputs),
    modelUnclassifiedTokens = modelUnclassifiedTokens.plusCounts(other.modelUnclassifiedTokens),
    clientModels = mergeToolModels(clientModels, other.clientModels, Map<String, Long>::plusCounts),
    clientModelCosts = mergeToolModels(clientModelCosts, other.clientModelCosts, Map<String, Double>::plusCosts),
    clientModelUnpricedTokens = mergeToolModels(clientModelUnpricedTokens, other.clientModelUnpricedTokens, Map<String, Long>::plusCounts),
    codexOllamaTokens = codexOllamaTokens + other.codexOllamaTokens,
    codexOllamaModels = codexOllamaModels.plusCounts(other.codexOllamaModels),
)

private fun <V> mergeToolModels(
    previous: Map<String, Map<String, V>>,
    current: Map<String, Map<String, V>>,
    combine: (Map<String, V>, Map<String, V>) -> Map<String, V>,
): Map<String, Map<String, V>> {
    if (current.isEmpty()) return previous
    if (previous.isEmpty()) return current
    val merged = previous.toMutableMap()
    current.forEach { (tool, models) -> merged.merge(tool, models, combine) }
    return merged
}

private fun Map<String, Long>.plusCounts(other: Map<String, Long>): Map<String, Long> =
    (keys + other.keys).associateWith { key -> (this[key] ?: 0L) + (other[key] ?: 0L) }

private fun Map<String, Double>.plusCosts(other: Map<String, Double>): Map<String, Double> =
    (keys + other.keys).associateWith { key -> (this[key] ?: 0.0) + (other[key] ?: 0.0) }

/** Consecutive active days ending today or yesterday, the number the Trends overview shows as the streak. */
internal fun currentStreak(history: List<HistoryPoint>, today: LocalDate = LocalDate.now()): Int {
    val activeDates = history.filter { it.tokens > 0 }.mapNotNull { point -> runCatching { LocalDate.parse(point.label.take(10)) }.getOrNull() }.toSet()
    var cursor = if (today in activeDates) today else today.minusDays(1)
    var streak = 0
    while (cursor in activeDates) {
        streak += 1
        cursor = cursor.minusDays(1)
    }
    return streak
}

/** The longest consecutive run in recorded daily usage, allowing a Hub one calendar day ahead. */
internal fun longestRecordedStreak(history: List<HistoryPoint>, today: LocalDate): Int {
    val recorded = historyInRange(history, LocalDate.MIN, today.plusDays(1))
    var longest = 0
    var run = 0
    var previousActiveDay: Long? = null
    for (point in recorded) {
        if (point.tokens <= 0) continue
        val day = LocalDate.parse(point.label.take(10)).toEpochDay()
        run = if (previousActiveDay == day - 1) run + 1 else 1
        longest = maxOf(longest, run)
        previousActiveDay = day
    }
    return longest
}
