package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.R
import io.github.theminionooo.tokenmonitor.data.storage.DisplayOptions
import io.github.theminionooo.tokenmonitor.data.storage.visibleLimitAccounts
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.LimitAccount
import io.github.theminionooo.tokenmonitor.domain.LimitWindow
import java.time.Instant

internal fun LimitWindow.isCodexTopUp(provider: String): Boolean =
    provider == "codex" && kind == "billing" && metric == "credits" && currency == "CREDITS" && showMeter == false

internal fun codexTopUpValue(provider: String, window: LimitWindow): String? {
    if (!window.isCodexTopUp(provider)) return null
    return window.remaining?.takeIf { it.isFinite() && it >= 0.0 }?.let { formatWindowAmount(it, window.currency) }
        ?: window.detail.takeIf { it == "Unlimited" }?.let { appText(R.string.ui_codex_credits_unlimited, "Unlimited") }
}

private const val ANTIGRAVITY_WEEKLY_BLOCK = "You have hit your weekly limit, the 5-hour limit does not currently apply."
private val antigravityWeeklySuffix = Regex("\\s+weekly$", RegexOption.IGNORE_CASE)
private val antigravitySessionSuffix = Regex("\\s+5-hour$", RegexOption.IGNORE_CASE)

private fun LimitWindow.quotaGroup(suffix: Regex): String? {
    val label = label.trim()
    return suffix.find(label)?.let { label.substring(0, it.range.first).takeIf(String::isNotBlank) }
}

private fun LimitAccount.withBlockedFiveHourQuota(): LimitAccount {
    if (provider != "antigravity") return this
    val exhaustedGroups = windows.filter { it.kind == "weekly" && it.showMeter != false && it.usedPercent == 100.0 }
        .mapNotNull { it.quotaGroup(antigravityWeeklySuffix) }.toSet()
    if (exhaustedGroups.isEmpty()) return this
    return copy(windows = windows.map { window ->
        if (window.kind == "session" && window.showMeter == false &&
            window.remainingPercent == null && window.usedPercent == null &&
            window.resetDescription.startsWith(ANTIGRAVITY_WEEKLY_BLOCK) &&
            window.quotaGroup(antigravitySessionSuffix) in exhaustedGroups
        ) window.copy(showMeter = true, usedPercent = 100.0, remainingPercent = 0.0, resetDescription = "")
        else window
    })
}

internal fun dashboardLimitAccounts(accounts: List<LimitAccount>, options: DisplayOptions): List<LimitAccount> {
    val hasMuseWeb = accounts.any { it.provider == "muse" && it.source == "web" && (it.status == "ok" || it.stale) }
    val reported = if (hasMuseWeb) accounts.filterNot {
        it.provider == "muse" && it.source == "cli" && it.status == "notConfigured" && !it.stale && it.windows.isEmpty()
    } else accounts
    val visible = visibleLimitAccounts(reported.map { it.withBlockedFiveHourQuota() }, options)
    if (options.showAccountEmails) return visible
    // Several logins of one tool would look the same with their emails hidden, so each is named by its masked one.
    val logins = visible.groupingBy { limitDisplayProvider(it) }.eachCount()
    return visible.map { if (logins.getValue(limitDisplayProvider(it)) > 1 && it.accountName.isBlank()) it.copy(accountName = it.accountEmail) else it }
}

internal fun quotaRemainingPercent(window: LimitWindow): Double? =
    (window.remainingPercent?.takeIf { it.isFinite() }
        ?: window.usedPercent?.takeIf { it.isFinite() }?.let { 100.0 - it })?.coerceIn(0.0, 100.0)

/**
 * The whole-number "% left" every view and widget shows: [remaining] of [limit] rounded half up like the
 * desktop's `Math.round`, clamped to 0..100, or null when the ratio cannot be computed.
 */
internal fun quotaPercentLeft(remaining: Double?, limit: Double?): Int? {
    if (remaining == null || limit == null || !remaining.isFinite() || !limit.isFinite() || limit <= 0.0) return null
    return Math.round((remaining * 100.0 / limit).coerceIn(0.0, 100.0)).toInt()
}

/**
 * Desktop v0.70 meters a MiniMax pay-as-you-go balance against itself: full while money remains, empty at zero
 * or below. It only draws the bar; the figure stays the amount, and other balances keep their own presentation.
 */
internal fun balanceMeterPercent(provider: String, window: LimitWindow): Double? =
    if (provider != "minimax" || window.metric != "credits" || window.showMeter == false || quotaRemainingPercent(window) != null) null
    else window.remaining?.takeIf { it.isFinite() }?.let { if (it > 0.0) 100.0 else 0.0 }

/** A window's percent left, whether the Hub reports it directly or as the complement of percent used. */
internal fun quotaPercentLeft(window: LimitWindow): Int? = quotaPercentLeft(quotaRemainingPercent(window), 100.0)

/** Spend and Ollama credit rows show money; their meters keep the reported ratio. */
internal fun limitReportedAmount(provider: String, window: LimitWindow): Double? = when {
    window.metric == "spend" -> window.used
    provider == "ollama" && window.metric == "credits" -> window.remaining
    else -> null
}

/** Vercel's monthly Token Pass reads as a percentage; this is the money behind it. */
internal fun tokenPassAmounts(provider: String, window: LimitWindow, showUsed: Boolean): String? {
    if (provider != "vercel" || window.metric != "credits" || window.showMeter == false) return null
    val limit = window.limit?.takeIf { it.isFinite() && it > 0 } ?: return null
    val remaining = window.remaining?.takeIf { it.isFinite() } ?: return null
    val amount = if (showUsed) (limit - remaining).coerceAtLeast(0.0) else remaining
    return "${formatWindowAmount(amount, window.currency)} / ${formatWindowAmount(limit, window.currency)}"
}

