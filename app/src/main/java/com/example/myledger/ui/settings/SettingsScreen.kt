package com.example.myledger.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.myledger.BuildConfig
import com.example.myledger.core.design.LabelledDropdown
import com.example.myledger.core.design.SectionHeader
import com.example.myledger.core.util.CurrencyConverter
import com.example.myledger.domain.model.ThemeMode
import com.example.myledger.domain.model.label
import java.time.DayOfWeek
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    var currency by rememberSaveable(preferences.defaultCurrency) { mutableStateOf(preferences.defaultCurrency) }
    var rateCurrency by rememberSaveable(preferences.defaultCurrency) { mutableStateOf(preferences.defaultCurrency) }
    var exchangeRate by rememberSaveable(rateCurrency, preferences.currencyRates[rateCurrency]) {
        mutableStateOf(CurrencyConverter.usdRateFor(rateCurrency, preferences.currencyRates)?.toString().orEmpty())
    }
    var pin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var ownerName by rememberSaveable(preferences.ownerName) { mutableStateOf(preferences.ownerName) }
    var ownerPhone by rememberSaveable(preferences.ownerPhone) { mutableStateOf(preferences.ownerPhone) }
    var ownerEmail by rememberSaveable(preferences.ownerEmail) { mutableStateOf(preferences.ownerEmail) }
    var ownerAddress by rememberSaveable(preferences.ownerAddress) { mutableStateOf(preferences.ownerAddress) }
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExport by rememberSaveable { mutableStateOf("") }
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    val jsonExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { stream ->
                stream.write(pendingExport.toByteArray(Charsets.UTF_8))
            }
            status = "JSON backup exported"
        }
    }
    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { stream ->
                stream.write(pendingExport.toByteArray(Charsets.UTF_8))
            }
            status = "CSV exported"
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            scope.launch {
                val payload = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }.orEmpty()
                runCatching { viewModel.importJson(payload) }
                    .onSuccess { status = "Backup restored" }
                    .onFailure { status = "Import failed: ${it.message.orEmpty()}" }
            }
        }
    }
    val biometricAuthenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
    val biometricAvailable = BiometricManager.from(context).canAuthenticate(biometricAuthenticators) == BiometricManager.BIOMETRIC_SUCCESS

    fun enableBiometricAfterPrompt() {
        val host = activity
        if (!preferences.hasPin) {
            status = "Set a PIN before enabling biometric unlock"
            return
        }
        if (!biometricAvailable || host == null) {
            status = "No fingerprint or face unlock is available on this device"
            return
        }
        val prompt = BiometricPrompt(
            host,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.setBiometric(true)
                    status = "Biometric unlock enabled"
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    status = errString.toString()
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Enable biometric unlock")
            .setSubtitle("Use fingerprint or face unlock for My Ledger")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(biometricAuthenticators)
            .build()
        prompt.authenticate(promptInfo)
    }

    LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            ElevatedCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Preferences")
                    LabelledDropdown(
                        label = "Main currency",
                        selected = currency,
                        options = CurrencyConverter.currencyOptions,
                        onSelected = {
                            currency = it
                            rateCurrency = it
                            exchangeRate = CurrencyConverter.usdRateFor(it, preferences.currencyRates)?.toString().orEmpty()
                            viewModel.setCurrency(it)
                            status = "Main currency set to $it"
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LabelledDropdown(
                            label = "Rate currency",
                            selected = rateCurrency,
                            options = CurrencyConverter.currencyOptions,
                            onSelected = {
                                rateCurrency = it
                                exchangeRate = CurrencyConverter.usdRateFor(it, preferences.currencyRates)?.toString().orEmpty()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = exchangeRate,
                            onValueChange = { exchangeRate = it },
                            label = { Text("1 USD equals") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                val rate = exchangeRate.toDoubleOrNull()
                                if (rate == null || rate <= 0.0) {
                                    status = "Enter a valid exchange rate"
                                } else {
                                    viewModel.setCurrencyRate(rateCurrency, rate)
                                    status = "Exchange rate saved for $rateCurrency"
                                }
                            },
                        ) { Text("Save rate") }
                        Text("1 USD = ${CurrencyConverter.usdRateFor(rateCurrency, preferences.currencyRates) ?: exchangeRate} $rateCurrency")
                    }
                    LabelledDropdown(
                        label = "First day of week",
                        selected = preferences.firstDayOfWeek.name,
                        options = DayOfWeek.values().map { it.name to it.label() },
                        onSelected = { viewModel.setFirstDayOfWeek(DayOfWeek.valueOf(it)) },
                    )
                    LabelledDropdown(
                        label = "Theme",
                        selected = preferences.themeMode.name,
                        options = ThemeMode.entries.map { it.name to it.label() },
                        onSelected = { viewModel.setTheme(ThemeMode.valueOf(it)) },
                    )
                }
            }
        }
        item {
            ElevatedCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Privacy")
                    Text(
                        if (preferences.hasPin) "PIN protection is active" else "No PIN set",
                        color = if (preferences.hasPin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter(Char::isDigit).take(12) },
                        label = { Text(if (preferences.hasPin) "New PIN" else "Set PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { confirmPin = it.filter(Char::isDigit).take(12) },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (pin.length < 4) {
                                    status = "Use at least 4 digits"
                                } else if (pin != confirmPin) {
                                    status = "PINs do not match"
                                } else {
                                    viewModel.setPin(pin)
                                    pin = ""
                                    confirmPin = ""
                                    status = "PIN saved. The app will lock after timeout or restart."
                                }
                            },
                        ) { Text("Save PIN") }
                        OutlinedButton(onClick = { viewModel.clearPin(); status = "PIN cleared" }) { Text("Clear PIN") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Biometric unlock")
                        Switch(
                            checked = preferences.biometricEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) enableBiometricAfterPrompt() else {
                                    viewModel.setBiometric(false)
                                    status = "Biometric unlock disabled"
                                }
                            },
                            enabled = preferences.hasPin && biometricAvailable,
                        )
                    }
                    if (!biometricAvailable) {
                        Text("Fingerprint or face unlock is not available or not enrolled.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LabelledDropdown(
                        label = "Auto-lock timeout",
                        selected = preferences.autoLockMinutes.toString(),
                        options = listOf("1" to "1 minute", "5" to "5 minutes", "15" to "15 minutes", "30" to "30 minutes", "60" to "60 minutes"),
                        onSelected = { viewModel.setAutoLockMinutes(it.toInt()) },
                    )
                }
            }
        }
        item {
            ElevatedCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Personal info")
                    OutlinedTextField(ownerName, { ownerName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ownerPhone, { ownerPhone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ownerEmail, { ownerEmail = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ownerAddress, { ownerAddress = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            viewModel.setPersonalInfo(ownerName, ownerPhone, ownerEmail, ownerAddress)
                            status = "Personal info saved"
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save personal info") }
                }
            }
        }
        item {
            ElevatedCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Backup and restore")
                    Button(
                        onClick = {
                            scope.launch {
                                pendingExport = viewModel.exportJson()
                                jsonExportLauncher.launch("my-ledger-backup.json")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Export JSON backup") }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                pendingExport = viewModel.exportCsv()
                                csvExportLauncher.launch("my-ledger-transactions.csv")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Export transactions CSV") }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Import JSON backup") }
                }
            }
        }
        item {
            ElevatedCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Data")
                    OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Reset all local data")
                    }
                    if (BuildConfig.DEBUG) {
                        OutlinedButton(onClick = { viewModel.loadDebugSampleData(); status = "Debug sample data loaded" }, modifier = Modifier.fillMaxWidth()) {
                            Text("Load debug sample data")
                        }
                    }
                    Text("Version ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (status != null) {
            item { Text(status.orEmpty(), color = MaterialTheme.colorScheme.primary) }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all data?") },
            text = { Text("This clears transactions, accounts, liabilities, budgets, recurring templates, and custom categories on this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetData()
                        confirmReset = false
                        status = "Local data reset"
                    },
                ) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}
