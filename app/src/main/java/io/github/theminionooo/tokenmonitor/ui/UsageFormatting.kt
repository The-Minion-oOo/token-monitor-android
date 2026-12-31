package io.github.theminionooo.tokenmonitor.ui

// Source origin: tm-android-1fe514ceeabd3cccd77ffd1f

import io.github.theminionooo.tokenmonitor.R
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale

// Formatters are built once; they are used on every frame while a total rolls.
private val wholeNumberFormat: NumberFormat = NumberFormat.getNumberInstance(Locale.US)
private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(Locale.US)
private val twoDecimalFormat: NumberFormat = NumberFormat.getNumberInstance(Locale.US).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}
private val dateTimeFormat: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMM d, h:mm a", AppLanguage.locale())
private val clockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val shortDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d")
internal val dayFormat: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE, MMM d", AppLanguage.locale())

/** A date pattern in the app language's own order and words ("Sep 7", "9月7日"), from Android's skeletons; plain English order off-device. */
private fun skeletonFormat(skeleton: String, fallback: String, locale: Locale = AppLanguage.locale(), compact: Boolean = false): DateTimeFormatter {
    val localized = runCatching { android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton) }.getOrNull() ?: fallback
    val pattern = if (compact) localized.replace(", ", " ") else localized
    return runCatching { DateTimeFormatter.ofPattern(pattern, locale) }.getOrElse { DateTimeFormatter.ofPattern(fallback, locale) }
}
internal val monthDayFormat: DateTimeFormatter get() = skeletonFormat("MMMd", "MMM d")
internal val longDateFormat: DateTimeFormatter get() = skeletonFormat("yMMMd", "MMM d, yyyy")
internal val monthYearFormat: DateTimeFormatter get() = skeletonFormat("yMMM", "MMM yyyy")

/** "2027-01-01" as "Jan 1, 2027", or the value unchanged when it isn't a date. */
internal fun longDate(value: String): String = runCatching { LocalDate.parse(value.take(10)).format(longDateFormat) }.getOrDefault(value)

/** A "2026-09" month key as "Sep 2026", or the key unchanged when it isn't one. */
internal fun monthLabel(value: String): String = runCatching { java.time.YearMonth.parse(value.take(7)).format(monthYearFormat) }.getOrDefault(value)

internal fun formatTokens(tokens: Long): String = wholeNumberFormat.format(tokens)

private val compactUnits = listOf(1_000L to "K", 1_000_000L to "M", 1_000_000_000L to "B", 1_000_000_000_000L to "T")

/** [tokens] in tenths of [unit], rounded half up in whole numbers so the unit check below sees the rounded value. */
private fun tenthsOf(tokens: Long, unit: Long): Long {
    val step = unit / 10
    return tokens / step + if (tokens % step >= step / 2) 1 else 0
}

/** Set from the saved display choices, because the widgets format totals outside Compose. */
@Volatile internal var useLocalTokenUnits = false

/** Suffixes for 10^4, 10^8 and 10^12, or null for a language that counts in thousands. */
internal fun localTokenUnits(locale: Locale): List<String>? = when (locale.language) {
    "ko" -> listOf("만", "억", "조")
    "ja" -> listOf("万", "億", "兆")
    // 兆 can also mean a million in mainland China.
    "zh" -> if (locale.script == "Hant" || locale.country in setOf("TW", "HK", "MO")) listOf("萬", "億", "兆") else listOf("万", "亿", "万亿")
    else -> null
}

