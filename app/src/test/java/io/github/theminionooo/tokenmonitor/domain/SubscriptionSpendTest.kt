package io.github.theminionooo.tokenmonitor.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubscriptionSpendTest {
    private val today = LocalDate.of(2026, 12, 27)
    private fun plan(provider: String, minor: Long, start: String, interval: String = "month", count: Int = 1, end: String = "", autoRenew: Boolean = true, currency: String = "USD",
        periods: List<SubscriptionPeriod> = emptyList(), override: String = "") =
        Subscription(provider + start, provider, "Plan", minor, currency, start, interval, autoRenew, intervalCount = count, endDate = end, periods = periods, nextRenewalOverride = override)
    private fun spend(scope: SpendScope, vararg records: Subscription, rates: Map<String, Double> = emptyMap(), month: Map<String, Double> = emptyMap(),
        monthly: List<HistoryPoint> = emptyList(), daily: List<HistoryPoint> = emptyList()) = subscriptionSpend(records.toList(), scope, today, rates, month, monthly, daily)
    private fun point(label: String, cost: Double, client: String = "claude") = HistoryPoint(label, 1, cost, perClient = mapOf(client to HistoryAttribution(1, cost)))

    @Test fun `a month counts running plans and spreads yearly ones`() {
        val ledger = plan("deepseek", 0, "").copy(kind = "topup", topUps = listOf(SubscriptionTopUp("a", "2026-12-03", 500), SubscriptionTopUp("b", "2026-11-03", 900)))
        val result = spend(SpendScope.Month, plan("claude", 2000, "2026-01-31"), plan("codex", 12000, "2026-03-01", "year"),
            plan("cursor", 2000, "2026-01-01", end = "2026-06-01"), plan("grok", 3000, "2027-01-01"), ledger)
        assertEquals(35.0, result.totalUsd, 1e-9)
        assertEquals(listOf("claude" to 20.0, "codex" to 10.0, "deepseek" to 5.0), result.services.map { it.provider to it.usd })
        assertEquals(2, result.active)
        assertEquals(1, result.ledgers)
        assertEquals(YearMonth.of(2026, 1), result.months.first().month)
        // In June the ended plan no longer covers anything.
        assertEquals(30.0, result.months.first { it.month == YearMonth.of(2026, 6) }.usd, 1e-9)
        assertEquals(50.0, result.months.first { it.month == YearMonth.of(2026, 5) }.usd, 1e-9)
    }

    @Test fun `payments follow the calendar and stop with the plan`() {
        // 31 January, 28 February, 31 March: three charges before 1 April.
        assertEquals(3, spend(SpendScope.All, plan("claude", 1000, "2026-01-31", end = "2026-04-01")).payments)
        // Not renewing pays once.
        assertEquals(1, spend(SpendScope.All, plan("claude", 1000, "2026-01-05", autoRenew = false)).payments)
        val old = plan("claude", 1000, "2025-11-10")
        assertEquals(14, spend(SpendScope.All, old).payments)
        val year = spend(SpendScope.Year, old)
        assertEquals(12, year.payments)
        assertEquals(120.0, year.totalUsd, 1e-9)
        assertEquals(LocalDate.of(2025, 11, 10), year.since)
    }

    @Test fun `a moved renewal anchors the payments after it`() {
        // Renews on the 1st, moved from 1 November to the 10th: Sep, Oct, 10 Nov, 10 Dec.
        assertEquals(4, spend(SpendScope.All, plan("claude", 1000, "2026-09-01", override = "2026-11-10")).payments)
    }

    @Test fun `an upgrade changes the price from its first day`() {
        val upgraded = plan("claude", 10000, "2026-01-01", periods = listOf(
            SubscriptionPeriod("Max", "2026-11-01", "", 10000, "USD", "month", 1), SubscriptionPeriod("Pro", "2026-01-01", "2026-11-01", 2000, "USD", "month", 1)))
        val result = spend(SpendScope.All, upgraded)
        assertEquals(10 * 20.0 + 2 * 100.0, result.totalUsd, 1e-9)
        assertEquals(100.0, spend(SpendScope.Month, upgraded).totalUsd, 1e-9)
    }

    @Test fun `other currencies need a rate`() {
        val yen = plan("claude", 300000, "2026-12-01", currency = "JPY")
        val without = spend(SpendScope.Month, yen)
        assertEquals(0.0, without.totalUsd, 0.0)
        assertEquals(setOf("JPY"), without.unconverted)
        assertEquals(20.0, spend(SpendScope.Month, yen, rates = mapOf("JPY" to 150.0)).totalUsd, 1e-9)
    }

    @Test fun `value compares payments with usage over the same time`() {
        val claude = plan("claude", 2000, "2026-11-15")
        // No tracked usage, so Cursor stays out of the ratio.
        val cursor = plan("cursor", 2000, "2026-11-15")
        assertEquals(3.0, spend(SpendScope.Month, claude, cursor, month = mapOf("claude" to 60.0)).value!!.multiple, 1e-9)
        assertNull(spend(SpendScope.Month, cursor).value)
        assertNull("A year's payments are never compared with one month", spend(SpendScope.Year, claude, month = mapOf("claude" to 60.0)).value)
        val all = spend(SpendScope.All, claude, month = mapOf("claude" to 60.0), monthly = listOf(point("2026-10", 500.0), point("2026-11", 50.0)),
            daily = listOf(point("2026-11-14", 10.0), point("2026-11-15", 40.0))).value!!
        assertEquals(40.0, all.paidUsd, 1e-9)
        assertEquals(100.0, all.usageUsd, 1e-9)
        assertNull("History starts after the first payment", spend(SpendScope.All, plan("claude", 2000, "2026-08-15"), month = mapOf("claude" to 60.0), monthly = listOf(point("2026-11", 50.0))).value)
        assertNull("A month without tools", spend(SpendScope.All, claude, month = mapOf("claude" to 60.0), monthly = listOf(HistoryPoint("2026-11", 1, 50.0))).value)
        assertEquals("zai", billingProvider("ZCode"))
    }
}
