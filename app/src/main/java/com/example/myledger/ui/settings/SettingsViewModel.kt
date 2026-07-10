package com.example.myledger.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.preferences.UserPreferences
import com.example.myledger.data.repository.BackupRepository
import com.example.myledger.data.repository.LedgerRepository
import com.example.myledger.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val ledgerRepository: LedgerRepository,
) : ViewModel() {
    val preferences: StateFlow<UserPreferences> = settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    fun setCurrency(currency: String) {
        viewModelScope.launch { settingsRepository.setDefaultCurrency(currency) }
    }

    fun setUsdToBdtRate(rate: Double) {
        viewModelScope.launch { settingsRepository.setUsdToBdtRate(rate) }
    }

    fun setCurrencyRate(currency: String, rate: Double) {
        viewModelScope.launch { settingsRepository.setCurrencyUsdRate(currency, rate) }
    }

    fun setPersonalInfo(name: String, phone: String, email: String, address: String) {
        viewModelScope.launch { settingsRepository.setPersonalInfo(name, phone, email, address) }
    }

    fun setFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        viewModelScope.launch { settingsRepository.setFirstDayOfWeek(dayOfWeek) }
    }

    fun setTheme(themeMode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(themeMode) }
    }

    fun setBiometric(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBiometricEnabled(enabled) }
    }

    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepository.setAutoLockMinutes(minutes) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch { settingsRepository.setPin(pin) }
    }

    fun clearPin() {
        viewModelScope.launch { settingsRepository.clearPin() }
    }

    fun resetData() {
        viewModelScope.launch { ledgerRepository.resetAllData() }
    }

    fun loadDebugSampleData() {
        viewModelScope.launch { ledgerRepository.seedDebugSampleData() }
    }

    suspend fun exportJson(): String = backupRepository.exportJson()

    suspend fun exportCsv(): String = backupRepository.exportTransactionsCsv()

    suspend fun importJson(payload: String) {
        backupRepository.importJson(payload)
    }
}