/** Two decimals below ten and one above, like the desktop, which drops trailing zeros except in lists ([keepZeros]). [narrow] keeps widget columns to three or four digits. */
internal fun formatLocalTokens(tokens: Long, suffixes: List<String>, narrow: Boolean = false, keepZeros: Boolean = false): String {
    if (tokens < 10_000L) return formatTokens(tokens)
    fun shown(index: Int): java.math.BigDecimal {
        val scaled = tokens.toBigDecimal().movePointLeft(4 * (index + 1))
        val digits = if (narrow) (if (scaled < java.math.BigDecimal(100)) 1 else 0) else if (scaled < java.math.BigDecimal.TEN) 2 else 1
        return scaled.setScale(digits, java.math.RoundingMode.HALF_UP)
    }
    var index = suffixes.indices.last { tokens.toBigDecimal().movePointLeft(4 * (it + 1)) >= java.math.BigDecimal.ONE }
    // 99,999,999 is 1億, not 10000万.
    if (index < suffixes.lastIndex && shown(index) >= java.math.BigDecimal(10_000)) index++
    return shown(index).let { if (keepZeros) it else it.stripTrailingZeros() }.toPlainString() + suffixes[index]
}

internal fun formatCompactTokens(tokens: Long, keepZeros: Boolean = false): String {
    if (tokens < 10_000L) return formatTokens(tokens)
    if (useLocalTokenUnits) localTokenUnits(AppLanguage.locale())?.let { return formatLocalTokens(tokens, it, keepZeros = keepZeros) }
    var index = compactUnits.indexOfLast { tokens >= it.first }
    var tenths = tenthsOf(tokens, compactUnits[index].first)
    // A value that rounds up to 1000.0 of a unit belongs to the next one: 999,960 is 1.0M, not 1000.0K.
    while (tenths >= 10_000L && index < compactUnits.lastIndex) {
        index++
        tenths = tenthsOf(tokens, compactUnits[index].first)
    }
    return "${tenths / 10}.${tenths % 10}${compactUnits[index].second}"
}

internal fun formatMoney(value: Double): String = currencyFormat.format(value)

private fun currencyFractionDigits(code: String): Int = if (code == "JPY" || code == "KRW") 0 else 2

/** Android spells the lira out; the desktop shows its sign. */
private fun String.withLiraSign() = replace("TRY\u00A0", "₺").replace("TRY", "₺")

/** A missing catalog price is not a zero rate. Keep the known subtotal explicit. */
internal fun formatUsageCost(value: Double, unpricedTokens: Long = 0, compact: Boolean = false,
    currency: io.github.theminionooo.tokenmonitor.data.storage.UsageCurrency = io.github.theminionooo.tokenmonitor.data.storage.UsageCurrency()): String {
    val converted = value * currency.rate
    val amount = if (currency.code == "USD") formatMoney(value) else if (converted.isFinite()) NumberFormat.getCurrencyInstance(Locale.US).apply {
        this.currency = java.util.Currency.getInstance(currency.code)
        val digits = currencyFractionDigits(currency.code)
        minimumFractionDigits = digits
        maximumFractionDigits = digits
    }.format(converted).withLiraSign() else appText(R.string.format_not_reported, "Not reported")
    if (unpricedTokens <= 0) return amount
    val known = if (value > 0) amount else "—"
    if (compact) return if (value > 0) "$known + ?" else "— (?)"
    val missing = appText(R.string.format_unpriced, "%1\$s unpriced", formatCompactTokens(unpricedTokens))
    return if (value > 0) "$known + $missing" else "— ($missing)"
}

/** A cost for one-line slots: from 10,000 of the display currency it takes the token count's short form ("$15.3K"). */
internal fun formatShortCost(value: Double, unpricedTokens: Long = 0,
    currency: io.github.theminionooo.tokenmonitor.data.storage.UsageCurrency = io.github.theminionooo.tokenmonitor.data.storage.UsageCurrency()): String {
    val converted = value * currency.rate
    if (!converted.isFinite() || converted < 10_000 || converted >= Long.MAX_VALUE) return formatUsageCost(value, unpricedTokens, compact = true, currency)
    val symbol = NumberFormat.getCurrencyInstance(Locale.US).apply {
        this.currency = java.util.Currency.getInstance(currency.code)
        maximumFractionDigits = 0
    }.format(1).removeSuffix("1").withLiraSign()
    return symbol + formatCompactTokens(converted.toLong()) + if (unpricedTokens > 0) " + ?" else ""
}

