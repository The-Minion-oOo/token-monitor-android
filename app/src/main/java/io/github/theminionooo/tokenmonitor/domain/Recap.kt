package io.github.theminionooo.tokenmonitor.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One calendar year or month to look back on. A period that is still running ends today. */
data class RecapRange(val month: YearMonth?, val year: Int, val end: LocalDate) {
    val id: String get() = month?.toString() ?: year.toString()
    val start: LocalDate get() = month?.atDay(1) ?: LocalDate.of(year, 1, 1)
}

/** A tool or model and its part of the period. [name] is null for everything outside the named ones. */
data class RecapShare(val name: String?, val tokens: Double, val cost: Double, val share: Double)

/** [tools] and [models] split [tokens] over the slots of [RecapData.tools] and [RecapData.models]. */
class RecapDay(val date: LocalDate, val tokens: Long, val cost: Double, val activeMs: Long, val tools: DoubleArray, val models: DoubleArray)

/** A month of the year, or a week of the month. */
class RecapStep(val start: LocalDate, val index: Int, val firstDay: Int, val tokens: Long, val cost: Double, val tools: DoubleArray, val leadModel: Int)

/** What subscriptions cost for the days they covered, and what the same tools' usage comes to at API prices. */
data class RecapValue(val paidUsd: Double, val usageUsd: Double) { val multiple: Double get() = usageUsd / paidUsd }

enum class RecapType { Sprinter, Marathoner, Specialist, Weekender, Explorer }
enum class RecapChapter { Open, Period, City, Tools, Race, Models, Week, Peak, Streak, Time, Value, Type, Share }

class RecapData(
    val range: RecapRange,
    /** Every calendar day from the first with usage, days off included. */
    val days: List<RecapDay>,
    val tools: List<RecapShare>,
    val models: List<RecapShare>,
    val steps: List<RecapStep>,
    val value: RecapValue?,
    /** False when too much usage has no price for a total to be honest. */
    val priced: Boolean,
    /** Every named tool that was used, also those too small for a slot of their own. */
    val toolCount: Int,
) {
    val active = days.count { it.tokens > 0 }
    val tokens = days.sumOf { it.tokens }
    val cost = days.sumOf { it.cost }
    val peak = days.indices.maxBy { days[it].tokens }
    private val sorted = days.map { it.tokens }.filter { it > 0 }.sorted()
    val usual: Double = sorted.let { if (it.size % 2 == 1) it[it.size / 2].toDouble() else (it[it.size / 2 - 1] + it[it.size / 2]) / 2.0 }
    /** The last week of a month runs to its end, so weeks compare by the day; a week still under way counts as whole. */
    val topStep = steps.indices.maxBy { i ->
        val length = (steps.getOrNull(i + 1)?.firstDay ?: days.size) - steps[i].firstDay
        if (range.month == null) steps[i].tokens.toDouble() else steps[i].tokens / max(7, length).toDouble()
    }
    /** The largest whole month or week that the biggest day still beat alone. */
    val beaten: RecapStep? = steps.filterIndexed { i, step ->
        i > 0 && i < steps.lastIndex && step.tokens < days[peak].tokens && step.index != stepOf(peak)
    }.maxByOrNull { it.tokens }
    val streak: IntRange
    /** Average tokens per calendar weekday, Monday first. */
    val weekdays = DoubleArray(7) { w -> days.filter { it.date.dayOfWeek.ordinal == w }.let { d -> if (d.isEmpty()) 0.0 else d.sumOf { it.tokens }.toDouble() / d.size } }
    val busiestWeekday = weekdays.indices.maxBy { weekdays[it] }
    val quietestWeekday = weekdays.indices.minBy { weekdays[it] }
    val weekendShare = days.filter { it.date.dayOfWeek >= DayOfWeek.SATURDAY }.sumOf { it.tokens }.toDouble() / tokens
    val hours = days.sumOf { it.activeMs } / 3_600_000.0
    val longestDay = days.indices.maxBy { days[it].activeMs }
    /** The part of all usage that the busiest tenth of active days did. */
    val burst = sorted.takeLast((sorted.size / 10.0).roundToInt().coerceAtLeast(1)).sum().toDouble() / tokens
    val growth: Double? = days.size.div(2).let { half ->
        val first = days.take(half).sumOf { it.tokens }
        if (first > 0 && days.size >= 14) days.takeLast(half).sumOf { it.tokens }.toDouble() / first - 1 else null
    }
    val type: RecapType
    /** The last change of the overall lead: who had it, who took it, and in which step. */
    val takeover: Triple<Int, Int, RecapStep>?
    val modelSwitches = steps.map { it.leadModel }.filter { it >= 0 }.zipWithNext().count { (a, b) -> a != b }
    val chapters: List<RecapChapter>

    fun stepOf(day: Int): Int = steps.indexOfLast { it.firstDay <= day }.let { steps[it.coerceAtLeast(0)].index }
    val namedTools get() = tools.filter { it.name != null }
    val namedModels get() = models.filter { it.name != null }

    init {
        var best = 0..0
        var from = -1
        days.forEachIndexed { i, day ->
            if (day.tokens <= 0) from = -1 else {
                if (from < 0) from = i
                if (i - from > best.last - best.first) best = from..i
            }
        }
        streak = if (days[best.first].tokens > 0) best else peak..peak
        var lead = -1
        var flip: Triple<Int, Int, RecapStep>? = null
        val sums = DoubleArray(tools.size)
        for (step in steps) {
            step.tools.forEachIndexed { i, v -> sums[i] += v }
            val now = tools.indices.filter { tools[it].name != null }.maxByOrNull { sums[it] } ?: break
            if (lead >= 0 && now != lead) flip = Triple(lead, now, step)
            lead = now
        }
        takeover = flip
        val streakDays = streak.last - streak.first + 1
        val long = if (range.month == null) 20 else 10
        type = when {
            burst > 1 / 3.0 -> RecapType.Sprinter
            streakDays >= long -> RecapType.Marathoner
            weekendShare >= .35 -> RecapType.Weekender
            (namedTools.firstOrNull()?.share ?: 0.0) >= .6 -> RecapType.Specialist
            namedTools.size >= 3 -> RecapType.Explorer
            streakDays >= 5 -> RecapType.Marathoner
            else -> RecapType.Specialist
        }
        chapters = buildList {
            add(RecapChapter.Open); add(RecapChapter.Period); add(RecapChapter.City)
            // Shares only mean something once most usage has a name.
            val attributed = namedTools.sumOf { it.share } + (tools.lastOrNull()?.takeIf { it.name == null }?.share ?: 0.0) >= .8
            if (namedTools.size >= 2 && attributed) { add(RecapChapter.Tools); if (steps.size >= 2) add(RecapChapter.Race) }
            if (namedModels.size >= 2 && steps.size >= 2) add(RecapChapter.Models)
            if (days.size >= 14 && active >= 7) add(RecapChapter.Week)
            if (active >= 7 && days[peak].tokens >= usual * 1.3) add(RecapChapter.Peak)
            if (streakDays >= 3) add(RecapChapter.Streak)
            if (hours >= 1) add(RecapChapter.Time)
            if (value != null && value.multiple >= 1) add(RecapChapter.Value)
            if (active >= 10 && namedTools.isNotEmpty()) add(RecapChapter.Type)
            add(RecapChapter.Share)
        }
    }
}

