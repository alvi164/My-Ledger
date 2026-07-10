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
                authenticateBiometric = { onSuccess -> authenticateBiometric(onSuccess) },
            )
        }
    }

    private fun authenticateBiometric(onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock My Ledger")
            .setSubtitle("Use fingerprint or face unlock")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        prompt.authenticate(promptInfo)
    }
}

@Composable
private fun MyLedgerEntry(
    authenticateBiometric: (() -> Unit) -> Unit,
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

    LaunchedEffect(preferences.hasPin) {
        if (!preferences.hasPin) lockViewModel.unlock()
    }

    MyLedgerTheme(themeMode = preferences.themeMode) {
        Surface(modifier = Modifier.fillMaxSize()) {
            if (preferences.hasPin && !lockState.isUnlocked) {
                LockScreen(
                    error = lockState.error,
                    biometricEnabled = preferences.biometricEnabled,
                    onUnlock = lockViewModel::unlockWithPin,
                    onBiometricUnlock = { authenticateBiometric { lockViewModel.unlock() } },
                )
            } else {
                MyLedgerRoot()
            }
        }
    }
}