/** When saved data was read: the clock time today, the date before that. */
internal fun formatSavedMoment(timestamp: Long, now: Long, use24Hour: Boolean, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = AppLanguage.locale()): String {
    val moment = Instant.ofEpochMilli(timestamp)
    val today = moment.atZone(zone).toLocalDate() == Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return if (today) widgetTimestampFormat(locale, zone, use24Hour, dateSkeleton = null).format(moment)
        else skeletonFormat("MMMd", "MMM d", locale).withDecimalStyle(DecimalStyle.STANDARD).withZone(zone).format(moment)
}

internal fun formatSubscriptionAmount(amountMinor: Long, currency: String): String {
    val units = BigDecimal.valueOf(amountMinor, 2)
    if (currency == "USD") return currencyFormat.format(units)
    val formatter = if (currencyFractionDigits(currency) == 0) wholeNumberFormat else twoDecimalFormat
    return "$currency ${formatter.format(units)}"
}

/**
 * Balances and spend in their reported currency, as the desktop prints them: `$` and `¥` symbols, other codes
 * spelled out, provider credits bare, always to the cent. An amount without a currency is a plain count.
 */
internal fun formatWindowAmount(value: Double, currency: String): String = when (val code = currency.trim().uppercase(Locale.US)) {
    "" -> wholeNumberFormat.format(value)
    "USD" -> formatMoney(value)
    "CNY" -> "¥${twoDecimalFormat.format(value)}"
    "CREDITS" -> twoDecimalFormat.format(value)
    else -> "$code ${twoDecimalFormat.format(value)}"
}

/** The desktop `formatDuration`: `2d 21h`, `1h 59m`, `5m`, or `<1m`, rounded to the minute. */
internal fun formatDuration(milliseconds: Long): String {
    val totalMinutes = Math.round(milliseconds.coerceAtLeast(0L) / 60_000.0)
    val days = totalMinutes / 1_440
    val hours = (totalMinutes % 1_440) / 60
    val minutes = totalMinutes % 60
    return when {
        days > 0 -> appText(R.string.format_r2_duration_dh, "%1\$sd %2\$sh", days, hours)
        hours > 0 -> appText(R.string.format_r2_duration_hm, "%1\$sh %2\$sm", hours, minutes)
        minutes > 0 -> appText(R.string.format_r2_duration_m, "%1\$sm", minutes)
        else -> appText(R.string.format_r2_duration_lt1m, "<1m")
    }
}

/** The desktop `formatActiveDuration`: total hours and minutes, such as `542h 28m`. */
internal fun formatActiveDuration(milliseconds: Long): String {
    val totalMinutes = Math.round(milliseconds.coerceAtLeast(0L) / 60_000.0)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) appText(R.string.format_r2_duration_hm, "%1\$sh %2\$sm", hours, minutes)
    else appText(R.string.format_r2_duration_m, "%1\$sm", minutes)
}

/** The desktop `formatReset`: a countdown such as `Reset 1h 59m`, `Reset now` once due, or nothing without a timestamp. */
internal fun formatReset(resetsAt: String, now: Long): String {
    val target = runCatching { Instant.parse(resetsAt).toEpochMilli() }.getOrNull() ?: return ""
    val remaining = target - now
    return if (remaining <= 0) appText(R.string.format_reset_now, "Reset now") else appText(R.string.format_reset, "Reset %1\$s", formatDuration(remaining))
}

/** v0.56 keeps one timestamp but tells readers whether it resets, expires, or does both. */
internal fun formatBoundary(resetsAt: String, boundaryKind: String, now: Long): String {
    val target = runCatching { Instant.parse(resetsAt).toEpochMilli() }.getOrNull() ?: return ""
    val remaining = target - now
    val suffix = if (remaining <= 0) appText(R.string.format_now, "now") else formatDuration(remaining)
    return when (boundaryKind.lowercase()) {
        "expiry" -> appText(R.string.format_expires, "Expires %1\$s", suffix)
        "mixed" -> if (remaining <= 0) appText(R.string.format_changes_now, "Changes now") else appText(R.string.format_changes, "Changes in %1\$s", suffix)
        else -> appText(R.string.format_reset, "Reset %1\$s", suffix)
    }
}

