package com.example.myledger.ui.assets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myledger.core.design.EmptyState
import com.example.myledger.core.design.LabelledDropdown
import com.example.myledger.core.design.MetricCard
import com.example.myledger.core.design.SectionHeader
import com.example.myledger.core.util.MoneyFormatter
import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.LiabilityEntity
import com.example.myledger.domain.model.AccountType
import com.example.myledger.domain.model.LiabilityType
import com.example.myledger.domain.model.label

@Composable
fun AssetsScreen(
    viewModel: AssetsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingAccount by androidx.compose.runtime.remember { mutableStateOf<AccountEntity?>(null) }
    var editingLiability by androidx.compose.runtime.remember { mutableStateOf<LiabilityEntity?>(null) }

    LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Assets", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard("Total assets", MoneyFormatter.format(state.totalAssetsMinor, state.defaultCurrency), Modifier.weight(1f))
                MetricCard("Liabilities", MoneyFormatter.format(state.totalLiabilitiesMinor, state.defaultCurrency), Modifier.weight(1f))
            }
        }
        item {
            SectionHeader("Accounts and assets") {
                Button(onClick = { editingAccount = AccountEntity(name = "", type = AccountType.CASH.name, openingBalanceMinor = 0, currency = state.defaultCurrency, createdAt = 0, updatedAt = 0) }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Asset")
                }
            }
        }
        if (state.accounts.isEmpty()) {
            item { EmptyState("Add cash, bank, investment, gold, property, crypto, or another asset.") }
        } else {
            items(state.accounts.size, key = { state.accounts[it].entity.id }) { index ->
                val account = state.accounts[index]
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(account.entity.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(account.entity.type.lowercase().replace("_", " "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFormatter.format(account.currentBalanceMinor, account.entity.currency), fontWeight = FontWeight.SemiBold)
                            Row {
                                IconButton(onClick = { editingAccount = account.entity }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit asset")
                                }
                                IconButton(onClick = { viewModel.deleteAccount(account.entity.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete asset")
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionHeader("Liabilities") {
                OutlinedButton(onClick = { editingLiability = LiabilityEntity(name = "", type = LiabilityType.LOAN.name, principalAmountMinor = 0, remainingAmountMinor = 0, createdAt = 0, updatedAt = 0) }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Debt")
                }
            }
        }
        if (state.liabilities.isEmpty()) {
            item { EmptyState("Track loans, credit cards, and other debts here.") }
        } else {
            items(state.liabilities.size, key = { state.liabilities[it].id }) { index ->
                val liability = state.liabilities[index]
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(liability.name, style = MaterialTheme.typography.titleMedium)
                            Text(liability.type.lowercase().replace("_", " "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFormatter.format(liability.remainingAmountMinor, state.defaultCurrency), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                            Row {
                                IconButton(onClick = { editingLiability = liability }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit liability")
                                }
                                IconButton(onClick = { viewModel.deleteLiability(liability.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete liability")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingAccount?.let { account ->
        AccountDialog(
            existing = account.takeIf { it.id != 0L },
            defaultCurrency = state.defaultCurrency,
            onDismiss = { editingAccount = null },
            onSave = { name, type, opening, manual, currency, note ->
                viewModel.saveAccount(account.id, name, type, opening, manual, currency, note)
                editingAccount = null
            },
        )
    }
    editingLiability?.let { liability ->
        LiabilityDialog(
            existing = liability.takeIf { it.id != 0L },
            defaultCurrency = state.defaultCurrency,
            onDismiss = { editingLiability = null },
            onSave = { name, type, principal, remaining, rate, note ->
                viewModel.saveLiability(liability.id, name, type, principal, remaining, rate, liability.dueDate, note)
                editingLiability = null
            },
        )
    }
}

@Composable
private fun AccountDialog(
    existing: AccountEntity?,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onSave: (String, AccountType, Long, Long?, String, String) -> Unit,
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: AccountType.CASH.name) }
    var opening by rememberSaveable(existing?.id) { mutableStateOf(existing?.openingBalanceMinor?.let { (it / 100.0).toString() }.orEmpty()) }
    var manual by rememberSaveable(existing?.id) { mutableStateOf(existing?.manualBalanceMinor?.let { (it / 100.0).toString() }.orEmpty()) }
    var currency by rememberSaveable(existing?.id) { mutableStateOf(existing?.currency ?: defaultCurrency) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add asset" else "Edit asset") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                LabelledDropdown("Type", type, AccountType.entries.map { it.name to it.label() }, { type = it })
                OutlinedTextField(opening, { opening = it }, label = { Text("Opening balance") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(manual, { manual = it }, label = { Text("Manual value") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(currency, { currency = it.uppercase().take(3) }, label = { Text("Currency") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Note") })
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name,
                            AccountType.valueOf(type),
                            MoneyFormatter.parseAmountMinor(opening),
                            manual.takeIf { it.isNotBlank() }?.let { MoneyFormatter.parseAmountMinor(it) },
                            currency,
                            note,
                        )
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun LiabilityDialog(
    existing: LiabilityEntity?,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onSave: (String, LiabilityType, Long, Long, Double?, String) -> Unit,
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: LiabilityType.LOAN.name) }
    var principal by rememberSaveable(existing?.id) { mutableStateOf(existing?.principalAmountMinor?.let { (it / 100.0).toString() }.orEmpty()) }
    var remaining by rememberSaveable(existing?.id) { mutableStateOf(existing?.remainingAmountMinor?.let { (it / 100.0).toString() }.orEmpty()) }
    var rate by rememberSaveable(existing?.id) { mutableStateOf(existing?.interestRatePercent?.toString().orEmpty()) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add liability" else "Edit liability") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                LabelledDropdown("Type", type, LiabilityType.entries.map { it.name to it.label() }, { type = it })
                OutlinedTextField(principal, { principal = it }, label = { Text("Principal $defaultCurrency") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(remaining, { remaining = it }, label = { Text("Remaining $defaultCurrency") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(rate, { rate = it }, label = { Text("Interest %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Note") })
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name,
                            LiabilityType.valueOf(type),
                            MoneyFormatter.parseAmountMinor(principal),
                            MoneyFormatter.parseAmountMinor(remaining.ifBlank { principal }),
                            rate.toDoubleOrNull(),
                            note,
                        )
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