/** One recorded day before it is cut to a period. */
class RecapSource(
    val date: LocalDate, val tokens: Long, val cost: Double, var unpriced: Double, val activeMs: Long,
    val clients: MutableMap<String, Double>, val clientCosts: MutableMap<String, Double>,
    val models: MutableMap<String, Double>, val modelCosts: MutableMap<String, Double>,
    val hasClients: Boolean, val hasModels: Boolean,
)

internal const val MIN_ACTIVE_DAYS = 3
private const val INVITE_ACTIVE_DAYS = 7
private const val NAMED_SLOTS = 4

private fun String.dateOrNull(): LocalDate? = runCatching { LocalDate.parse(take(10)) }.getOrNull()
private fun Map<String, HistoryAttribution>.part(of: (HistoryAttribution) -> Double): MutableMap<String, Double> =
    entries.filter { it.key.isNotBlank() && of(it.value) > 0 }.associateTo(mutableMapOf()) { it.key to of(it.value) }

/**
 * One row per day. Days older than the detailed window arrive as bare totals, so they share what
 * their month's rollup holds beyond its detailed days, the way the desktop's recap reads them.
 */
fun recapSources(daily: List<HistoryPoint>, dailyTotals: List<HistoryPoint>, monthly: List<HistoryPoint>): List<RecapSource> {
    val days = sortedMapOf<LocalDate, RecapSource>()
    for (row in dailyTotals) row.label.dateOrNull()?.let {
        days[it] = RecapSource(it, row.tokens, row.costUsd, -1.0, row.activeTimeMs, mutableMapOf(), mutableMapOf(), mutableMapOf(), mutableMapOf(), false, false)
    }
    for (row in daily) row.label.dateOrNull()?.let {
        days[it] = RecapSource(it, row.tokens, row.costUsd, row.unpricedTokens.toDouble(), max(row.activeTimeMs, if (row.activeTimeMs > 0) 0 else days[it]?.activeMs ?: 0),
            row.perClient.part { v -> v.tokens.toDouble() }, row.perClient.part { v -> v.costUsd },
            row.perModel.part { v -> v.tokens.toDouble() }, row.perModel.part { v -> v.costUsd }, row.perClient.isNotEmpty(), row.perModel.isNotEmpty())
    }
    val rollups = monthly.associateBy { it.label.take(7) }
    for ((month, rows) in days.values.groupBy { YearMonth.from(it.date).toString() }) {
        val whole = rollups[month]
        fun spread(split: (RecapSource) -> Boolean, parts: Map<String, Double>, all: Double, of: (RecapSource) -> MutableMap<String, Double>, amount: (RecapSource) -> Double) {
            val bare = rows.filterNot(split)
            if (bare.isEmpty()) return
            val detailed = rows.filter(split)
            val left = parts.mapValues { (id, v) -> v - detailed.sumOf { of(it)[id] ?: 0.0 } }.filterValues { it > 0 }
            val named = left.values.sum()
            val total = max(named, all - detailed.sumOf(amount))
            if (named > 0) for (day in bare) for ((id, v) in left) of(day)[id] = v / total * amount(day)
        }
        if (whole != null) {
            spread({ it.hasClients }, whole.perClient.part { it.tokens.toDouble() }, whole.tokens.toDouble(), { it.clients }, { it.tokens.toDouble() })
            spread({ it.hasClients }, whole.perClient.part { it.costUsd }, whole.costUsd, { it.clientCosts }, { it.cost })
            spread({ it.hasModels }, whole.perModel.part { it.tokens.toDouble() }, whole.tokens.toDouble(), { it.models }, { it.tokens.toDouble() })
            spread({ it.hasModels }, whole.perModel.part { it.costUsd }, whole.costUsd, { it.modelCosts }, { it.cost })
        }
        val bare = rows.filter { it.unpriced < 0 }
        val known = rows.filter { it.unpriced > 0 }.sumOf { it.unpriced }
        val part = min(1.0, max(0.0, (whole?.unpricedTokens ?: 0) - known) / bare.sumOf { it.tokens }.coerceAtLeast(1))
        for (day in bare) day.unpriced = day.tokens * part
    }
    return days.values.toList()
}