internal data class WidgetBoundaryLabel(val full: String, val compact: String) {
    fun fitting(fits: (String) -> Boolean): String = if (fits(full)) full else compact
}

internal fun formatWidgetBoundary(
    resetsAt: String,
    boundaryKind: String,
    formatter: DateTimeFormatter,
    compactFormatter: DateTimeFormatter,
): WidgetBoundaryLabel {
    val instant = runCatching { Instant.parse(resetsAt) }.getOrNull() ?: return WidgetBoundaryLabel("", "")
    val kind = boundaryKind.lowercase(Locale.ROOT)
    fun label(date: String): String = when (kind) {
        "expiry" -> appText(R.string.format_expires, "Expires %1\$s", date)
        "mixed" -> appText(R.string.format_widget_changes_at, "Changes %1\$s", date)
        else -> appText(R.string.format_reset, "Reset %1\$s", date)
    }
    val compactDate = compactFormatter.format(instant)
    val compact = when (kind) {
        "expiry" -> appText(R.string.format_widget_expiry_compact, "Ends %1\$s", compactDate)
        "mixed" -> appText(R.string.format_widget_change_compact, "Change %1\$s", compactDate)
        else -> appText(R.string.format_widget_reset_compact, "Reset %1\$s", compactDate)
    }
    return WidgetBoundaryLabel(label(formatter.format(instant)), compact)
}

internal fun widgetTimestampFormat(
    locale: Locale,
    zoneId: ZoneId,
    use24Hour: Boolean,
    dateSkeleton: String? = "MMMd",
): DateTimeFormatter {
    val time = if (use24Hour) "Hm" else "hm"
    val fallbackDate = when (dateSkeleton) {
        null -> ""
        "Md" -> "M/d "
        else -> "MMM d "
    }
    val fallbackTime = if (use24Hour) "HH:mm" else "h:mm a"
    return skeletonFormat(dateSkeleton.orEmpty() + time, fallbackDate + fallbackTime, locale, compact = dateSkeleton == "Md")
        .withDecimalStyle(DecimalStyle.STANDARD)
        .withZone(zoneId)
}

/** Desktop-style age such as `38s ago`, `5m ago`, `2h 10m ago`, or `3d 4h ago`. */
internal fun formatRelativeAge(timestamp: Long, now: Long): String {
    if (timestamp <= 0) return ""
    val age = (now - timestamp).coerceAtLeast(0L)
    return when {
        age < 5_000 -> appText(R.string.format_just_now, "just now")
        age < 60_000 -> appText(R.string.format_seconds_ago, "%1\$ss ago", age / 1_000)
        else -> appText(R.string.format_duration_ago, "%1\$s ago", formatDuration(age))
    }
}

internal fun String.relativeAge(now: Long): String =
    runCatching { Instant.parse(this).toEpochMilli() }.getOrNull()?.let { formatRelativeAge(it, now) }.orEmpty()

/** A whole percentage, rounded half up like [quotaPercentLeft]. */
internal fun formatPercent(value: Double): String = "${Math.round(value)}%"

/** A part of a whole (0..1) as every view and widget shows it: rounded, and `<1%` rather than zero for a small part. */
internal fun formatShare(share: Double): String = if (share > 0 && share < 0.01) "<1%" else formatPercent(share * 100)

/** The language's own decimal mark, with the digits every other figure uses. */
internal fun formatLiveRate(value: Double, locale: Locale = AppLanguage.locale()): String =
    String.format(Locale.Builder().setLocale(locale).setUnicodeLocaleKeyword("nu", "latn").build(), "%.1f", value)

