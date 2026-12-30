package com.example.myledger.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun LockScreen(
    error: String?,
    biometricEnabled: Boolean,
    isVerifying: Boolean = false,
    lockedUntilEpochMillis: Long = 0L,
    onUnlock: (String) -> Unit,
    onBiometricUnlock: () -> Unit,
) {
    var pin by rememberSaveable { mutableStateOf("") }
    // Tick once a second while a persisted lockout is active so the PIN
    // field re-enables itself when the deadline passes.
    var nowEpochMillis by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockedUntilEpochMillis) {
        while (System.currentTimeMillis() < lockedUntilEpochMillis) {
            nowEpochMillis = System.currentTimeMillis()
            delay(500L)
        }
        nowEpochMillis = System.currentTimeMillis()
    }
    val lockRemainingMillis = (lockedUntilEpochMillis - nowEpochMillis).coerceAtLeast(0L)
    val isLockedOut = lockRemainingMillis > 0L
    val pinEntryEnabled = !isVerifying && !isLockedOut
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text("My Ledger", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = pin,
            enabled = pinEntryEnabled,
            onValueChange = { pin = it.filter(Char::isDigit).take(12) },
            label = { Text("PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )
        if (isLockedOut) {
            Spacer(Modifier.height(8.dp))
            Text(
                "PIN entry is locked. Try again in " +
                    "${(lockRemainingMillis + 999L) / 1_000L} seconds.",
                color = MaterialTheme.colorScheme.error,
            )
        } else if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                onUnlock(pin)
                pin = ""
            },
            enabled = pinEntryEnabled && pin.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (isVerifying) "Checking PIN…" else "Unlock")
        }
        if (biometricEnabled) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onBiometricUnlock, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Use biometric")
            }
        }
    }
}
