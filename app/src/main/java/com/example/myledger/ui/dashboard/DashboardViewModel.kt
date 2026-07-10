package com.example.myledger.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.core.util.CurrencyConverter
import com.example.myledger.core.util.TimeUtils
import com.example.myledger.data.local.entity.TransactionEntity
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.repository.LedgerRepository
import com.example.myledger.domain.calculation.AccountBalance
import com.example.myledger.domain.calculation.FinanceCalculator
import com.example.myledger.domain.calculation.LedgerTransaction
import com.example.myledger.domain.calculation.LiabilityBalance
import com.example.myledger.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DashboardTransactionUi(
    val id: Long,
    val title: String,
    val subtitle: String,
    val amountMinor: Long,
    val currency: String,
    val type: TransactionType,
)

data class DashboardUiState(
    val currency: String = "USD",
    val todayIncomeMinor: Long = 0,
    val todayExpenseMinor: Long = 0,
    val monthIncomeMinor: Long = 0,
    val monthExpenseMinor: Long = 0,
    val currentBalanceMinor: Long = 0,
    val totalAssetsMinor: Long = 0,
    val totalLiabilitiesMinor: Long = 0,
    val netWorthMinor: Long = 0,
    val savingsRate: Double = 0.0,
    val recentTransactions: List<DashboardTransactionUi> = emptyList(),
    val dailySpendingTrend: List<Long> = emptyList(),
    val categorySpending: List<Pair<String, Long>> = emptyList(),
    val hasAnyData: Boolean = false,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    ledgerRepository: LedgerRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    val uiState = combine(
        ledgerRepository.transactions,
        ledgerRepository.accounts,
        ledgerRepository.liabilities,
        ledgerRepository.loans,
        settingsRepository.preferencesFlow,
    ) { transactions, accounts, liabilities, loans, preferences ->
        val mainCurrency = preferences.defaultCurrency
        val rates = preferences.currencyRates
        val records = transactions.map { it.toLedgerTransaction() }
        val convertedRecords = records.map {
            it.copy(
                amountMinor = CurrencyConverter.convertMinor(it.amountMinor, it.currency, mainCurrency, rates),
                currency = mainCurrency,
            )
        }
        val today = FinanceCalculator.filterByDateRange(convertedRecords, TimeUtils.startOfDay(), TimeUtils.endOfDayExclusive())
        val month = FinanceCalculator.filterByDateRange(convertedRecords, TimeUtils.startOfMonth(), TimeUtils.endOfMonthExclusive())
        val accountBalances = accounts.map { account ->
            val transactionDelta = transactions.filter { it.accountId == account.id }.sumOf {
                val convertedAmount = CurrencyConverter.convertMinor(it.amountMinor, it.currency, account.currency, rates)
                if (it.type == TransactionType.INCOME.name) convertedAmount else -convertedAmount
            }
            val currentInAccountCurrency = account.manualBalanceMinor ?: (account.openingBalanceMinor + transactionDelta)
            AccountBalance(
                id = account.id,
                openingBalanceMinor = CurrencyConverter.convertMinor(currentInAccountCurrency, account.currency, mainCurrency, rates),
            )
        }
        val outstandingLoansTotal = loans.filterNot { it.isReturned }.sumOf {
            CurrencyConverter.convertMinor(it.amountMinor, it.currency, mainCurrency, rates)
        }
        val assetTotal = FinanceCalculator.assetTotal(accountBalances) + outstandingLoansTotal
        val liabilityTotal = FinanceCalculator.liabilityTotal(
            liabilities.map {
                LiabilityBalance(it.id, CurrencyConverter.convertMinor(it.remainingAmountMinor, it.currency, mainCurrency, rates))
            },
        )
        val categorySpending = FinanceCalculator.categoryTotals(month, TransactionType.EXPENSE)
            .toList()
            .sortedByDescending { it.second }
            .take(6)
        DashboardUiState(
            currency = mainCurrency,
            todayIncomeMinor = FinanceCalculator.totalIncome(today),
            todayExpenseMinor = FinanceCalculator.totalExpense(today),
            monthIncomeMinor = FinanceCalculator.totalIncome(month),
            monthExpenseMinor = FinanceCalculator.totalExpense(month),
            currentBalanceMinor = FinanceCalculator.balance(convertedRecords),
            totalAssetsMinor = assetTotal,
            totalLiabilitiesMinor = liabilityTotal,
            netWorthMinor = FinanceCalculator.netWorth(assetTotal, liabilityTotal),
            savingsRate = FinanceCalculator.savingsRate(FinanceCalculator.totalIncome(month), FinanceCalculator.totalExpense(month)),
            recentTransactions = transactions.take(5).map { it.toDashboardUi(mainCurrency, rates) },
            dailySpendingTrend = dailySpendingTrend(convertedRecords),
            categorySpending = categorySpending,
            hasAnyData = transactions.isNotEmpty() || accounts.any { it.openingBalanceMinor != 0L || it.manualBalanceMinor != null } || liabilities.isNotEmpty() || loans.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    private fun dailySpendingTrend(transactions: List<LedgerTransaction>): List<Long> {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(TimeUtils.now()).atZone(zone).toLocalDate()
        return (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            FinanceCalculator.totalExpense(FinanceCalculator.filterByDateRange(transactions, start, end))
        }
    }
}

fun TransactionEntity.toLedgerTransaction(): LedgerTransaction =
    LedgerTransaction(
        id = id,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
        amountMinor = amountMinor,
        currency = currency,
        categoryName = categoryNameSnapshot,
        accountId = accountId,
        dateTime = dateTime,
        tags = com.example.myledger.core.util.TagUtils.fromCsv(tags),
    )

fun TransactionEntity.toDashboardUi(
    displayCurrency: String = currency,
    currencyRates: Map<String, Double> = emptyMap(),
): DashboardTransactionUi =
    DashboardTransactionUi(
        id = id,
        title = categoryNameSnapshot.ifBlank { if (type == TransactionType.INCOME.name) "Income" else "Expense" },
        subtitle = listOf(accountNameSnapshot, TimeUtils.formatDate(dateTime)).filter { it.isNotBlank() }.joinToString(" - "),
        amountMinor = CurrencyConverter.convertMinor(amountMinor, currency, displayCurrency, currencyRates),
        currency = displayCurrency,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    )