internal fun hubRuntimeLabel(health: io.github.theminionooo.tokenmonitor.domain.HubHealth): String {
    if (health.runtime != "node-hub") {
        return health.runtime.ifBlank { appText(R.string.ui_not_reported_98e85, "Not reported") }
    }
    return when (health.deployment) {
        "app" -> appText(R.string.ui_hub_built_in, "Built-in Hub")
        "standalone" -> appText(R.string.ui_hub_standalone, "Standalone Hub")
        else -> appText(R.string.ui_hub_node_generic, "Node Hub")
    }
}

internal fun formatHubBuild(value: String): String {
    if (value.isBlank()) return appText(R.string.format_not_reported, "Not reported")
    val normalized = value.removePrefix("sha256:")
    return if (normalized.length > 14) "${normalized.take(14)}…" else normalized
}

internal fun formatCapturedAt(timestamp: Long): String = if (timestamp <= 0) appText(R.string.format_unknown_time, "an unknown time") else runCatching {
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(dateTimeFormat)
}.getOrDefault(appText(R.string.format_recently, "recently"))

internal fun String.shortTime(): String = runCatching {
    Instant.parse(this).atZone(ZoneId.systemDefault()).format(dateTimeFormat)
}.getOrDefault("")

internal fun String.shortClockTime(): String = runCatching {
    Instant.parse(this).atZone(ZoneId.systemDefault()).format(clockFormat)
}.getOrDefault("")

internal fun shortDate(value: String): String = runCatching {
    LocalDate.parse(value.take(10)).format(shortDateFormat)
}.getOrDefault(value.take(5))

/** The desktop renderer's tool labels, keyed by the Hub's client id. */
private val toolLabels = mapOf(
    "mistral" to "Mistral Vibe", "prime-agent" to "Prime Agent", "jcode" to "Jcode",
    "claude" to "Claude", "codex" to "Codex", "hermes" to "Hermes Agent", "gemini" to "Gemini CLI", "cursor" to "Cursor",
    "opencode" to "OpenCode", "opencodereview" to "OpenCodeReview", "junie" to "Junie", "openclaw" to "OpenClaw", "antigravity" to "Antigravity", "cline" to "Cline", "kimi" to "Kimi",
    "amp" to "Amp", "droid" to "Factory Droid", "qwen" to "Qwen", "grok" to "Grok Build", "copilot" to "GitHub Copilot",
    "pi" to "Pi", "omp" to "Oh My Pi", "senpi" to "OmO Native", "zed" to "Zed", "kilo" to "Kilo", "kilocode" to "Kilo Code", "commandcode" to "Command Code",
    "mimo" to "Xiaomi MiMo", "micode" to "Xiaomi MiMo", "zcode" to "ZCode", "kiro" to "Kiro", "codebuddy" to "CodeBuddy",
    "workbuddy" to "WorkBuddy", "proma" to "Proma", "catpaw" to "CatPaw", "qoder" to "Qoder",
    "qodercn" to "Qoder CN", "reasonix" to "Reasonix", "dsh" to "DeepSeek Harness",
    "cherrystudio" to "Cherry Studio", "lmstudio" to "LM Studio", "unsloth" to "Unsloth", "devin" to "Devin", "openrouter" to "OpenRouter",
    "deepseek" to "DeepSeek", "ollama" to "Ollama", "thirdparty" to "Third-party",
    "factory" to "Factory", "nvidia" to "NVIDIA", "stepfun" to "StepFun", "muse" to "Muse Code", "fx" to "fx",
    "mcode" to "MiniMax Code", "goose" to "Goose",
    "manus" to "Manus",
    "raven" to "Raven", "augment" to "Augment Code",
)

/**
 * Tool ids get the desktop's label, model ids stay exactly as the Hub reports them
 * (the desktop prints `gpt-5.6-sol`, not `Gpt-5.6-sol`), and anything else is title-cased.
 */
internal fun String.knownToolLabel(): String? = trim().lowercase(Locale.US).let { key ->
    if (key == "thirdparty") appText(R.string.ui_r2_third_party, "Third-party") else toolLabels[key]
}

