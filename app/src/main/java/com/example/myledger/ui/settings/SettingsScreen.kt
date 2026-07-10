package com.example.myledger.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.example.myledger.BuildConfig
import com.example.myledger.core.design.LabelledDropdown
import com.example.myledger.core.design.SectionHeader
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
    val scope = rememberCoroutineScope()
    var currency by rememberSaveable(preferences.defaultCurrency) { mutableStateOf(preferences.defaultCurrency) }
    var pin by rememberSaveable { mutableStateOf("") }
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

    LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            ElevatedCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Preferences")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = currency,
                            onValueChange = { currency = it.uppercase().take(3) },
                            label = { Text("Default currency") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { viewModel.setCurrency(currency) }) { Text("Save") }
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
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter(Char::isDigit).take(12) },
                        label = { Text(if (preferences.hasPin) "New PIN" else "Set PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (pin.length >= 4) {
                                    viewModel.setPin(pin)
                                    pin = ""
                                    status = "PIN saved"
                                } else {
                                    status = "Use at least 4 digits"
                                }
                            },
                        ) { Text("Save PIN") }
                        OutlinedButton(onClick = { viewModel.clearPin(); status = "PIN cleared" }) { Text("Clear PIN") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Biometric unlock")
                        Switch(
                            checked = preferences.biometricEnabled,
                            onCheckedChange = viewModel::setBiometric,
                            enabled = preferences.hasPin,
                        )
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
