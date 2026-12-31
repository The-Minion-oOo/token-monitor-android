package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.LimitBarMetric
import io.github.theminionooo.tokenmonitor.domain.accountNameFor
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.LimitAccount
import io.github.theminionooo.tokenmonitor.domain.LimitAccountPresentation
import io.github.theminionooo.tokenmonitor.domain.LimitWindow

/*
 * Limits and Subscriptions lists.
 */
internal fun LazyListScope.limitItems(
    snapshot: HubSnapshot,
    displayOptions: DisplayOptions,
    presentation: LimitAccountPresentation?,
) {
    val visibleAccounts = dashboardLimitAccounts(snapshot.stats.limits.providers, displayOptions)
    item { LimitAttentionPanel(snapshot.copy(stats = snapshot.stats.copy(limits = snapshot.stats.limits.copy(providers = visibleAccounts)))) }
    if (snapshot.stats.limits.providers.isEmpty()) item { MutedCopy(appText(R.string.ui_no_account_limits_are_available_from_this_hub_yet_ed63e, "No account limits are available from this Hub yet."), modifier = Modifier.padding(vertical = 12.dp)) }
    else {
        val prioritized = prioritizeAvailableLimits(visibleAccounts)
        val providers = presentation?.applyNames(presentation.applyOrder(prioritized)) ?: prioritized
        val keys = uniqueKeys(providers, ::limitAccountIdentity)
        itemsIndexed(providers, key = { index, _ -> keys[index] }) { _, account ->
            LimitAccountRow(account, displayOptions)
        }
    }
    if (snapshot.subscriptions.entries.isNotEmpty()) {
        item { Text(appText(R.string.ui_subscriptions_5c8f4, "SUBSCRIPTIONS"), color = Ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp)) }
        item { SubscriptionSummary(snapshot, displayOptions) }
        val subscriptions = snapshot.subscriptions.entries
        val keys = uniqueKeys(subscriptions) { it.id }
        itemsIndexed(subscriptions, key = { index, _ -> keys[index] }) { _, subscription -> SubscriptionRow(subscription, displayOptions.showAccountEmails) }
    }
}

/** Nobody signs in to these; the desktop reads them with a key. */
private val apiKeyProviders = setOf("deepseek", "factory", "minimax", "openrouter", "vercel")

/** The desktop's wording for a provider row that has no quota window to draw. */
internal fun limitStatusLabel(status: String, provider: String = ""): String = when (status) {
    "notConfigured" -> if (provider in apiKeyProviders) appText(R.string.limits_add_api_key, "Add API key") else appText(R.string.ui_not_signed_in_848d8, "Not signed in")
    "unauthorized" -> if (provider in apiKeyProviders) appText(R.string.limits_update_api_key, "Update API key") else appText(R.string.ui_sign_in_again_7842f, "Sign in again")
    "disabled" -> appText(R.string.ui_disabled_f4f44, "Disabled")
    "noSyncedData" -> appText(R.string.ui_no_synced_data_10b38, "No synced data")
    "rateLimited", "sourceRateLimited" -> appText(R.string.ui_limited_ceeaa, "Limited")
    "unavailable", "error" -> appText(R.string.ui_unavailable_2c9c1, "Unavailable")
    "ok" -> appText(R.string.ui_no_quota_reported_6a147, "No quota reported")
    else -> appText(R.string.ui_not_available_d1a17, "Not available")
}

