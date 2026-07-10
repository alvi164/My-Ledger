package com.example.myledger.core.util

import java.util.Currency
import kotlin.math.roundToLong

object CurrencyConverter {
    const val USD = "USD"
    const val BDT = "BDT"
    val supportedCurrencies: List<String> = Currency.getAvailableCurrencies()
        .map { it.currencyCode }
        .distinct()
        .sorted()

    val currencyOptions: List<Pair<String, String>> = supportedCurrencies.map { code ->
        val label = runCatching { "$code - ${Currency.getInstance(code).displayName}" }.getOrDefault(code)
        code to label
    }

    val defaultUsdRates: Map<String, Double> = mapOf(
        USD to 1.0,
        BDT to 120.0,
    )

    fun normalize(code: String): String =
        code.trim().uppercase().take(3).ifBlank { USD }

    fun convertMinor(
        amountMinor: Long,
        fromCurrency: String,
        toCurrency: String,
        usdRates: Map<String, Double>,
    ): Long {
        val from = normalize(fromCurrency)
        val to = normalize(toCurrency)
        if (from == to) return amountMinor
        val rates = defaultUsdRates + usdRates.mapKeys { normalize(it.key) }.filterValues { it > 0.0 }
        val fromRate = rates[from] ?: return amountMinor
        val toRate = rates[to] ?: return amountMinor
        return (amountMinor.toDouble() / fromRate * toRate).roundToLong()
    }

    fun usdRateFor(currency: String, usdRates: Map<String, Double>): Double? {
        val code = normalize(currency)
        return (defaultUsdRates + usdRates.mapKeys { normalize(it.key) })[code]?.takeIf { it > 0.0 }
    }
}
