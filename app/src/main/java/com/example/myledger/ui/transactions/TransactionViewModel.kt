package com.example.myledger.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.core.util.TagUtils
import com.example.myledger.core.util.TimeUtils
import com.example.myledger.core.util.UriListUtils
import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.CategoryEntity
import com.example.myledger.data.local.entity.TransactionEntity
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.repository.LedgerRepository
import com.example.myledger.data.repository.TransactionInput
import com.example.myledger.domain.model.CategoryType
import com.example.myledger.domain.model.RecurrenceFrequency
import com.example.myledger.domain.model.TransactionType
import com.example.myledger.ui.dashboard.toDashboardUi
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionFilters(
    val query: String = "",
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val tag: String = "",
    val period: String = "ALL",
)

data class TransactionListUiState(
    val transactions: List<TransactionRowUi> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val filters: TransactionFilters = TransactionFilters(),
    val defaultCurrency: String = "USD",
)

data class TransactionRowUi(
    val id: Long,
    val title: String,
    val subtitle: String,
    val amountMinor: Long,
    val currency: String,
    val type: TransactionType,
    val note: String,
    val tags: List<String>,
    val receiptPhotoCount: Int,
    val dateTime: Long,
)

@HiltViewModel
class TransactionViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val filters = MutableStateFlow(TransactionFilters())

    val uiState: StateFlow<TransactionListUiState> = combine(
        ledgerRepository.transactions,
        ledgerRepository.categories,
        ledgerRepository.accounts,
        settingsRepository.preferencesFlow,
        filters,
    ) { transactions, categories, accounts, preferences, activeFilters ->
        val filtered = transactions.filter { it.matches(activeFilters) }.map { it.toRowUi() }
        TransactionListUiState(
            transactions = filtered,
            categories = categories,
            accounts = accounts,
            filters = activeFilters,
            defaultCurrency = preferences.defaultCurrency,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionListUiState())

    fun observeTransaction(id: Long) = ledgerRepository.observeTransaction(id)

    fun setQuery(query: String) {
        filters.value = filters.value.copy(query = query)
    }

    fun setType(type: TransactionType?) {
        filters.value = filters.value.copy(type = type)
    }

    fun setCategory(categoryId: Long?) {
        filters.value = filters.value.copy(categoryId = categoryId)
    }

    fun setAccount(accountId: Long?) {
        filters.value = filters.value.copy(accountId = accountId)
    }

    fun setTag(tag: String) {
        filters.value = filters.value.copy(tag = tag)
    }

    fun setPeriod(period: String) {
        filters.value = filters.value.copy(period = period)
    }

    fun clearFilters() {
        filters.value = TransactionFilters()
    }

    fun saveTransaction(
        id: Long,
        type: TransactionType,
        amountMinor: Long,
        currency: String,
        categoryId: Long?,
        accountId: Long?,
        dateTime: Long,
        note: String,
        tags: List<String>,
        receiptPhotoUris: List<String>,
        recurringFrequency: RecurrenceFrequency?,
        onSaved: () -> Unit,
    ) {
        viewModelScope.launch {
            ledgerRepository.saveTransaction(
                TransactionInput(
                    id = id,
                    type = type,
                    amountMinor = amountMinor,
                    currency = currency,
                    categoryId = categoryId,
                    accountId = accountId,
                    dateTime = dateTime,
                    note = note,
                    tags = tags,
                    receiptPhotoUris = receiptPhotoUris,
                    recurringFrequency = if (id == 0L) recurringFrequency else null,
                ),
            )
            onSaved()
        }
    }

    fun deleteTransaction(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            ledgerRepository.deleteTransaction(id)
            onDeleted()
        }
    }

    fun saveCategory(id: Long = 0, name: String, type: CategoryType) {
        val existing = uiState.value.categories.firstOrNull { it.id == id }
        viewModelScope.launch {
            ledgerRepository.saveCategory(
                id = id,
                name = name,
                type = type,
                sortOrder = existing?.sortOrder ?: uiState.value.categories.size,
            )
        }
    }

    fun deleteCustomCategory(id: Long) {
        viewModelScope.launch {
            ledgerRepository.deleteCustomCategory(id)
        }
    }

    fun moveCategory(id: Long, direction: Int) {
        val categories = uiState.value.categories
        val current = categories.firstOrNull { it.id == id } ?: return
        val sameType = categories.filter { it.type == current.type }.sortedWith(compareBy({ it.sortOrder }, { it.name }))
        val index = sameType.indexOfFirst { it.id == id }
        val target = sameType.getOrNull(index + direction) ?: return
        viewModelScope.launch {
            ledgerRepository.saveCategory(
                id = current.id,
                name = current.name,
                type = CategoryType.valueOf(current.type),
                sortOrder = target.sortOrder,
            )
            ledgerRepository.saveCategory(
                id = target.id,
                name = target.name,
                type = CategoryType.valueOf(target.type),
                sortOrder = current.sortOrder,
            )
        }
    }

    private fun TransactionEntity.matches(filters: TransactionFilters): Boolean {
        val transactionType = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE)
        if (filters.type != null && transactionType != filters.type) return false
        if (filters.categoryId != null && categoryId != filters.categoryId) return false
        if (filters.accountId != null && accountId != filters.accountId) return false
        if (filters.tag.isNotBlank() && TagUtils.fromCsv(tags).none { it.contains(filters.tag, ignoreCase = true) }) return false
        if (!matchesPeriod(filters.period)) return false
        val query = filters.query.trim()
        if (query.isBlank()) return true
        return listOf(categoryNameSnapshot, accountNameSnapshot, note, tags, currency)
            .any { it.contains(query, ignoreCase = true) }
    }

    private fun TransactionEntity.matchesPeriod(period: String): Boolean {
        val startEnd = when (period) {
            "TODAY" -> TimeUtils.startOfDay() to TimeUtils.endOfDayExclusive()
            "THIS_MONTH" -> TimeUtils.startOfMonth() to TimeUtils.endOfMonthExclusive()
            "THIS_YEAR" -> TimeUtils.startOfYear() to Long.MAX_VALUE
            else -> return true
        }
        return dateTime >= startEnd.first && dateTime < startEnd.second
    }

    private fun TransactionEntity.toRowUi(): TransactionRowUi {
        val dashboard = toDashboardUi()
        return TransactionRowUi(
            id = id,
            title = dashboard.title,
            subtitle = dashboard.subtitle,
            amountMinor = amountMinor,
            currency = currency,
            type = dashboard.type,
            note = note,
            tags = TagUtils.fromCsv(tags),
            receiptPhotoCount = UriListUtils.fromStored(receiptPhotoUris).size,
            dateTime = dateTime,
        )
    }
}
