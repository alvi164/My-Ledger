package com.example.myledger.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.core.util.CurrencyConverter
import com.example.myledger.core.util.TimeUtils
import com.example.myledger.data.local.entity.CategoryEntity
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.repository.BudgetInput
import com.example.myledger.data.repository.LedgerRepository
import com.example.myledger.domain.calculation.BudgetProgress
import com.example.myledger.domain.calculation.FinanceCalculator
import com.example.myledger.domain.model.CategoryType
import com.example.myledger.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BudgetUi(
    val id: Long,
    val categoryId: Long,
    val categoryName: String,
    val amountMinor: Long,
    val progress: BudgetProgress,
    val thresholdPercent: Int,
)

data class BudgetsUiState(
    val month: YearMonth = TimeUtils.currentMonth(),
    val budgets: List<BudgetUi> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val defaultCurrency: String = "USD",
)

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val selectedMonth = MutableStateFlow(TimeUtils.currentMonth())

    val uiState = combine(
        ledgerRepository.budgets,
        ledgerRepository.transactions,
        ledgerRepository.categories,
        settingsRepository.preferencesFlow,
        selectedMonth,
    ) { budgets, transactions, categories, preferences, month ->
        val mainCurrency = preferences.defaultCurrency
        val rates = preferences.currencyRates
        val start = month.atDay(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val monthlyExpenses = transactions.filter {
            it.type == TransactionType.EXPENSE.name && it.dateTime >= start && it.dateTime < end
        }
        BudgetsUiState(
            month = month,
            budgets = budgets.filter { it.month == month.monthValue && it.year == month.year }.map { budget ->
                val spent = monthlyExpenses.filter { it.categoryId == budget.categoryId }.sumOf {
                    CurrencyConverter.convertMinor(it.amountMinor, it.currency, mainCurrency, rates)
                }
                BudgetUi(
                    id = budget.id,
                    categoryId = budget.categoryId,
                    categoryName = budget.categoryNameSnapshot,
                    amountMinor = budget.amountMinor,
                    progress = FinanceCalculator.budgetProgress(spent, budget.amountMinor, budget.alertThresholdPercent),
                    thresholdPercent = budget.alertThresholdPercent,
                )
            },
            expenseCategories = categories.filter { it.type == CategoryType.EXPENSE.name },
            defaultCurrency = mainCurrency,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        selectedMonth.value = selectedMonth.value.plusMonths(1)
    }

    fun saveBudget(id: Long = 0, categoryId: Long, amountMinor: Long, thresholdPercent: Int) {
        val month = selectedMonth.value
        viewModelScope.launch {
            ledgerRepository.saveBudget(
                BudgetInput(
                    id = id,
                    categoryId = categoryId,
                    amountMinor = amountMinor,
                    month = month.monthValue,
                    year = month.year,
                    alertThresholdPercent = thresholdPercent,
                ),
            )
        }
    }

    fun deleteBudget(id: Long) {
        viewModelScope.launch { ledgerRepository.deleteBudget(id) }
    }
}