internal fun limitQuotaCount(account: LimitAccount, window: LimitWindow, showUsed: Boolean): String? {
    if (window.metric == "spend") return null
    val notionPool = account.provider == "notion" && window.kind == "billing" &&
        (window.label == "Standard" || window.label == "Select")
    val harkPool = account.provider == "hark" && (window.kind == "daily" || window.kind == "billing")
    if (!notionPool && !harkPool) return null
    val limit = window.limit?.takeIf { it.isFinite() && it > 0 } ?: return null
    val amount = (if (showUsed) window.used else window.remaining)?.takeIf { it.isFinite() && it >= 0 } ?: return null
    if (notionPool) return "${formatWindowAmount(amount, "CREDITS")} / ${formatWindowAmount(limit, "CREDITS")}"
    return "${formatCompactTokens(amount.toLong())} / ${formatCompactTokens(limit.toLong())}"
}

/** This rounded website label is presentation text, never a measured token counter. */
internal fun museAdditionalTokens(account: LimitAccount, window: LimitWindow): String? =
    window.resetDescription.takeIf {
        account.provider == "muse" && account.source == "web" && window.metric == "credits" &&
            it.endsWith(" tokens left") && it.removeSuffix(" tokens left").isNotBlank()
    }?.removeSuffix(" tokens left")

internal fun limitWindowTitle(account: LimitAccount, window: LimitWindow): String {
    if (museAdditionalTokens(account, window) != null) return appText(R.string.ui_additional_tokens, "Additional tokens")
    val title = windowTitle(window, account.windows, account.provider)
    val product = when {
        account.provider == "opencode" && window.productId == "go" -> "Go"
        account.provider == "opencode" && window.productId == "zen" -> "Zen"
        else -> return title
    }
    return if (title.equals(product, ignoreCase = true) || title.startsWith("$product ", ignoreCase = true)) title
    else "$product · $title"
}

internal fun alibabaRegionLabel(account: LimitAccount): String? {
    if (account.provider != "alibaba") return null
    return when (account.region) {
        "cn" -> appText(R.string.ui_r2_plan_team, "%1\$s Team", "Bailian")
        "cn-personal" -> appText(R.string.ui_r2_plan_personal, "%1\$s Personal", "Bailian")
        "intl" -> appText(R.string.ui_r2_plan_team, "%1\$s Team", "Model Studio")
        "intl-personal" -> appText(R.string.ui_r2_plan_personal, "%1\$s Personal", "Model Studio")
        else -> null
    }
}

internal fun prioritizeAvailableLimits(providers: List<LimitAccount>): List<LimitAccount> = providers.withIndex()
    .sortedWith(compareBy<IndexedValue<LimitAccount>> { it.value.windows.isEmpty() }
        .thenBy { account -> account.value.windows.mapNotNull(::quotaRemainingPercent).minOrNull() ?: 101.0 }
        .thenBy { it.index })
    .map { it.value }

internal fun LimitAccount.hasUnavailableAntigravityCliQuota(): Boolean =
    provider == "antigravity" && source == "cli" && status == "unavailable"

internal data class QuotaNote(val text: String, val priority: Int, val remaining: Double = 101.0, val boundary: Long = Long.MAX_VALUE)

internal fun limitAttention(snapshot: HubSnapshot, now: Long): List<QuotaNote> = snapshot.stats.limits.providers.flatMap { account ->
    val updated = runCatching { Instant.parse(account.updatedAt.ifBlank { snapshot.stats.limits.updatedAt }).toEpochMilli() }.getOrNull()
    val staleAfter = snapshot.stats.staleAfterMs?.takeIf { it > 0 } ?: 600_000L
    val provider = limitDisplayProvider(account).providerLabel()
    if (updated == null || snapshot.fromCache || snapshot.stale || account.hasUnavailableAntigravityCliQuota() ||
        updated > now + 60_000L || now - updated > staleAfter
    ) {
        listOf(QuotaNote(if (updated == null) appText(R.string.ui_r2_freshness_unavailable, "%1\$s: freshness unavailable", provider)
            else appText(R.string.ui_r2_saved_quota_refresh, "%1\$s: saved quota; refresh to confirm", provider), 3))
    } else account.windows.mapNotNull { window ->
        val remaining = quotaRemainingPercent(window)
        val reset = runCatching { Instant.parse(window.resetsAt).toEpochMilli() }.getOrNull()
        val label = localizedWindowLabel(window.label.ifBlank { window.kind })
        when {
            reset != null && reset <= now -> QuotaNote(appText(R.string.ui_1_s_2_s_3_s_awaiting_updated_quota_3e4e5, "%1\$s %2\$s: %3\$s; awaiting updated quota", provider, label, formatBoundary(window.resetsAt, window.boundaryKind, now)), 1, boundary = reset)
            remaining != null && (quotaPercentLeft(window) ?: 100) <= 20 -> QuotaNote(appText(R.string.ui_1_s_2_s_3_s_left_003dd, "%1\$s %2\$s: %3\$s%% left", provider, label, quotaPercentLeft(window)), 0, remaining)
            reset != null && reset - now <= 3_600_000L -> QuotaNote("$provider $label: ${formatBoundary(window.resetsAt, window.boundaryKind, now)}", 2, boundary = reset)
            else -> null
        }
    }
}.sortedWith(compareBy<QuotaNote> { it.priority }.thenBy { it.remaining }.thenBy { it.boundary })
    .distinctBy { it.text }