/**
 * Periods that can be shown whole, newest first, each year before its months. The daily window drops a
 * finished year's first days, so a past period counts only when its days hold all that its months do.
 */
fun recapRanges(days: List<RecapSource>, monthly: List<HistoryPoint>, today: LocalDate): List<RecapRange> {
    val used = days.filter { it.tokens > 0 && it.date <= today }
    fun rollup(prefix: String) = monthly.filter { it.label.startsWith(prefix) }.sumOf { it.tokens }
    fun holds(rows: List<RecapSource>, prefix: String) = rows.sumOf { it.tokens } >= rollup(prefix) * .999
    return used.groupBy { it.date.year }.toSortedMap(reverseOrder()).flatMap { (year, rows) ->
        val months = rows.groupBy { YearMonth.from(it.date) }.toSortedMap(reverseOrder())
        buildList {
            if (rows.size >= MIN_ACTIVE_DAYS && (year == today.year || holds(rows, "$year-"))) add(RecapRange(null, year, minOf(LocalDate.of(year, 12, 31), today)))
            for ((month, own) in months) if (own.size >= MIN_ACTIVE_DAYS && (month == YearMonth.from(today) || holds(own, "$month"))) {
                add(RecapRange(month, year, minOf(month.atEndOfMonth(), today)))
            }
        }
    }
}

/** The year from 15 December through January, as on the desktop; otherwise last month during a month's first week. */
fun recapOffer(ranges: List<RecapRange>, days: List<RecapSource>, today: LocalDate): RecapRange? {
    val year = when {
        today.monthValue == 12 && today.dayOfMonth >= 15 -> today.year
        today.monthValue == 1 -> today.year - 1
        else -> null
    }
    val offer = if (year != null) ranges.firstOrNull { it.month == null && it.year == year }
        else if (today.dayOfMonth <= 7) ranges.firstOrNull { it.month == YearMonth.from(today).minusMonths(1) } else null
    return offer?.takeIf { range -> days.count { it.tokens > 0 && it.date in range.start..range.end } >= INVITE_ACTIVE_DAYS }
}

/**
 * Only plans whose price and dates are certain count: a changed plan, a top-up or another currency would need a guess.
 * [vendor] says which tools a plan pays for.
 */
