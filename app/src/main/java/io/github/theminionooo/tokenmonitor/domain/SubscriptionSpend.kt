package io.github.theminionooo.tokenmonitor.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/*
 * What the recorded subscriptions cost, worked out by the desktop's rules (subscriptionDisplay.js). Amounts are in
 * US dollars; the caller shows them in the chosen currency.
 */

internal enum class SpendScope { Month, Year, All }

internal data class ServiceSpend(val key: String, val provider: String, val name: String, val usd: Double)
internal data class SpendMonth(val month: YearMonth, val byService: Map<String, Double>) { val usd: Double get() = byService.values.sum() }

/** [usageUsd] is the API price of the tracked usage, not money owed, so it is only ever compared as a ratio. */
internal data class SpendValue(val paidUsd: Double, val usageUsd: Double) { val multiple: Double get() = usageUsd / paidUsd }

internal data class SubscriptionSpend(
    val totalUsd: Double,
    val services: List<ServiceSpend>,
    val payments: Int,
    val since: LocalDate?,
    val active: Int,
    val ledgers: Int,
    val months: List<SpendMonth>,
    val value: SpendValue?,
    /** Currencies without an exchange rate. Their payments are left out of every figure. */
    val unconverted: Set<String>,
)

private class Plan(val start: LocalDate, end: LocalDate?, val amountMinor: Long, val currency: String, val months: Long, autoRenew: Boolean, override: LocalDate?) {
    /** The first day that isn't covered, or null while the plan renews. */
    val stop: LocalDate? = end ?: if (autoRenew) null else start.plusMonths(months)

    /** The renewal a moved date stands in for; from there on the moved date anchors the schedule. */
    private val moved: Int = if (override == null || override <= start || (stop != null && (end == null || override >= stop))) 0 else {
        var index = 1
        while (index < MAX_CHARGES && start.plusMonths((index + 1) * months) <= override) index++
        val before = start.plusMonths(index * months)
        val after = start.plusMonths((index + 1) * months)
        if (before > override || ChronoUnit.DAYS.between(before, override) <= ChronoUnit.DAYS.between(override, after)) index else index + 1
    }
    private val anchor = override

    fun runsOn(day: LocalDate) = start <= day && (stop == null || stop > day)

    fun charges(until: LocalDate): List<LocalDate> = (0 until MAX_CHARGES).asSequence()
        .map { index -> if (moved > 0 && index >= moved) anchor!!.plusMonths((index - moved) * months) else start.plusMonths(index * months) }
        .takeWhile { it <= until && (stop == null || it < stop) }.toList()
}

private const val MAX_CHARGES = 1200

private fun date(value: String): LocalDate? = runCatching { LocalDate.parse(value.take(10)) }.getOrNull()

private fun cycleMonths(interval: String, count: Int): Long = count.coerceIn(1, 120) * if (interval == "year") 12L else 1L

/** Oldest first. A record without plan history is one plan. */
private fun Subscription.plans(): List<Plan> {
    if (kind != "subscription") return emptyList()
    if (periods.isEmpty()) return listOfNotNull(date(startDate)?.takeIf { amountReported && interval in setOf("month", "year") }?.let {
        Plan(it, date(endDate), amountMinor, currency, cycleMonths(interval, intervalCount), autoRenew, date(nextRenewalOverride))
    })
    return periods.mapNotNull { period ->
        Plan(
            date(period.startDate) ?: return@mapNotNull null, date(period.endDate), period.amountMinor ?: return@mapNotNull null, period.currency.ifBlank { currency },
            if (period.interval.isBlank()) cycleMonths(interval, intervalCount) else cycleMonths(period.interval, period.intervalCount),
            period.autoRenew, date(period.nextRenewalOverride),
        )
    }.sortedBy { it.start }
}

private val Subscription.isLedger get() = kind == "topup"
private val Subscription.isCustom get() = provider == "custom"
private val Subscription.serviceKey get() = if (isCustom) "custom:" + customName.trim().lowercase() else provider.trim().lowercase()

/** The account that bills a tool's tokens. Most tools share their id with it. */
internal fun billingProvider(client: String): String = when (val id = client.trim().lowercase()) {
    "droid" -> "factory"
    "zcode" -> "zai"
    "qodercn" -> "qoder"
    "dsh" -> "deepseek"
    "mcode" -> "minimax"
    else -> id
}

