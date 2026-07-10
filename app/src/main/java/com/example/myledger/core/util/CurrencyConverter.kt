package com.example.myledger.core.util

import kotlin.math.roundToLong

object CurrencyConverter {
    const val USD = "USD"
    const val BDT = "BDT"
    val supportedCurrencies = listOf(BDT, USD)

    fun normalize(code: String): String =
        code.trim().uppercase().take(3).ifBlank { USD }

    fun convertMinor(
        amountMinor: Long,
        fromCurrency: String,
        toCurrency: String,
        usdToBdtRate: Double,
    ): Long {
        val from = normalize(fromCurrency)
        val to = normalize(toCurrency)
        if (from == to) return amountMinor
        val safeRate = usdToBdtRate.takeIf { it > 0.0 } ?: 120.0
        val converted = when {
            from == USD && to == BDT -> amountMinor * safeRate
            from == BDT && to == USD -> amountMinor / safeRate
            else -> amountMinor.toDouble()
        }
        return converted.roundToLong()
    }
}
