package com.example.myledger.ui.dashboard

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
        settingsRepository.preferencesFlow,
    ) { transactions, accounts, liabilities, preferences ->
        val records = transactions.map { it.toLedgerTransaction() }
        val today = FinanceCalculator.filterByDateRange(records, TimeUtils.startOfDay(), TimeUtils.endOfDayExclusive())
        val month = FinanceCalculator.filterByDateRange(records, TimeUtils.startOfMonth(), TimeUtils.endOfMonthExclusive())
        val accountBalances = accounts.map { account ->
            AccountBalance(
                id = account.id,
                openingBalanceMinor = account.openingBalanceMinor,
                manualBalanceMinor = account.manualBalanceMinor,
                transactionDeltaMinor = records.filter { it.accountId == account.id }.sumOf {
                    if (it.type == TransactionType.INCOME) it.amountMinor else -it.amountMinor
                },
            )
        }
        val assetTotal = FinanceCalculator.assetTotal(accountBalances)
        val liabilityTotal = FinanceCalculator.liabilityTotal(liabilities.map { LiabilityBalance(it.id, it.remainingAmountMinor) })
        val categorySpending = FinanceCalculator.categoryTotals(month, TransactionType.EXPENSE)
            .toList()
            .sortedByDescending { it.second }
            .take(6)
        DashboardUiState(
            currency = preferences.defaultCurrency,
            todayIncomeMinor = FinanceCalculator.totalIncome(today),
            todayExpenseMinor = FinanceCalculator.totalExpense(today),
            monthIncomeMinor = FinanceCalculator.totalIncome(month),
            monthExpenseMinor = FinanceCalculator.totalExpense(month),
            currentBalanceMinor = FinanceCalculator.balance(records),
            totalAssetsMinor = assetTotal,
            totalLiabilitiesMinor = liabilityTotal,
            netWorthMinor = FinanceCalculator.netWorth(assetTotal, liabilityTotal),
            savingsRate = FinanceCalculator.savingsRate(FinanceCalculator.totalIncome(month), FinanceCalculator.totalExpense(month)),
            recentTransactions = transactions.take(5).map { it.toDashboardUi() },
            dailySpendingTrend = dailySpendingTrend(records),
            categorySpending = categorySpending,
            hasAnyData = transactions.isNotEmpty() || accounts.any { it.openingBalanceMinor != 0L || it.manualBalanceMinor != null } || liabilities.isNotEmpty(),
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
        categoryName = categoryNameSnapshot,
        accountId = accountId,
        dateTime = dateTime,
        tags = com.example.myledger.core.util.TagUtils.fromCsv(tags),
    )

fun TransactionEntity.toDashboardUi(): DashboardTransactionUi =
    DashboardTransactionUi(
        id = id,
        title = categoryNameSnapshot.ifBlank { if (type == TransactionType.INCOME.name) "Income" else "Expense" },
        subtitle = listOf(accountNameSnapshot, TimeUtils.formatDate(dateTime)).filter { it.isNotBlank() }.joinToString(" - "),
        amountMinor = amountMinor,
        currency = currency,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    )