@Composable
internal fun LimitAccountRow(account: LimitAccount, displayOptions: DisplayOptions) {
    Column(modifier = Modifier.fillMaxWidth().then(if (LocalPalette.current.depth == null) Modifier.padding(bottom = 13.dp) else Modifier.layerCard().cardInset(vertical = 13.dp)), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UpstreamToolMark(account.provider, if (LocalPalette.current.depth == null) Blue else accentFor(account.provider), size = 10.dp, limitProvider = true, tile = true)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleSubtitleGap)) {
                Text(limitDisplayProvider(account).ifBlank { appText(R.string.ui_provider_7ceee, "Provider") }.providerLabel(), color = Ink, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val email = account.accountEmail.takeIf { displayOptions.showAccountEmails }.orEmpty()
                val source = account.sourceDeviceId.takeIf { displayOptions.showLimitSource && it.isNotBlank() }?.let { appText(R.string.ui_source_1_s_ab512, "Source %1\$s", it.displayName()) }
                val updated = account.updatedAt.relativeAge(LocalNow.current).takeIf { it.isNotBlank() }?.let { appText(R.string.ui_updated_1_s_62d23, "Updated %1\$s", it) }
                val meta = listOf(account.productLabel, accountNameFor(account.accountName, displayOptions.showAccountEmails), account.plan, alibabaRegionLabel(account), email, source, updated).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (account.windows.isEmpty() || account.hasUnavailableAntigravityCliQuota()) {
                Spacer(Modifier.width(10.dp))
                Text(limitStatusLabel(account.status, account.provider), color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        if (account.windows.isNotEmpty()) {
            account.windows.chunked(2).forEach { windows ->
                Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LimitColumnGap)) {
                    windows.forEachIndexed { index, window ->
                        if (index > 0) LimitColumnDivider()
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            val usedPercent = window.usedPercent ?: window.remainingPercent?.let { 100.0 - it }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val additionalTokens = museAdditionalTokens(account, window)
                                Text(limitWindowTitle(account, window), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f).padding(end = LimitLabelGap), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val amount = limitReportedAmount(account.provider, window)
                                val display = codexTopUpValue(account.provider, window)
                                    ?: additionalTokens
                                    ?: limitQuotaCount(account, window, displayOptions.limitBarMetric == LimitBarMetric.Used)
                                    ?: amount?.let { formatWindowAmount(it, window.currency) } ?: (if (displayOptions.limitBarMetric == LimitBarMetric.Remaining) {
                                    quotaPercentLeft(window)?.let { appText(R.string.ui_1_s_left_e96f9, "%1\$s%% left", it) }
                                } else {
                                    usedPercent?.let { appText(R.string.ui_1_s_used_f116e, "%1\$s used", formatPercent(it)) }
                                })
                                    ?: window.remaining?.let { formatWindowAmount(it, window.currency) }
                                    ?: appText(R.string.ui_not_reported_98e85, "Not reported")
                                val textRisk = (((usedPercent ?: balanceMeterPercent(account.provider, window)?.let { 100.0 - it }) ?: 0.0).coerceIn(0.0, 100.0) / 100.0).toFloat()
                                if (quotaColor(textRisk) != Success) {
                                    StatusDot(quotaColor(textRisk), size = 5.dp)
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(display, color = quotaTextColor(textRisk), style = MaterialTheme.typography.labelSmall)
                            }
                            LimitWindowMeter(account.provider, window, displayOptions.limitBarMetric)
                            tokenPassAmounts(account.provider, window, displayOptions.limitBarMetric == LimitBarMetric.Used)?.let { Text(it, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            if (window.detail.isNotBlank() && !window.isCodexTopUp(account.provider)) Text(window.detail, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            formatBoundary(window.resetsAt, window.boundaryKind, LocalNow.current).takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        }
                    }
                    if (windows.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (io.github.theminionooo.tokenmonitor.data.storage.providerDetailKey(account.provider, "details") !in displayOptions.hiddenLimitItems) ProviderDetailRows(account)
        account.spend?.takeIf { io.github.theminionooo.tokenmonitor.data.storage.providerDetailKey(account.provider, "spend") !in displayOptions.hiddenLimitItems }?.let { spend ->
            limitSpendRows(spend).forEach { (label, amount) ->
                Text("$label ${formatWindowAmount(amount, spend.currency)}", color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            if (spend.locallyTracked && (spend.today != null || spend.week != null) && spend.trackingSince.isNotBlank()) {
                Text(appText(R.string.ui_tracked_since_1_s_3065e, "Tracked since %1\$s", spend.trackingSince), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        RowDivider()
    }
}

/** Like the desktop, a meter takes its provider's colour on a 16% track; risk tones take over once the window runs low. */
@Composable
internal fun LimitWindowMeter(provider: String, window: LimitWindow, metric: LimitBarMetric) {
    if (window.showMeter == false) return
    val left = window.remainingPercent ?: window.usedPercent?.let { 100.0 - it } ?: balanceMeterPercent(provider, window) ?: return
    val used = 100.0 - left
    val tone = quotaColor((used.coerceIn(0.0, 100.0) / 100.0).toFloat())
    val vendor = accentFor(provider)
    UsageBar(((if (metric == LimitBarMetric.Remaining) left else used).coerceIn(0.0, 100.0) / 100.0).toFloat(),
        if (tone == Success) vendor else tone, track = vendor.copy(alpha = 0.16f))
}

/** Space between two limit windows on one line, with a hairline in the middle so each percentage sits with its own window. */
internal val LimitColumnGap = 5.dp
/** Minimum space between a window's label and its value. */
internal val LimitLabelGap = 2.dp

@Composable
internal fun LimitColumnDivider() {
    Box(Modifier.fillMaxHeight().width(1.dp).background(Line))
}
