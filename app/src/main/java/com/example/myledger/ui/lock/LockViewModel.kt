package com.example.myledger.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myledger.core.util.TimeUtils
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
    val lastBackgroundedAt: Long = 0L,
    val error: String? = null,
)

@HiltViewModel
class LockViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val preferences: StateFlow<UserPreferences> = settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    private val _state = MutableStateFlow(LockUiState())
    val state: StateFlow<LockUiState> = _state

    fun unlockWithPin(pin: String): Boolean {
        val ok = settingsRepository.verifyPin(pin, preferences.value)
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

    fun onBackgrounded() {
        _state.value = _state.value.copy(lastBackgroundedAt = TimeUtils.now())
    }

    fun onForegrounded() {
        val preferences = preferences.value
        if (!preferences.hasPin) {
            _state.value = _state.value.copy(isUnlocked = true)
            return
        }
        val elapsed = TimeUtils.now() - _state.value.lastBackgroundedAt
        val timeout = preferences.autoLockMinutes * 60_000L
        if (_state.value.lastBackgroundedAt == 0L || elapsed >= timeout) {
            _state.value = _state.value.copy(isUnlocked = false)
        }
    }
}
