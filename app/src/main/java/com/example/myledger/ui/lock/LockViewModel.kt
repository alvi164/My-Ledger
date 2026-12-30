package com.example.myledger.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.core.security.PinLockoutPolicy
import com.example.myledger.data.preferences.PinUnlockResult
import com.example.myledger.data.preferences.SettingsRepository
import com.example.myledger.data.preferences.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LockUiState(
    val isUnlocked: Boolean = false,
    val error: String? = null,
    /** True while a PIN check (PBKDF2) is running off the main thread. */
    val isVerifying: Boolean = false,
)

@HiltViewModel
class LockViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val preferences: StateFlow<UserPreferences?> = settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _state = MutableStateFlow(LockUiState())
    val state: StateFlow<LockUiState> = _state

    fun unlockWithPin(pin: String) {
        if (_state.value.isVerifying) return
        if (preferences.value == null) {
            _state.value = _state.value.copy(error = "Security settings are still loading")
            return
        }
        _state.value = _state.value.copy(isVerifying = true, error = null)
        viewModelScope.launch {
            val result = settingsRepository.attemptPinUnlock(pin)
            _state.value = when (result) {
                is PinUnlockResult.Success ->
                    _state.value.copy(isUnlocked = true, error = null, isVerifying = false)
                is PinUnlockResult.NoPin ->
                    _state.value.copy(isUnlocked = true, error = null, isVerifying = false)
                is PinUnlockResult.Locked ->
                    _state.value.copy(
                        error = "Too many incorrect attempts. Try again in " +
                            "${secondsCeil(result.remainingMillis)} seconds.",
                        isVerifying = false,
                    )
                is PinUnlockResult.Incorrect ->
                    _state.value.copy(
                        error = incorrectMessage(result),
                        isVerifying = false,
                    )
            }
        }
    }

    /** Biometric success also clears any PIN lockout counters. */
    fun unlockWithBiometric() {
        _state.value = _state.value.copy(isUnlocked = true, error = null)
        viewModelScope.launch { settingsRepository.resetPinLockout() }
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

    private fun incorrectMessage(result: PinUnlockResult.Incorrect): String {
        if (result.lockedUntilEpochMillis > 0L) {
            val remaining = PinLockoutPolicy.remainingMillis(
                result.lockedUntilEpochMillis,
                System.currentTimeMillis(),
            )
            return "Incorrect PIN. Too many attempts; try again in " +
                "${secondsCeil(remaining)} seconds."
        }
        val left = PinLockoutPolicy.attemptsBeforeLockout(result.failedAttempts)
        return if (left > 0) {
            "Incorrect PIN. $left ${if (left == 1) "attempt" else "attempts"} " +
                "before a temporary lockout."
        } else {
            "Incorrect PIN"
        }
    }

    private fun secondsCeil(millis: Long): Long = (millis + 999L) / 1_000L
}
