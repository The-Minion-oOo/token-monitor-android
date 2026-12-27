package io.github.theminionooo.tokenmonitor.ui

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import io.github.theminionooo.tokenmonitor.domain.SubscriptionSpend
import io.github.theminionooo.tokenmonitor.data.storage.paymentRates
import androidx.compose.runtime.produceState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.ServiceSpend
import io.github.theminionooo.tokenmonitor.domain.SpendMonth
import io.github.theminionooo.tokenmonitor.domain.SpendScope
import io.github.theminionooo.tokenmonitor.domain.subscriptionSpend
import java.util.Locale

/** What the recorded subscriptions cost, by service and month, and what the tracked usage behind them was worth. */
@Composable
internal fun SubscriptionSummary(snapshot: HubSnapshot, displayOptions: DisplayOptions, modifier: Modifier = Modifier) {
    var scopeName by rememberSaveable { mutableStateOf(SpendScope.Month.name) }
    val scope = SpendScope.entries.firstOrNull { it.name == scopeName } ?: SpendScope.Month
    val today = currentPresentationDate()
    val rates = remember(displayOptions) { paymentRates(displayOptions) }
    // Reads up to a year of history, so it stays off the main thread while live updates arrive.
    val result by produceState<Pair<SpendScope, SubscriptionSpend>?>(null, snapshot.subscriptions, scope, today, rates, snapshot.month.clientCosts, ReferenceKey(snapshot.history)) {
        value = withContext(Dispatchers.Default) {
            scope to subscriptionSpend(snapshot.subscriptions.entries, scope, today, rates, snapshot.month.clientCosts, snapshot.history.monthly, snapshot.history.daily)
        }
    }
    val (shown, spend) = result ?: return
    // Free plans alone have nothing to add up.
    if (spend.since == null && spend.unconverted.isEmpty()) return
    Column(modifier.fillMaxWidth().then(if (LocalPalette.current.depth == null) Modifier.padding(bottom = 10.dp) else Modifier.layerCard().cardInset(vertical = 13.dp)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChoiceGroup(
            options = listOf(displayLabel("MONTH") to SpendScope.Month.name, appText(R.string.spend_year, "THIS YEAR") to SpendScope.Year.name, appText(R.string.ui_all_6b428, "ALL") to SpendScope.All.name),
            selected = scope.name, onSelect = { scopeName = it }, modifier = Modifier.fillMaxWidth(),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(when (shown) {
                SpendScope.Month -> appText(R.string.spend_month_title, "PLANS PER MONTH")
                SpendScope.Year -> appText(R.string.spend_year_title, "PAID THIS YEAR")
                SpendScope.All -> spend.since?.let { appText(R.string.spend_all_title, "PAID SINCE %1\$s", it.format(monthYearFormat)) } ?: appText(R.string.ui_total_paid_3c6c3, "Total paid")
            }, color = Muted, style = MaterialTheme.typography.labelSmall)
            Text(displayUsageCost(spend.totalUsd), color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(if (shown == SpendScope.Month) listOfNotNull(
                appText(R.string.spend_annual, "About %1\$s a year", displayUsageCost(spend.totalUsd * 12)).takeIf { spend.totalUsd > 0 },
                appText(R.string.spend_active, "Active plans: %1\$s", spend.active),
                spend.ledgers.takeIf { it > 0 }?.let { appText(R.string.spend_ledgers, "Top-up accounts: %1\$s", it) },
            ).joinToString(" · ") else appText(R.string.spend_payments, "Payments: %1\$s", spend.payments), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        if (spend.services.isNotEmpty()) {
            StackedUsageBar(1f, spend.services.map { serviceColor(it.key) to it.usd.toFloat() })
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { spend.services.forEach { ServiceRow(it) } }
        }
        spend.value?.let { value ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appText(R.string.spend_value, "Your usage at API prices: %1\$s", displayUsageCost(value.usageUsd)), color = Ink, style = MaterialTheme.typography.bodySmall)
                Text(appText(R.string.spend_multiple, "%1\$s× what you paid", String.format(Locale.US, "%.1f", value.multiple)), color = if (value.multiple >= 1) Success else Muted, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
        }
        if (spend.months.any { it.usd > 0 }) SpendMonths(spend.months)
        if (spend.unconverted.isNotEmpty()) Text(appText(R.string.spend_unconverted, "Not counted without an exchange rate: %1\$s", spend.unconverted.joinToString(", ")), color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun serviceColor(key: String): Color = if (key.startsWith("custom:")) Purple else accentFor(key)

@Composable
private fun ServiceRow(service: ServiceSpend) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(serviceColor(service.key), size = 8.dp)
        Spacer(Modifier.width(7.dp))
        Text(service.name.ifBlank { service.provider.providerLabel() }, color = Ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(8.dp))
        Text(displayUsageCost(service.usd), color = Ink, style = MaterialTheme.typography.bodySmall)
    }
}

/** Yearly plans are spread over their months, so one payment doesn't stand out as an expensive month. */
@Composable
private fun SpendMonths(months: List<SpendMonth>) {
    val keys = remember(months) { months.flatMap { it.byService.entries }.groupBy({ it.key }, { it.value }).entries.sortedByDescending { it.value.sum() }.map { it.key } }
    val colors = keys.associateWith { serviceColor(it) }
    val highest = months.maxBy { it.usd }
    val description = appText(R.string.spend_history_description, "Subscription cost by month. Highest: %1\$s in %2\$s.", displayUsageCost(highest.usd), highest.month.format(monthYearFormat))
    val line = Line
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(appText(R.string.spend_history, "LAST 12 MONTHS"), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Canvas(Modifier.fillMaxWidth().height(72.dp).semantics { contentDescription = description }) {
            val slot = size.width / months.size
            drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            months.forEachIndexed { index, month ->
                var bottom = size.height
                keys.forEach { key ->
                    val height = (size.height * (month.byService[key] ?: 0.0) / highest.usd).toFloat()
                    if (height > 0f) drawRect(colors.getValue(key), Offset(index * slot + slot * 0.17f, bottom - height), Size(slot * 0.66f, height))
                    bottom -= height
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(months.first().month.format(monthYearFormat), color = Muted, style = MaterialTheme.typography.labelSmall)
            Text(months.last().month.format(monthYearFormat), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}
