package com.example.myledger.domain.calculation

import com.example.myledger.domain.model.TransactionType
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class LedgerTransaction(
    val id: Long = 0,
    val type: TransactionType,
    val amountMinor: Long,
    val currency: String = "USD",
    val categoryName: String,
    val accountId: Long? = null,
    val dateTime: Long,
    val tags: List<String> = emptyList(),
)

data class AccountBalance(
    val id: Long,
    val openingBalanceMinor: Long,
    val manualBalanceMinor: Long? = null,
    val transactionDeltaMinor: Long = 0,
) {
    val currentBalanceMinor: Long
        get() = manualBalanceMinor ?: (openingBalanceMinor + transactionDeltaMinor)
}

data class LiabilityBalance(
    val id: Long,
    val remainingAmountMinor: Long,
)

data class MonthlyTotals(
    val incomeMinor: Long,
    val expenseMinor: Long,
) {
    val balanceMinor: Long = incomeMinor - expenseMinor
}

data class BudgetProgress(
    val usedMinor: Long,
    val budgetMinor: Long,
    val remainingMinor: Long,
    val usedPercent: Double,
    val isNearLimit: Boolean,
    val isOverBudget: Boolean,
)

object FinanceCalculator {
    fun totalIncome(transactions: List<LedgerTransaction>): Long =
        transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }

    fun totalExpense(transactions: List<LedgerTransaction>): Long =
        transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }

    fun balance(transactions: List<LedgerTransaction>): Long =
        totalIncome(transactions) - totalExpense(transactions)

    fun assetTotal(accounts: List<AccountBalance>): Long =
        accounts.sumOf { it.currentBalanceMinor }

    fun liabilityTotal(liabilities: List<LiabilityBalance>): Long =
        liabilities.sumOf { it.remainingAmountMinor }

    fun netWorth(assetTotalMinor: Long, liabilityTotalMinor: Long): Long =
        assetTotalMinor - liabilityTotalMinor

    fun savingsRate(incomeMinor: Long, expenseMinor: Long): Double =
        if (incomeMinor <= 0L) 0.0 else ((incomeMinor - expenseMinor).toDouble() / incomeMinor) * 100.0

    fun categoryTotals(
        transactions: List<LedgerTransaction>,
        type: TransactionType? = null,
    ): Map<String, Long> =
        transactions
            .asSequence()
            .filter { type == null || it.type == type }
            .groupBy { it.categoryName.ifBlank { "Uncategorized" } }
            .mapValues { (_, rows) -> rows.sumOf { it.amountMinor } }

    fun monthlyTotals(
        transactions: List<LedgerTransaction>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Map<YearMonth, MonthlyTotals> =
        transactions
            .groupBy { YearMonth.from(Instant.ofEpochMilli(it.dateTime).atZone(zoneId)) }
            .mapValues { (_, rows) ->
                MonthlyTotals(
                    incomeMinor = totalIncome(rows),
                    expenseMinor = totalExpense(rows),
                )
            }
            .toSortedMap()

    fun budgetProgress(
        usedMinor: Long,
        budgetMinor: Long,
        alertThresholdPercent: Int,
    ): BudgetProgress {
        val usedPercent = if (budgetMinor <= 0L) 0.0 else usedMinor.toDouble() / budgetMinor * 100.0
        return BudgetProgress(
            usedMinor = usedMinor,
            budgetMinor = budgetMinor,
            remainingMinor = budgetMinor - usedMinor,
            usedPercent = usedPercent,
            isNearLimit = usedPercent >= alertThresholdPercent,
            isOverBudget = usedMinor > budgetMinor,
        )
    }

    fun filterByDateRange(
        transactions: List<LedgerTransaction>,
        startInclusive: Long,
        endExclusive: Long,
    ): List<LedgerTransaction> =
        transactions.filter { it.dateTime >= startInclusive && it.dateTime < endExclusive }
}
