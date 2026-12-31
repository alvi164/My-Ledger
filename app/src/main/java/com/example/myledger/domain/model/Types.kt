package com.example.myledger.domain.model

enum class TransactionType {
    INCOME,
    EXPENSE,
}

enum class CategoryType {
    INCOME,
    EXPENSE,
}

enum class AccountType {
    CASH,
    BANK,
    MOBILE_WALLET,
    SAVINGS,
    INVESTMENT,
    GOLD,
    PROPERTY,
    CRYPTO,
    OTHER,
}

enum class LiabilityType {
    LOAN,
    CREDIT_CARD,
    PERSONAL_DEBT,
    MORTGAGE,
    OTHER,
}

enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

fun Enum<*>.label(): String =
    name.lowercase(java.util.Locale.ROOT)
        .split("_")
        .joinToString(" ") { part -> part.replaceFirstChar { it.titlecase(java.util.Locale.ROOT) } }
