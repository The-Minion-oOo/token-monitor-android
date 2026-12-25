package io.github.theminionooo.tokenmonitor

import io.github.theminionooo.tokenmonitor.domain.HistoryAttribution
import io.github.theminionooo.tokenmonitor.domain.HistoryPoint
import io.github.theminionooo.tokenmonitor.domain.HubHistory
import io.github.theminionooo.tokenmonitor.domain.HubSnapshot
import io.github.theminionooo.tokenmonitor.domain.HubStats
import io.github.theminionooo.tokenmonitor.domain.Subscription
import io.github.theminionooo.tokenmonitor.domain.HubSubscriptions
import java.time.LocalDate
import kotlin.math.pow

/** A made-up year with days off, one very big day, a long streak and a new favorite tool and model in summer. */
internal object RecapFixture {
    val end: LocalDate = LocalDate.of(2026, 12, 20)

    private val days: List<HistoryPoint> = run {
        var seed = 77L
        fun random(): Double { seed = (seed * 1103515245 + 12345) and 0x7fffffff; return seed / 2147483648.0 }
        val start = LocalDate.of(2026, 1, 1)
        (0..start.until(end, java.time.temporal.ChronoUnit.DAYS)).mapNotNull { n ->
            val date = start.plusDays(n)
            val k = n / 354.0
            val streak = date in LocalDate.of(2026, 9, 7)..LocalDate.of(2026, 10, 8)
            val weekend = date.dayOfWeek.value > 5
            val chance = random()
            if (!streak && chance < if (weekend) .62 else .16) return@mapNotNull null
            var tokens = (18e6 + 60e6 * k) * (.35 + random().pow(2.0) * 2.2) * if (weekend) .55 else if (date.dayOfWeek.value == 2) 1.5 else 1.0
            if (date == LocalDate.of(2026, 8, 18)) tokens = 612e6
            val summer = date.monthValue >= 6
            fun split(vararg parts: Pair<String, Double>): Map<String, HistoryAttribution> {
                val sized = parts.map { (id, share) -> id to share * (.6 + random() * .8) }
                val sum = sized.sumOf { it.second }
                return sized.associate { (id, share) -> id to HistoryAttribution((tokens * share / sum).toLong(), tokens * share / sum * 1.1e-6) }
            }
            val tools = if (summer) split("codex" to .46, "claude" to .30, "gemini" to .12, "cursor" to .08, "opencode" to .03, "amp" to .01)
                else split("claude" to .55, "codex" to .16, "gemini" to .18, "cursor" to .11)
            val models = if (summer) split("gpt-5.5-codex" to .45, "claude-opus-5" to .32, "gemini-3-pro" to .13, "claude-sonnet-5" to .08, "kimi-k3" to .02)
                else split("claude-opus-5" to .5, "gpt-5.5-codex" to .16, "gemini-3-pro" to .2, "claude-sonnet-5" to .14)
            HistoryPoint(date.toString(), tools.values.sumOf { it.tokens }, tools.values.sumOf { it.costUsd }, activeTimeMs = (tokens / 24e6 * 3.6e6).toLong(), perClient = tools, perModel = models)
        }
    }

    val snapshot = HubSnapshot(
        stats = HubStats(),
        history = HubHistory(daily = days, dailyTotals = days.map { HistoryPoint(it.label, it.tokens, it.costUsd, activeTimeMs = it.activeTimeMs) }),
        subscriptions = HubSubscriptions(entries = listOf(
            Subscription("1", "claude", "Max", 10_000, "USD", "2026-01-01", "month", true),
            Subscription("2", "codex", "Plus", 2_000, "USD", "2026-05-20", "month", true),
        )),
    )
}
