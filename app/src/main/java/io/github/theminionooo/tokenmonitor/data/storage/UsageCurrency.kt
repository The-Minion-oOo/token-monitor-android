package io.github.theminionooo.tokenmonitor.data.storage

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

internal data class UsageCurrency(val code: String = "USD", val rate: Double = 1.0)
internal val usageCurrencies = listOf(
    "USD", "AUD", "BRL", "CAD", "CHF", "CNY", "EUR", "GBP", "HKD", "INR", "JPY", "KRW", "SGD", "TRY", "TWD",
)
/** The desktop's built-in rates. They stand in where no newer rate was fetched, as they do there. */
private val approximateRates = mapOf("USD" to 1.0, "AUD" to 1.44, "BRL" to 5.51, "CAD" to 1.41, "CHF" to 0.82, "CNY" to 6.8, "EUR" to 0.89, "GBP" to 0.74, "HKD" to 7.8,
    "INR" to 93.62, "JPY" to 158.0, "KRW" to 1380.0, "SGD" to 1.28, "TRY" to 51.03, "TWD" to 31.5)

/** Rates for adding up payments in different currencies. A manual rate applies to the chosen display currency only. */
internal fun paymentRates(options: DisplayOptions): Map<String, Double> = approximateRates + options.exchangeRates +
    if (options.manualCurrencyRate) options.manualRates.filterKeys { it == options.currencyCode } else emptyMap()

internal fun shouldRefreshRates(options: DisplayOptions, now: Long): Boolean {
    if (options.currencyCode == "USD" || options.manualCurrencyRate) return false
    // A successful table saved before an upgrade can lack a newly supported currency.
    if (options.exchangeRateFetchedAt >= options.exchangeRateAttemptedAt &&
        options.currencyCode !in options.exchangeRates) return true
    val last = maxOf(options.exchangeRateFetchedAt, options.exchangeRateAttemptedAt)
    return last <= 0 || now < last || now - last >= 86_400_000
}
internal fun usageCurrency(options: DisplayOptions): UsageCurrency {
    if (options.currencyCode == "USD" || options.currencyCode !in usageCurrencies) return UsageCurrency()
    val rate = (if (options.manualCurrencyRate) options.manualRates else options.exchangeRates)[options.currencyCode]
    return rate?.takeIf { it.isFinite() && it > 0 }?.let { UsageCurrency(options.currencyCode, it) } ?: UsageCurrency()
}
internal fun encodeRates(values: Map<String, Double>) = JsonObject(values.filter { it.key in usageCurrencies && it.value.isFinite() && it.value > 0 }.mapValues { JsonPrimitive(it.value) }).toString()
internal fun decodeRates(raw: String?): Map<String, Double> = runCatching {
    (Json.parseToJsonElement(raw.orEmpty()) as? JsonObject)?.mapNotNull { (code, value) ->
        (value as? JsonPrimitive)?.doubleOrNull?.takeIf { code in usageCurrencies && it.isFinite() && it > 0 }?.let { code to it }
    }?.toMap().orEmpty()
}.getOrDefault(emptyMap())
