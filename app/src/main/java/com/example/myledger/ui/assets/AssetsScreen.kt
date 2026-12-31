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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
import com.example.myledger.core.util.CurrencyConverter
import com.example.myledger.core.util.MoneyFormatter
import com.example.myledger.core.util.TimeUtils
import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.LiabilityEntity
import com.example.myledger.data.local.entity.LoanEntity
import com.example.myledger.domain.model.AccountType
import com.example.myledger.domain.model.LiabilityType
import com.example.myledger.domain.model.label
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun AssetsScreen(
    viewModel: AssetsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var editingAccount by androidx.compose.runtime.remember { mutableStateOf<AccountEntity?>(null) }
    var editingLiability by androidx.compose.runtime.remember { mutableStateOf<LiabilityEntity?>(null) }
    var editingLoan by androidx.compose.runtime.remember { mutableStateOf<LoanEntity?>(null) }

    LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Assets", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard("Total assets", MoneyFormatter.format(state.totalAssetsMinor, state.defaultCurrency, locale), Modifier.weight(1f))
                MetricCard("Liabilities", MoneyFormatter.format(state.totalLiabilitiesMinor, state.defaultCurrency, locale), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                MetricCard("Money lent", MoneyFormatter.format(state.totalLentMinor, state.defaultCurrency, locale), Modifier.weight(1f))
                MetricCard("Net assets", MoneyFormatter.format(state.totalAssetsMinor - state.totalLiabilitiesMinor, state.defaultCurrency, locale), Modifier.weight(1f))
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
                            Text(account.entity.type.lowercase(java.util.Locale.ROOT).replace("_", " "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFormatter.format(account.currentBalanceMinor, account.entity.currency, locale), fontWeight = FontWeight.SemiBold)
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
                OutlinedButton(onClick = { editingLiability = LiabilityEntity(name = "", type = LiabilityType.LOAN.name, principalAmountMinor = 0, remainingAmountMinor = 0, currency = state.defaultCurrency, createdAt = 0, updatedAt = 0) }) {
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
                            Text(liability.type.lowercase(java.util.Locale.ROOT).replace("_", " "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFormatter.format(liability.remainingAmountMinor, liability.currency, locale), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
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
        item {
            SectionHeader("Money lent") {
                OutlinedButton(
                    onClick = {
                        editingLoan = LoanEntity(
                            borrowerName = "",
                            amountMinor = 0,
                            currency = state.defaultCurrency,
                            lentAt = TimeUtils.now(),
                            returnDate = TimeUtils.now(),
                            createdAt = 0,
                            updatedAt = 0,
                        )
                    },
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Lent")
                }
            }
        }
        if (state.loans.isEmpty()) {
            item { EmptyState("Track money you lend and when it should be returned.") }
        } else {
            items(state.loans.size, key = { state.loans[it].id }) { index ->
                val loan = state.loans[index]
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(loan.borrowerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "Return by ${formatInputDate(loan.returnDate)}${if (loan.isReturned) " - returned" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFormatter.format(loan.amountMinor, loan.currency, locale), fontWeight = FontWeight.SemiBold)
                            Row {
                                TextButton(onClick = { viewModel.markLoanReturned(loan.id, !loan.isReturned) }) {
                                    Text(if (loan.isReturned) "Undo" else "Paid")
                                }
                                IconButton(onClick = { editingLoan = loan }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit loan")
                                }
                                IconButton(onClick = { viewModel.deleteLoan(loan.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete loan")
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
            onSave = { name, type, principal, remaining, currency, rate, note ->
                viewModel.saveLiability(liability.id, name, type, principal, remaining, currency, rate, liability.dueDate, note)
                editingLiability = null
            },
        )
    }
    editingLoan?.let { loan ->
        LoanDialog(
            existing = loan.takeIf { it.id != 0L },
            defaultCurrency = state.defaultCurrency,
            onDismiss = { editingLoan = null },
            onSave = { borrower, amount, currency, lentAt, returnDate, note, returned ->
                viewModel.saveLoan(
                    id = loan.id,
                    borrowerName = borrower,
                    amountMinor = amount,
                    currency = currency,
                    lentAt = lentAt,
                    returnDate = returnDate,
                    note = note,
                    isReturned = returned,
                    returnedAt = if (returned) TimeUtils.now() else null,
                )
                editingLoan = null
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
                LabelledDropdown("Currency", currency, CurrencyConverter.currencyOptions, { currency = it })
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
    onSave: (String, LiabilityType, Long, Long, String, Double?, String) -> Unit,
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: LiabilityType.LOAN.name) }
    var principal by rememberSaveable(existing?.id) { mutableStateOf(existing?.principalAmountMinor?.let { (it / 100.0).toString() }.orEmpty()) }
    var remaining by rememberSaveable(existing?.id) { mutableStateOf(existing?.remainingAmountMinor?.let { (it / 100.0).toString() }.orEmpty()) }
    var currency by rememberSaveable(existing?.id) { mutableStateOf(existing?.currency ?: defaultCurrency) }
    var rate by rememberSaveable(existing?.id) { mutableStateOf(existing?.interestRatePercent?.toString().orEmpty()) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add liability" else "Edit liability") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                LabelledDropdown("Type", type, LiabilityType.entries.map { it.name to it.label() }, { type = it })
                LabelledDropdown("Currency", currency, CurrencyConverter.currencyOptions, { currency = it })
                OutlinedTextField(principal, { principal = it }, label = { Text("Principal") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(remaining, { remaining = it }, label = { Text("Remaining") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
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
                            currency,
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

@Composable
private fun LoanDialog(
    existing: LoanEntity?,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onSave: (String, Long, String, Long, Long, String, Boolean) -> Unit,
) {
    var borrower by rememberSaveable(existing?.id) { mutableStateOf(existing?.borrowerName.orEmpty()) }
    var amount by rememberSaveable(existing?.id) { mutableStateOf(existing?.amountMinor?.let { (it / 100.0).toString() }.orEmpty()) }
    var currency by rememberSaveable(existing?.id) { mutableStateOf(existing?.currency ?: defaultCurrency) }
    var lentAt by rememberSaveable(existing?.id) { mutableStateOf(existing?.lentAt?.let(::formatInputDate) ?: LocalDate.now().toString()) }
    var returnDate by rememberSaveable(existing?.id) { mutableStateOf(existing?.returnDate?.let(::formatInputDate) ?: LocalDate.now().toString()) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var returned by rememberSaveable(existing?.id) { mutableStateOf(existing?.isReturned ?: false) }
    var error by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Money lent" else "Edit money lent") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(borrower, { borrower = it }, label = { Text("Borrower name") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                LabelledDropdown("Currency", currency, CurrencyConverter.currencyOptions, { currency = it })
                OutlinedTextField(lentAt, { lentAt = it }, label = { Text("Lent date") }, supportingText = { Text("yyyy-MM-dd") }, singleLine = true)
                OutlinedTextField(returnDate, { returnDate = it }, label = { Text("Return date") }, supportingText = { Text("yyyy-MM-dd") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Note") })
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Returned")
                    Switch(checked = returned, onCheckedChange = { returned = it })
                }
                if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val lent = parseInputDate(lentAt)
                    val due = parseInputDate(returnDate)
                    val amountMinor = MoneyFormatter.parseAmountMinor(amount)
                    when {
                        borrower.isBlank() -> error = "Enter borrower name"
                        amountMinor <= 0L -> error = "Enter an amount"
                        lent == null || due == null -> error = "Use date format yyyy-MM-dd"
                        else -> onSave(borrower, amountMinor, currency, lent, due, note, returned)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun formatInputDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toString()

private fun parseInputDate(value: String): Long? =
    runCatching {
        LocalDate.parse(value.trim()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }.getOrNull()
