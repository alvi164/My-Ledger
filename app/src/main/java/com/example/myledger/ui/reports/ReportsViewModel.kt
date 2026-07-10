package com.example.myledger.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.core.util.CurrencyConverter
import com.example.myledger.core.util.TimeUtils
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.repository.LedgerRepository
import com.example.myledger.domain.calculation.AccountBalance
import com.example.myledger.domain.calculation.FinanceCalculator
import com.example.myledger.domain.calculation.LiabilityBalance
import com.example.myledger.domain.model.TransactionType
import com.example.myledger.ui.dashboard.toLedgerTransaction
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class ReportRange {
    TODAY,
    THIS_WEEK,
    THIS_MONTH,
    LAST_MONTH,
    THIS_YEAR,
    CUSTOM,
}

data class ReportsUiState(
    val range: ReportRange = ReportRange.THIS_MONTH,
    val currency: String = "USD",
    val incomeMinor: Long = 0,
    val expenseMinor: Long = 0,
    val savingsRate: Double = 0.0,
    val netWorthMinor: Long = 0,
    val incomeByCategory: List<Pair<String, Long>> = emptyList(),
    val spendingByCategory: List<Pair<String, Long>> = emptyList(),
    val dailySpendingTrend: List<Long> = emptyList(),
    val incomeExpenseBars: List<Pair<String, Long>> = emptyList(),
    val assetAllocation: List<Pair<String, Long>> = emptyList(),
    val monthlySavingsRate: List<Pair<String, Long>> = emptyList(),
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    ledgerRepository: LedgerRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val range = MutableStateFlow(ReportRange.THIS_MONTH)
    private val customRange = MutableStateFlow(TimeUtils.startOfMonth() to TimeUtils.endOfMonthExclusive())
    private val reportSelection = combine(range, customRange) { activeRange, activeCustomRange ->
        activeRange to activeCustomRange
    }
    private val loanReportSelection = combine(ledgerRepository.loans, reportSelection) { loans, selection ->
        loans to selection
    }

    val uiState = combine(
        ledgerRepository.transactions,
        ledgerRepository.accounts,
        ledgerRepository.liabilities,
        settingsRepository.preferencesFlow,
        loanReportSelection,
    ) { transactions, accounts, liabilities, preferences, loanSelection ->
        val (loans, selection) = loanSelection
        val (activeRange, activeCustomRange) = selection
        val mainCurrency = preferences.defaultCurrency
        val rates = preferences.currencyRates
        val records = transactions.map { it.toLedgerTransaction() }
        val convertedRecords = records.map {
            it.copy(
                amountMinor = CurrencyConverter.convertMinor(it.amountMinor, it.currency, mainCurrency, rates),
                currency = mainCurrency,
            )
        }
        val (start, end) = rangeBounds(activeRange, preferences.firstDayOfWeek, activeCustomRange)
        val filtered = FinanceCalculator.filterByDateRange(convertedRecords, start, end)
        val income = FinanceCalculator.totalIncome(filtered)
        val expense = FinanceCalculator.totalExpense(filtered)
        val accountBalances = accounts.map { account ->
            val delta = transactions.filter { it.accountId == account.id }.sumOf {
                val convertedAmount = CurrencyConverter.convertMinor(it.amountMinor, it.currency, account.currency, rates)
                if (it.type == TransactionType.INCOME.name) convertedAmount else -convertedAmount
            }
            val currentInAccountCurrency = account.manualBalanceMinor ?: (account.openingBalanceMinor + delta)
            AccountBalance(account.id, CurrencyConverter.convertMinor(currentInAccountCurrency, account.currency, mainCurrency, rates))
        }
        val outstandingLoansTotal = loans.filterNot { it.isReturned }.sumOf {
            CurrencyConverter.convertMinor(it.amountMinor, it.currency, mainCurrency, rates)
        }
        val assetTotal = FinanceCalculator.assetTotal(accountBalances) + outstandingLoansTotal
        val liabilityTotal = FinanceCalculator.liabilityTotal(
            liabilities.map { LiabilityBalance(it.id, CurrencyConverter.convertMinor(it.remainingAmountMinor, it.currency, mainCurrency, rates)) },
        )
        ReportsUiState(
            range = activeRange,
            currency = mainCurrency,
            incomeMinor = income,
            expenseMinor = expense,
            savingsRate = FinanceCalculator.savingsRate(income, expense),
            netWorthMinor = FinanceCalculator.netWorth(assetTotal, liabilityTotal),
            incomeByCategory = FinanceCalculator.categoryTotals(filtered, TransactionType.INCOME).toList().sortedByDescending { it.second },
            spendingByCategory = FinanceCalculator.categoryTotals(filtered, TransactionType.EXPENSE).toList().sortedByDescending { it.second },
            dailySpendingTrend = dailyTrend(filtered, start, end),
            incomeExpenseBars = listOf("Income" to income, "Expense" to expense),
            assetAllocation = accounts.mapIndexed { index, account ->
                val balance = accountBalances[index].currentBalanceMinor.coerceAtLeast(0L)
                account.name to balance
            }.filter { it.second > 0L } + listOf("Money lent" to outstandingLoansTotal).filter { it.second > 0L },
            monthlySavingsRate = monthlySavings(convertedRecords),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState())

    fun setRange(reportRange: ReportRange) {
        range.value = reportRange
    }

    fun setCustomRange(startInclusive: Long, endExclusive: Long) {
        customRange.value = startInclusive to endExclusive
        range.value = ReportRange.CUSTOM
    }

    private fun rangeBounds(
        range: ReportRange,
        firstDayOfWeek: java.time.DayOfWeek,
        customRange: Pair<Long, Long>,
    ): Pair<Long, Long> =
        when (range) {
            ReportRange.TODAY -> TimeUtils.startOfDay() to TimeUtils.endOfDayExclusive()
            ReportRange.THIS_WEEK -> {
                val start = TimeUtils.startOfWeek(firstDayOfWeek = firstDayOfWeek)
                val end = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).plusWeeks(1).toInstant().toEpochMilli()
                start to end
            }
            ReportRange.THIS_MONTH -> TimeUtils.startOfMonth() to TimeUtils.endOfMonthExclusive()
            ReportRange.LAST_MONTH -> TimeUtils.startOfLastMonth() to TimeUtils.startOfMonth()
            ReportRange.THIS_YEAR -> TimeUtils.startOfYear() to Long.MAX_VALUE
            ReportRange.CUSTOM -> customRange
        }

    private fun dailyTrend(records: List<com.example.myledger.domain.calculation.LedgerTransaction>, start: Long, end: Long): List<Long> {
        val zone = ZoneId.systemDefault()
        val startDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val endDate = if (end == Long.MAX_VALUE) Instant.ofEpochMilli(TimeUtils.now()).atZone(zone).toLocalDate().plusDays(1) else Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        return generateSequence(startDate) { it.plusDays(1) }
            .takeWhile { it.isBefore(endDate) }
            .take(31)
            .map { day ->
                val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
                val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                FinanceCalculator.totalExpense(FinanceCalculator.filterByDateRange(records, dayStart, dayEnd))
            }
            .toList()
    }

    private fun monthlySavings(records: List<com.example.myledger.domain.calculation.LedgerTransaction>): List<Pair<String, Long>> =
        FinanceCalculator.monthlyTotals(records)
            .entries
            .toList()
            .takeLast(6)
            .map { (month, totals) ->
                month.shortLabel() to FinanceCalculator.savingsRate(totals.incomeMinor, totals.expenseMinor).toLong().coerceAtLeast(0L)
            }

    private fun YearMonth.shortLabel(): String = "${month.name.take(3)} $year"
}
