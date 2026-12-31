package com.example.myledger.core.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object MoneyFormatter {
    fun parseAmountMinor(input: String): Long {
        val normalized = input.trim().replace(",", "")
        if (normalized.isBlank()) return 0L
        return normalized
            .toBigDecimalOrNull()
            ?.multiply(BigDecimal(100))
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.longValueExact()
            ?: 0L
    }

    fun format(amountMinor: Long, currencyCode: String, locale: Locale): String {
        val amount = BigDecimal(amountMinor).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        return runCatching {
            NumberFormat.getCurrencyInstance(locale).apply {
                currency = Currency.getInstance(currencyCode)
            }.format(amount)
        }.getOrElse {
            "$currencyCode ${amount.setScale(2, RoundingMode.HALF_UP)}"
        }
    }
}
