package com.example.myledger

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myledger.core.design.MyLedgerTheme
import com.example.myledger.ui.lock.LockScreen
import com.example.myledger.ui.lock.LockViewModel
import com.example.myledger.ui.navigation.MyLedgerRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyLedgerEntry(
                authenticateBiometric = { onSuccess, onError -> authenticateBiometric(onSuccess, onError) },
            )
        }
    }

    private fun authenticateBiometric(onSuccess: () -> Unit, onError: (String) -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onError("Fingerprint or face unlock is not available")
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    onError("Biometric verification failed")
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock My Ledger")
            .setSubtitle("Use fingerprint or face unlock")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(promptInfo)
    }
}

@Composable
private fun MyLedgerEntry(
    authenticateBiometric: (() -> Unit, (String) -> Unit) -> Unit,
    lockViewModel: LockViewModel = hiltViewModel(),
) {
    val preferences by lockViewModel.preferences.collectAsStateWithLifecycle()
    val lockState by lockViewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> lockViewModel.onBackgrounded()
                Lifecycle.Event.ON_START -> lockViewModel.onForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(preferences?.hasPin) {
        val currentPreferences = preferences ?: return@LaunchedEffect
        if (!currentPreferences.hasPin) lockViewModel.unlock()
    }

    MyLedgerTheme(themeMode = preferences?.themeMode ?: com.example.myledger.domain.model.ThemeMode.SYSTEM) {
        Surface(modifier = Modifier.fillMaxSize()) {
            val currentPreferences = preferences
            when {
                currentPreferences == null -> Unit
                currentPreferences.hasPin && !lockState.isUnlocked -> {
                    LockScreen(
                        error = lockState.error,
                        biometricEnabled = currentPreferences.biometricEnabled,
                        isVerifying = lockState.isVerifying,
                        lockedUntilEpochMillis = currentPreferences.pinLockedUntilEpochMillis,
                        onUnlock = lockViewModel::unlockWithPin,
                        onBiometricUnlock = {
                            authenticateBiometric(
                                { lockViewModel.unlockWithBiometric() },
                                lockViewModel::showError,
                            )
                        },
                    )
                }
                else -> MyLedgerRoot()
            }
        }
    }
}
