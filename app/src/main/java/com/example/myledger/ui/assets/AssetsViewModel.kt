package com.example.myledger.ui.assets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.LiabilityEntity
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.repository.AccountInput
import com.example.myledger.data.repository.LedgerRepository
import com.example.myledger.data.repository.LiabilityInput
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
)

data class AssetsUiState(
    val accounts: List<AccountUi> = emptyList(),
    val liabilities: List<LiabilityEntity> = emptyList(),
    val defaultCurrency: String = "USD",
    val totalAssetsMinor: Long = 0,
    val totalLiabilitiesMinor: Long = 0,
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
        settingsRepository.preferencesFlow,
    ) { accounts, liabilities, transactions, preferences ->
        val accountRows = accounts.map { account ->
            val delta = transactions.filter { it.accountId == account.id }.sumOf {
                if (it.type == TransactionType.INCOME.name) it.amountMinor else -it.amountMinor
            }
            AccountUi(account, account.manualBalanceMinor ?: (account.openingBalanceMinor + delta))
        }
        AssetsUiState(
            accounts = accountRows,
            liabilities = liabilities,
            defaultCurrency = preferences.defaultCurrency,
            totalAssetsMinor = accountRows.sumOf { it.currentBalanceMinor },
            totalLiabilitiesMinor = liabilities.sumOf { it.remainingAmountMinor },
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
        interestRatePercent: Double?,
        dueDate: Long?,
        note: String,
    ) {
        viewModelScope.launch {
            ledgerRepository.saveLiability(
                LiabilityInput(id, name, type, principalAmountMinor, remainingAmountMinor, interestRatePercent, dueDate, note),
            )
        }
    }

    fun deleteLiability(id: Long) {
        viewModelScope.launch { ledgerRepository.deleteLiability(id) }
    }
}