internal fun String.displayName(): String {
    knownToolLabel()?.let { return it }
    if (any { it.isDigit() } || contains('/')) return trim()
    return providerName()
}

/** The desktop's period words for a limit window kind, used when two windows share a name. */
internal fun windowPeriodLabel(kind: String): String = when (kind.trim().lowercase(Locale.US)) {
    "session" -> localizedWindowLabel("5-hour")
    "daily" -> localizedWindowLabel("Daily")
    "weekly" -> localizedWindowLabel("Weekly")
    "monthly" -> localizedWindowLabel("Monthly")
    "billing" -> localizedWindowLabel("Billing")
    else -> localizedWindowLabel(kind.providerName())
}

/** Window names the Hub reports in English, keyed in lower case; anything not listed stays exactly as sent. */
private val windowLabelKeys: Map<String, Pair<Int, String>> = listOf(
    R.string.ui_r2_window_weekly to "Weekly", R.string.ui_session_f7f19 to "Session",
    R.string.ui_r2_window_daily to "Daily", R.string.ui_monthly_d31ed to "Monthly",
    R.string.ui_r2_window_5_hour to "5-hour", R.string.ui_r2_window_5h to "5h",
    R.string.ui_r2_window_credits to "Credits", R.string.ui_r2_window_balance to "Balance",
    R.string.ui_r2_window_included_usage to "Included usage", R.string.ui_r2_window_top_up to "Top-up",
    R.string.ui_r2_window_credit_balance to "Credit balance", R.string.ui_r2_window_additional_balance to "Additional balance",
    R.string.ui_r2_window_premium to "Premium", R.string.ui_r2_window_team_credits to "Team credits",
    R.string.ui_r2_window_monthly_credits_used to "Monthly credits used", R.string.ui_r2_window_key_limit to "Key limit",
    R.string.ui_r2_window_included_credits to "Included credits", R.string.ui_r2_window_credit to "Credit",
    R.string.ui_r2_window_prepaid_balance to "Prepaid balance", R.string.ui_r2_window_standard to "Standard",
    R.string.ui_r2_window_rolling to "Rolling", R.string.ui_r2_window_billing to "Billing",
    R.string.ui_r2_window_limit to "Limit",
).associate { (id, english) -> english.lowercase(Locale.US) to (id to english) }

/** Period words that may trail a brand in a compound window name, such as `Gemini weekly` or `Claude/GPT 5-hour`. */
private val trailingPeriodWords = setOf("weekly", "daily", "monthly", "5-hour", "5h", "session", "rolling")

/**
 * A known Hub window name in the app language, matched without regard to case. In English the name is
 * returned exactly as sent; unknown names, model names and brands always are.
 */
internal fun localizedWindowLabel(label: String): String {
    val trimmed = label.trim()
    windowLabelKeys[trimmed.lowercase(Locale.US)]?.let { (id, english) ->
        val translated = appText(id, english)
        return if (translated == english) label else translated
    }
    val split = trimmed.lastIndexOf(' ')
    if (split <= 0) return label
    val tail = trimmed.substring(split + 1).lowercase(Locale.US)
    if (tail !in trailingPeriodWords) return label
    val (id, english) = windowLabelKeys[tail] ?: return label
    val translated = appText(id, english)
    return if (translated == english) label else trimmed.substring(0, split + 1) + translated
}

/**
 * A window's row title. Codex reports separately metered quotas such as GPT-5.3-Codex-Spark
 * as two windows with the same label and different kinds, so when a label repeats within an
 * account the period is appended: `GPT-5.3-Codex-Spark · 5-hour` and `GPT-5.3-Codex-Spark · Weekly`.
 */
