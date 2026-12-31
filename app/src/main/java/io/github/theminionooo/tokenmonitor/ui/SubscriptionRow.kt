package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ButtonDefaults
import io.github.theminionooo.tokenmonitor.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.domain.accountNameFor
import io.github.theminionooo.tokenmonitor.domain.Subscription
import java.time.LocalDate

@Composable
internal fun SubscriptionRow(subscription: Subscription, showEmail: Boolean = false) {
    var expanded by rememberSaveable(subscription.id) { mutableStateOf(false) }
    var shownPayments by rememberSaveable(subscription.id) { mutableIntStateOf(10) }
    val topUp = subscription.isTopUp()
    val amount = if (topUp) topUpTotalMinor(subscription) else subscription.amountMinor.takeIf { subscription.amountReported && subscription.kind == "subscription" }
    val boundary = subscriptionBoundary(subscription, LocalDate.now())
    Column(Modifier.fillMaxWidth().then(if (LocalPalette.current.depth == null) Modifier.padding(bottom = 8.dp) else Modifier.layerCard().cardInset()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(Modifier.clickable(onClickLabel = appText(R.string.ui_show_payment_details_740d1, "Show payment details")) { expanded = !expanded }) {
            DesktopDetailRow(
                label = subscription.customName.ifBlank { subscription.provider.providerLabel() },
                subtitle = subscription.planName.ifBlank { if (topUp) appText(R.string.ui_top_ups_3d9e3, "Top-ups") else appText(R.string.ui_subscription_8fde4, "Subscription") },
                value = amount?.let { formatSubscriptionAmount(it, subscription.currency) } ?: appText(R.string.ui_not_reported_98e85, "Not reported"),
                detail = if (topUp) appText(R.string.ui_total_paid_3c6c3, "Total paid") else subscriptionCadence(subscription),
                color = Purple, upstreamName = subscription.provider, card = false,
            )
        }
        if (boundary != null) {
            val label = if (subscription.autoRenew && subscription.endDate.isBlank()) appText(R.string.label_next_renewal, "Next renewal") else appText(R.string.label_coverage_ends, "Coverage ends")
            Text("$label: ${boundary.format(longDateFormat)}", color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        if (!subscription.autoRenew && !topUp) Text(appText(R.string.ui_auto_renew_off_836e5, "Auto-renew off"), color = Muted, style = MaterialTheme.typography.labelSmall)
        val identity = listOf(accountNameFor(subscription.customAccountName, showEmail), accountNameFor(subscription.binding.profileName, showEmail), subscription.binding.accountEmail.takeIf { showEmail }.orEmpty()).filter(String::isNotBlank).joinToString(" · ")
        if (identity.isNotBlank()) Text(identity, color = Muted, style = MaterialTheme.typography.labelSmall)
        TextButton(onClick = { expanded = !expanded }, contentPadding = if (LocalPalette.current.depth == null) ButtonDefaults.TextButtonContentPadding else PaddingValues(vertical = 8.dp)) { Text(if (expanded) appText(R.string.ui_hide_payment_details_ed3a2, "Hide payment details") else appText(R.string.ui_show_payment_details_740d1, "Show payment details")) }
        if (expanded) {
            if (subscription.startDate.isNotBlank() && !topUp) Text(appText(R.string.ui_started_1_s_3245b, "Started: %1\$s", longDate(subscription.startDate)), color = Muted, style = MaterialTheme.typography.labelSmall)
            if (subscription.note.isNotBlank()) Text(subscription.note, color = Muted, style = MaterialTheme.typography.bodySmall)
            if (topUp && subscription.topUps.isEmpty()) Text(appText(R.string.ui_no_recorded_top_ups_32c60, "No recorded top-ups"), color = Muted, style = MaterialTheme.typography.labelSmall)
            if (!topUp && subscription.periods.size > 1) {
                Text(appText(R.string.ui_subscription_plan_history, "Plan history"), color = Muted, style = MaterialTheme.typography.labelSmall)
                subscription.periods.take(shownPayments).forEach { period ->
                    val dates = listOf(period.startDate, period.endDate).filter(String::isNotBlank).joinToString(" – ", transform = ::longDate)
                    val amountLabel = period.amountMinor?.let { formatSubscriptionAmount(it, period.currency.ifBlank { subscription.currency }) }
                    val summary = listOfNotNull(period.planName.takeIf(String::isNotBlank), dates, amountLabel).joinToString(" · ")
                    Text(summary, color = Ink, style = MaterialTheme.typography.bodySmall)
                }
            }
            subscription.topUps.take(shownPayments).forEach { payment ->
                val paid = formatSubscriptionAmount(payment.amountMinor, subscription.currency)
                val credited = payment.creditAmountMinor?.let {
                    val value = formatSubscriptionAmount(it, payment.creditCurrency.ifBlank { subscription.currency })
                    appText(R.string.ui_subscription_credited, "Credited: %1\$s", value)
                }
                Text(listOfNotNull(payment.date.takeIf(String::isNotBlank)?.let(::longDate), paid, credited).joinToString(" · "), color = Ink, style = MaterialTheme.typography.bodySmall)
            }
            if (maxOf(subscription.topUps.size, subscription.periods.size) > shownPayments) TextButton(onClick = { shownPayments += 10 }) { Text(appText(R.string.ui_show_more_payments_1d9ec, "Show more payments")) }
        }
    }
}