/** [rates] holds how much of each currency one US dollar buys. */
internal fun subscriptionSpend(
    subscriptions: List<Subscription>,
    scope: SpendScope,
    today: LocalDate,
    rates: Map<String, Double>,
    monthCosts: Map<String, Double>,
    monthly: List<HistoryPoint>,
    daily: List<HistoryPoint>,
): SubscriptionSpend {
    val unconverted = sortedSetOf<String>()
    fun usd(amountMinor: Long, currency: String): Double {
        val rate = if (currency == "USD") 1.0 else rates[currency]?.takeIf { it.isFinite() && it > 0 }
        if (rate == null) { if (amountMinor > 0) unconverted += currency; return 0.0 }
        return amountMinor / 100.0 / rate
    }
    val plans = subscriptions.associateWith { it.plans() }
    val thisMonth = YearMonth.from(today)
    fun Subscription.runningPlan() = plans.getValue(this).lastOrNull { it.runsOn(today) }
    /** A ledger counts what was added this month; a yearly plan a twelfth of its price. */
    fun Subscription.monthUsd() = if (isLedger) topUps.filter { date(it.date)?.let(YearMonth::from) == thisMonth }.sumOf { usd(it.amountMinor, currency) }
        else runningPlan()?.let { usd(it.amountMinor, it.currency) / it.months } ?: 0.0
    /** Every payment made so far, with its day. */
    val payments = subscriptions.associateWith { record ->
        if (record.isLedger) record.topUps.mapNotNull { entry -> date(entry.date)?.takeIf { it <= today }?.let { it to usd(entry.amountMinor, record.currency) } }
        else plans.getValue(record).flatMap { plan -> plan.charges(today).map { it to usd(plan.amountMinor, plan.currency) } }
    }.mapValues { (_, list) -> list.filter { it.second > 0 } }
    fun firstPaid(records: List<Subscription>) = records.flatMap { payments.getValue(it) }.minOfOrNull { it.first }
    fun paid(records: List<Subscription>, from: LocalDate) = records.flatMap { payments.getValue(it) }.filter { it.first >= from }

    val since = firstPaid(subscriptions)
    val from = if (scope == SpendScope.Year) today.withDayOfYear(1) else LocalDate.MIN
    val services = subscriptions.groupBy { it.serviceKey }.map { (key, records) ->
        val total = if (scope == SpendScope.Month) records.sumOf { it.monthUsd() } else paid(records, from).sumOf { it.second }
        ServiceSpend(key, records.first().provider, records.first().customName, total)
    }.filter { it.usd > 0 }.sortedByDescending { it.usd }

    val months = (11L downTo 0L).map { back ->
        val month = thisMonth.minusMonths(back)
        val end = minOf(month.atEndOfMonth(), today)
        val byService = LinkedHashMap<String, Double>()
        for (record in subscriptions) {
            val amount = if (record.isLedger) record.topUps.filter { date(it.date)?.let(YearMonth::from) == month }.sumOf { usd(it.amountMinor, record.currency) }
                else plans.getValue(record).lastOrNull { it.start <= end && (it.stop == null || it.stop > month.atDay(1)) }?.let { usd(it.amountMinor, it.currency) / it.months } ?: 0.0
            if (amount > 0) byService.merge(record.serviceKey, amount, Double::plus)
        }
        SpendMonth(month, byService)
    }

    /** What a service's tracked usage would cost at API prices since [start], or null without any. */
    fun usageUsd(provider: String, start: LocalDate): Double? {
        fun HistoryPoint.cost() = perClient.entries.sumOf { (client, value) -> if (billingProvider(client) == provider) value.costUsd else 0.0 }
        val first = YearMonth.from(start)
        var total = monthCosts.entries.sumOf { (client, cost) -> if (billingProvider(client) == provider) cost else 0.0 }
        // The running month comes from the live totals, which history trails.
        total += monthly.filter { point -> runCatching { YearMonth.parse(point.label.take(7)) }.getOrNull()?.let { it >= first && it < thisMonth } == true }.sumOf { it.cost() }
        // Usage from before the first payment that month doesn't count.
        total -= daily.filter { point -> date(point.label)?.let { YearMonth.from(it) == first && it < start } == true }.sumOf { it.cost() }
        return total.takeIf { it > 1e-9 }
    }
    /** Payments from before the history starts, or months without tools, would make the usage look too small. */
    fun covers(start: LocalDate): Boolean {
        val first = YearMonth.from(start)
        if (first == thisMonth) return true
        val months = monthly.mapNotNull { point -> runCatching { YearMonth.parse(point.label.take(7)) }.getOrNull()?.let { it to point } }.toMap()
        return months.keys.any { it <= first } && months.none { (month, point) -> month >= first && month < thisMonth && point.costUsd > 0 && point.perClient.isEmpty() }
    }
    val value = if (scope != SpendScope.Month && monthly.isEmpty()) null else subscriptions.filter { !it.isCustom && it.provider.isNotBlank() }.groupBy { it.serviceKey }.mapNotNull { (provider, records) ->
        // Without a rate for one of its plans, a service would look cheaper than it is.
        if (records.any { record -> record.currency in unconverted || record.periods.any { it.currency in unconverted } }) return@mapNotNull null
        val first = firstPaid(records)
        val start = when (scope) {
            SpendScope.Month -> today.withDayOfMonth(1)
            SpendScope.Year -> maxOf(first ?: return@mapNotNull null, today.withDayOfYear(1))
            SpendScope.All -> first ?: return@mapNotNull null
        }
        if (scope != SpendScope.Month && !covers(start)) return@mapNotNull null
        val amount = if (scope == SpendScope.Month) records.sumOf { it.monthUsd() } else paid(records, start).sumOf { it.second }
        if (amount > 0) usageUsd(provider, start)?.let { amount to it } else null
    }.takeIf { it.isNotEmpty() }?.let { pairs -> SpendValue(pairs.sumOf { it.first }, pairs.sumOf { it.second }) }

    return SubscriptionSpend(
        totalUsd = services.sumOf { it.usd }, services = services, payments = paid(subscriptions, from).size, since = since,
        active = subscriptions.count { !it.isLedger && it.runningPlan() != null }, ledgers = subscriptions.count { it.isLedger },
        months = months, value = value, unconverted = unconverted,
    )
}