internal fun windowTitle(window: io.github.theminionooo.tokenmonitor.domain.LimitWindow, siblings: List<io.github.theminionooo.tokenmonitor.domain.LimitWindow>, provider: String = ""): String {
    if (window.isCodexTopUp(provider)) return appText(R.string.ui_codex_top_up_credits, "Top-up credits")
    if (provider == "cursor" && window.label.trim() == "Included usage") {
        when (window.kind) {
            "weekly" -> return localizedWindowLabel("Weekly")
            "billing" -> return localizedWindowLabel("Monthly")
        }
    }
    val base = window.label.ifBlank { window.kind.ifBlank { "Limit" } }.displayName()
    val shared = siblings.count { it !== window && it.label.ifBlank { it.kind.ifBlank { "Limit" } }.displayName() == base } > 0
    val title = localizedWindowLabel(base)
    return if (shared && window.kind.isNotBlank()) "$title · ${windowPeriodLabel(window.kind)}" else title
}

/** Plain title case for provider and platform names. */
internal fun String.providerName(): String = replace('_', ' ').split(' ').joinToString(" ") { part ->
    part.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
}

internal val Int.absoluteValue: Int get() = if (this == Int.MIN_VALUE) 0 else kotlin.math.abs(this)

/** Limit and subscription providers whose label differs from the tool of the same id. */
private val providerLabels = mapOf(
    "mistral" to "Mistral", "minimax-code" to "MiniMax Code", "minimax-api" to "MiniMax API",
    "opendesign" to "OpenDesign",
    "gemini" to "Gemini",
    "factory" to "Factory Droid",
    "grok" to "Grok",
    "mimo" to "Xiaomi MiMo",
    "zai" to "GLM",
    "zaiteam" to "GLM Team",
    "qoder" to "Qoder",
    "hark" to "Hark",
    "devin" to "Devin",
    "typesafe" to "TypeSafe",
    "volcengine" to "Volcengine",
    "trae" to "Trae CN",
    "alibaba" to "Alibaba Cloud",
    "vercel" to "Vercel",
    "thirdparty" to "Third-party APIs",
    "notion" to "Notion AI",
    "muse" to "Muse", "muse-code" to "Muse Code", "muse-web" to "Muse",
)

internal fun String.providerLabel(): String {
    val key = trim().lowercase(Locale.US)
    if (key == "thirdparty") return appText(R.string.ui_r2_third_party_apis, "Third-party APIs")
    return providerLabels[key] ?: displayName()
}

/** Display products separately while saved visibility choices retain the Hub's provider id. */
internal fun limitDisplayProvider(account: io.github.theminionooo.tokenmonitor.domain.LimitAccount): String =
    when (account.provider) {
        "qoder" -> if (account.region == "cn") "qodercn" else "qoder"
        "muse" -> if (account.source == "web") "muse-web" else "muse-code"
        "minimax" -> when (account.source) {
            "oauth" -> "minimax-code"
            "api" -> "minimax-api"
            else -> account.provider
        }
        else -> account.provider
    }

/**
 * Lazy list keys must be unique, but Hub ids can repeat (two devices each reporting the same signed-out provider).
 * The first occurrence keeps its plain key so saved expanded state stays attached to it; repeats get `#2`, `#3`, ….
 */
internal fun <T> uniqueKeys(items: List<T>, key: (T) -> String): List<String> {
    val used = HashSet<String>()
    val repeats = HashMap<String, Int>()
    return items.map { item ->
        val base = key(item)
        var candidate = base
        while (!used.add(candidate)) {
            val occurrence = (repeats[base] ?: 1) + 1
            repeats[base] = occurrence
            candidate = "$base#$occurrence"
        }
        candidate
    }
}

/** Muse web state follows its product across devices; CLI observations stay device-local. */
internal fun limitAccountIdentity(account: io.github.theminionooo.tokenmonitor.domain.LimitAccount): String =
    account.provider + ":" + account.productLabel + ":" + account.accountKey.ifBlank {
        listOf(account.accountName, account.accountEmail, account.productLabel).joinToString(":")
    } + if (account.provider == "muse") {
        if (account.source == "web") ":source:web" else ":device:${account.sourceDeviceId}"
    } else if (account.provider in setOf("alibaba", "qoder") && account.region.isNotBlank()) {
        ":region:${account.region}"
    } else ""
