package io.github.theminionooo.tokenmonitor.ui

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

/** Tokens for each of the last [days] calendar days, with zero for a day without a record. Empty when none has any. */
internal fun recentDailyTokens(history: List<HistoryPoint>, today: LocalDate, days: Int = 30): List<Long> {
    val byDate = history.associate { it.label.take(10) to it.tokens }
    return (days - 1 downTo 0).map { byDate[today.minusDays(it.toLong()).toString()] ?: 0L }.takeIf { list -> list.any { it > 0 } }.orEmpty()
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
