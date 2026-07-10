package com.example.myledger.domain.calculation

import com.example.myledger.domain.model.TransactionType
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceCalculatorTest {
    private val zone = ZoneId.of("UTC")

    @Test
    fun incomeExpenseAndBalanceTotalsAreCalculated() {
        val transactions = listOf(
            tx(TransactionType.INCOME, 100_00),
            tx(TransactionType.INCOME, 25_50),
            tx(TransactionType.EXPENSE, 40_25),
        )

        assertEquals(125_50, FinanceCalculator.totalIncome(transactions))
        assertEquals(40_25, FinanceCalculator.totalExpense(transactions))
        assertEquals(85_25, FinanceCalculator.balance(transactions))
    }

    @Test
    fun netWorthSubtractsLiabilitiesFromAssets() {
        val assets = listOf(
            AccountBalance(id = 1, openingBalanceMinor = 100_00, transactionDeltaMinor = 20_00),
            AccountBalance(id = 2, openingBalanceMinor = 0, manualBalanceMinor = 350_00),
        )
        val liabilities = listOf(LiabilityBalance(id = 1, remainingAmountMinor = 75_00))

        val assetTotal = FinanceCalculator.assetTotal(assets)
        val liabilityTotal = FinanceCalculator.liabilityTotal(liabilities)

        assertEquals(470_00, assetTotal)
        assertEquals(75_00, liabilityTotal)
        assertEquals(395_00, FinanceCalculator.netWorth(assetTotal, liabilityTotal))
    }

    @Test
    fun savingsRateHandlesIncomeAndZeroIncome() {
        assertEquals(35, FinanceCalculator.savingsRate(100_00, 65_00).roundToInt())
        assertEquals(0, FinanceCalculator.savingsRate(0, 65_00).roundToInt())
    }

    @Test
    fun budgetProgressDetectsThresholdAndOverBudget() {
        val near = FinanceCalculator.budgetProgress(85_00, 100_00, 80)
        assertTrue(near.isNearLimit)
        assertFalse(near.isOverBudget)
        assertEquals(15_00, near.remainingMinor)

        val over = FinanceCalculator.budgetProgress(120_00, 100_00, 80)
        assertTrue(over.isOverBudget)
        assertEquals(-20_00, over.remainingMinor)
    }

    @Test
    fun dateRangeFilteringUsesInclusiveStartExclusiveEnd() {
        val jan1 = LocalDate.of(2026, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val jan2 = LocalDate.of(2026, 1, 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val jan3 = LocalDate.of(2026, 1, 3).atStartOfDay(zone).toInstant().toEpochMilli()
        val transactions = listOf(
            tx(TransactionType.EXPENSE, 10_00, jan1),
            tx(TransactionType.EXPENSE, 20_00, jan2),
            tx(TransactionType.EXPENSE, 30_00, jan3),
        )

        val result = FinanceCalculator.filterByDateRange(transactions, jan2, jan3)

        assertEquals(listOf(20_00L), result.map { it.amountMinor })
    }

    private fun tx(
        type: TransactionType,
        amountMinor: Long,
        dateTime: Long = 0L,
    ) = LedgerTransaction(
        type = type,
        amountMinor = amountMinor,
        categoryName = if (type == TransactionType.INCOME) "Salary" else "Food",
        dateTime = dateTime,
    )
}
