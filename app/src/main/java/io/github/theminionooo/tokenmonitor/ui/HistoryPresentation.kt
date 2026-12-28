package io.github.theminionooo.tokenmonitor.ui

import java.time.YearMonth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.ModelNames
import io.github.theminionooo.tokenmonitor.domain.usageHistory
import io.github.theminionooo.tokenmonitor.domain.usageHistoryInput
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The line under Home's total: one value per day, or per month when [byMonth], from [start] to [end]. */
internal data class PeriodLine(val values: List<Long>, val start: LocalDate, val end: LocalDate, val byMonth: Boolean = false, /** The total is the last day's, not the whole line's. */ val marksLast: Boolean = false)

/**
 * The history that belongs to [period]'s total, with zero for a day or month without a record. A single day has no
 * shape of its own, so Today, Yesterday and the first day of a week or month end the seven days that lead up to them. Null when there is nothing to draw.
 */
internal fun periodLine(period: DashboardPeriod, daily: List<HistoryPoint>, monthly: List<HistoryPoint>, monthTokens: Long, today: LocalDate): PeriodLine? {
    val byDate = daily.associate { it.label.take(10) to it.tokens }
    fun days(start: LocalDate, end: LocalDate, marksLast: Boolean = false) =
        PeriodLine(generateSequence(start) { it.plusDays(1) }.takeWhile { it <= end }.map { byDate[it.toString()] ?: 0L }.toList(), start, end, marksLast = marksLast)
    val line = when (period) {
        DashboardPeriod.Today -> days(today.minusDays(6), today, marksLast = true)
        DashboardPeriod.Yesterday -> days(today.minusDays(7), today.minusDays(1), marksLast = true)
        DashboardPeriod.AllTime -> {
            val months = monthly.filter { it.tokens > 0 }.mapNotNull { point -> runCatching { YearMonth.parse(point.label.take(7)) }.getOrNull()?.let { it to point.tokens } }.toMap()
            val now = YearMonth.from(today)
            val first = months.keys.minOrNull()
            // A few months make too short a line, so a young history is drawn by day.
            if (first != null && first <= now.minusMonths(3)) PeriodLine(
                generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= now }.map { if (it == now) maxOf(months[it] ?: 0L, monthTokens) else months[it] ?: 0L }.toList(),
                first.atDay(1), today, byMonth = true,
            ) else byDate.filterValues { it > 0 }.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.filter { it <= today }.minOrNull()?.let { days(it, today) }
        }
        else -> period.historyRange(today).let { if (it.start == today) days(today.minusDays(6), today, marksLast = true) else days(it.start, it.endInclusive) }
    }
    return line?.takeIf { it.values.size > 1 && it.values.any { value -> value > 0 } }
}

@Composable
internal fun currentPresentationDate(): LocalDate =
    Instant.ofEpochMilli(LocalNow.current).atZone(ZoneId.systemDefault()).toLocalDate()

/** Keep the last prepared history while changed usage is merged off the UI thread. */
@Composable
internal fun rememberUsageHistory(snapshot: HubSnapshot, names: ModelNames = ModelNames()): List<HistoryPoint>? {
    val input = usageHistoryInput(snapshot)
    val history by produceState<List<HistoryPoint>?>(null, input, names) {
        value = withContext(Dispatchers.Default) { names.history(usageHistory(input)) }
    }
    return history
}
