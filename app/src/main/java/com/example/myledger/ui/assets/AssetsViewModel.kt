package com.example.myledger.ui.assets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.core.util.CurrencyConverter
import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.LiabilityEntity
import com.example.myledger.data.local.entity.LoanEntity
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.repository.AccountInput
import com.example.myledger.data.repository.LedgerRepository
import com.example.myledger.data.repository.LiabilityInput
import com.example.myledger.data.repository.LoanInput
import com.example.myledger.domain.model.AccountType
import com.example.myledger.domain.model.LiabilityType
import com.example.myledger.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountUi(
    val entity: AccountEntity,
    val currentBalanceMinor: Long,
    val currentBalanceInMainCurrencyMinor: Long,
)

data class AssetsUiState(
    val accounts: List<AccountUi> = emptyList(),
    val liabilities: List<LiabilityEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val defaultCurrency: String = "USD",
    val totalAssetsMinor: Long = 0,
    val totalLiabilitiesMinor: Long = 0,
    val totalLentMinor: Long = 0,
)

@HiltViewModel
class AssetsViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    val uiState = combine(
        ledgerRepository.accounts,
        ledgerRepository.liabilities,
        ledgerRepository.transactions,
        ledgerRepository.loans,
        settingsRepository.preferencesFlow,
    ) { accounts, liabilities, transactions, loans, preferences ->
        val mainCurrency = preferences.defaultCurrency
        val rates = preferences.currencyRates
        val accountRows = accounts.map { account ->
            val delta = transactions.filter { it.accountId == account.id }.sumOf {
                val convertedAmount = CurrencyConverter.convertMinor(it.amountMinor, it.currency, account.currency, rates)
                if (it.type == TransactionType.INCOME.name) convertedAmount else -convertedAmount
            }
            val current = account.manualBalanceMinor ?: (account.openingBalanceMinor + delta)
            AccountUi(
                entity = account,
                currentBalanceMinor = current,
                currentBalanceInMainCurrencyMinor = CurrencyConverter.convertMinor(current, account.currency, mainCurrency, rates),
            )
        }
        val lentTotal = loans.filterNot { it.isReturned }.sumOf {
            CurrencyConverter.convertMinor(it.amountMinor, it.currency, mainCurrency, rates)
        }
        AssetsUiState(
            accounts = accountRows,
            liabilities = liabilities,
            loans = loans,
            defaultCurrency = mainCurrency,
            totalAssetsMinor = accountRows.sumOf { it.currentBalanceInMainCurrencyMinor } + lentTotal,
            totalLiabilitiesMinor = liabilities.sumOf {
                CurrencyConverter.convertMinor(it.remainingAmountMinor, it.currency, mainCurrency, rates)
            },
            totalLentMinor = lentTotal,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssetsUiState())

    fun saveAccount(
        id: Long,
        name: String,
        type: AccountType,
        openingBalanceMinor: Long,
        manualBalanceMinor: Long?,
        currency: String,
        note: String,
    ) {
        viewModelScope.launch {
            ledgerRepository.saveAccount(AccountInput(id, name, type, openingBalanceMinor, manualBalanceMinor, currency, note))
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch { ledgerRepository.deleteAccount(id) }
    }

    fun saveLiability(
        id: Long,
        name: String,
        type: LiabilityType,
        principalAmountMinor: Long,
        remainingAmountMinor: Long,
        currency: String,
        interestRatePercent: Double?,
        dueDate: Long?,
        note: String,
    ) {
        viewModelScope.launch {
            ledgerRepository.saveLiability(
                LiabilityInput(id, name, type, principalAmountMinor, remainingAmountMinor, currency, interestRatePercent, dueDate, note),
            )
        }
    }

    fun deleteLiability(id: Long) {
        viewModelScope.launch { ledgerRepository.deleteLiability(id) }
    }

    fun saveLoan(
        id: Long,
        borrowerName: String,
        amountMinor: Long,
        currency: String,
        lentAt: Long,
        returnDate: Long,
        note: String,
        isReturned: Boolean,
        returnedAt: Long?,
    ) {
        viewModelScope.launch {
            ledgerRepository.saveLoan(
                LoanInput(id, borrowerName, amountMinor, currency, lentAt, returnDate, note, isReturned, returnedAt),
            )
        }
    }

    fun markLoanReturned(id: Long, returned: Boolean) {
        viewModelScope.launch { ledgerRepository.markLoanReturned(id, returned) }
    }

    fun deleteLoan(id: Long) {
        viewModelScope.launch { ledgerRepository.deleteLoan(id) }
    }
}
