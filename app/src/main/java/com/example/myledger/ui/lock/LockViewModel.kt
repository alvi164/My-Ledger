package com.example.myledger.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.preferences.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

data class LockUiState(
    val isUnlocked: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class LockViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val preferences: StateFlow<UserPreferences?> = settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _state = MutableStateFlow(LockUiState())
    val state: StateFlow<LockUiState> = _state

    fun unlockWithPin(pin: String): Boolean {
        val preferences = preferences.value
        if (preferences == null) {
            _state.value = _state.value.copy(error = "Security settings are still loading")
            return false
        }
        val ok = settingsRepository.verifyPin(pin, preferences)
        _state.value = if (ok) {
            _state.value.copy(isUnlocked = true, error = null)
        } else {
            _state.value.copy(error = "Incorrect PIN")
        }
        return ok
    }

    fun unlock() {
        _state.value = _state.value.copy(isUnlocked = true, error = null)
    }

    fun showError(message: String) {
        _state.value = _state.value.copy(error = message)
    }

    fun onBackgrounded() {
        val shouldLock = preferences.value?.hasPin == true
        _state.value = _state.value.copy(isUnlocked = !shouldLock && _state.value.isUnlocked)
    }

    fun onForegrounded() {
        val preferences = preferences.value
        if (preferences == null) return
        if (!preferences.hasPin) {
            _state.value = _state.value.copy(isUnlocked = true)
            return
        }
        _state.value = _state.value.copy(isUnlocked = false)
    }
}