fun recapValue(days: List<RecapSource>, subscriptions: List<Subscription>, range: RecapRange, vendor: (String) -> String?): RecapValue? {
    val groups = subscriptions.filter { vendor(it.provider) != null }.groupBy { vendor(it.provider) }
    var paid = 0.0
    var usage = 0.0
    for ((owner, records) in groups) {
        if (records.any { it.kind != "subscription" || it.currency != "USD" || !it.amountReported || it.periods.isNotEmpty() || it.topUps.isNotEmpty() }) return null
        val covered = mutableSetOf<LocalDate>()
        for (record in records) {
            val start = record.startDate.dateOrNull() ?: return null
            val months = when (record.interval) { "month" -> 1L; "year" -> 12L; else -> return null } * record.intervalCount
            if (months !in 1..1440) return null
            val stop = record.endDate.dateOrNull() ?: if (record.autoRenew) range.end else start.plusMonths(months).minusDays(1)
            val from = maxOf(start, range.start)
            val to = minOf(stop, range.end)
            if (from > to) continue
            paid += record.amountMinor / 100.0 * (ChronoUnit.DAYS.between(from, to) + 1) / (months * 365.25 / 12)
            generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.forEach(covered::add)
        }
        usage += days.filter { it.date in covered }.sumOf { day -> day.clientCosts.entries.sumOf { (id, cost) -> if (vendor(id) == owner) cost else 0.0 } }
    }
    return if (paid >= 1 && usage > 0) RecapValue(paid, usage) else null
}

/** Null when the period holds no usage. */
fun buildRecap(sources: List<RecapSource>, range: RecapRange, subscriptions: List<Subscription> = emptyList(), vendor: (String) -> String? = { null }): RecapData? {
    val rows = sources.filter { it.date in range.start..range.end }.associateBy { it.date }
    val first = rows.values.filter { it.tokens > 0 }.minOfOrNull { it.date } ?: return null
    val tokens = rows.values.sumOf { it.tokens }
    fun slots(of: (RecapSource) -> Map<String, Double>, costs: (RecapSource) -> Map<String, Double>): Pair<List<RecapShare>, Map<String, Int>> {
        val sums = mutableMapOf<String, Double>()
        val spent = mutableMapOf<String, Double>()
        for (row in rows.values) {
            of(row).forEach { (id, v) -> sums.merge(id, v, Double::plus) }
            costs(row).forEach { (id, v) -> spent.merge(id, v, Double::plus) }
        }
        val whole = max(tokens.toDouble(), sums.values.sum())
        val ranked = sums.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
        val named = ranked.filterNot { it.key.lowercase() in unnamed }.take(if (ranked.size == NAMED_SLOTS + 1) NAMED_SLOTS + 1 else NAMED_SLOTS)
        val shares = named.map { RecapShare(it.key, it.value, spent[it.key] ?: 0.0, it.value / whole) }
        val rest = ranked.filter { r -> named.none { it.key == r.key } }
        val other = if (rest.isEmpty()) emptyList() else listOf(RecapShare(null, rest.sumOf { it.value }, rest.sumOf { spent[it.key] ?: 0.0 }, rest.sumOf { it.value } / whole))
        return shares + other to named.withIndex().associate { it.value.key to it.index }
    }
    val toolCount = rows.values.flatMap { it.clients.keys }.distinct().count { it.lowercase() !in unnamed }
    val (tools, toolIndex) = slots({ it.clients }, { it.clientCosts })
    val (models, modelIndex) = slots({ it.models }, { it.modelCosts })
    fun split(parts: Map<String, Double>?, slots: Int, index: Map<String, Int>) = DoubleArray(slots).also { out ->
        if (slots > 0) parts?.forEach { (id, v) -> out[index[id] ?: (slots - 1)] += v }
    }
    val days = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= range.end }.map { date ->
        val row = rows[date]
        RecapDay(date, row?.tokens ?: 0, row?.cost ?: 0.0, row?.activeMs ?: 0, split(row?.clients, tools.size, toolIndex), split(row?.models, models.size, modelIndex))
    }.toList()
    val steps = days.withIndex().groupBy { (_, day) -> if (range.month == null) day.date.monthValue - 1 else min(3, (day.date.dayOfMonth - 1) / 7) }.toSortedMap().map { (index, own) ->
        val used = DoubleArray(models.size) { m -> own.sumOf { it.value.models[m] } }
        RecapStep(own.first().value.date, index, own.first().index, own.sumOf { it.value.tokens }, own.sumOf { it.value.cost },
            DoubleArray(tools.size) { t -> own.sumOf { it.value.tools[t] } },
            models.indices.filter { models[it].name != null && used[it] > 0 }.maxByOrNull { used[it] } ?: -1)
    }
    val unpriced = rows.values.sumOf { it.unpriced.coerceAtLeast(0.0) }
    val priced = unpriced <= tokens * .2 && rows.values.sumOf { it.cost } >= .005
    return RecapData(range, days, tools, models, steps, if (priced) recapValue(rows.values.toList(), subscriptions, range, vendor) else null, priced, toolCount)
}

private val unnamed = setOf("unknown", "<unknown>", "synthetic", "<synthetic>")
