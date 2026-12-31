package com.example.myledger.ui.transactions

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myledger.core.design.EmptyState
import com.example.myledger.core.design.LabelledDropdown
import com.example.myledger.core.util.CurrencyConverter
import com.example.myledger.core.util.MoneyFormatter
import com.example.myledger.core.util.TagUtils
import com.example.myledger.core.util.TimeUtils
import com.example.myledger.core.util.UriListUtils
import com.example.myledger.domain.model.CategoryType
import com.example.myledger.domain.model.RecurrenceFrequency
import com.example.myledger.domain.model.TransactionType
import com.example.myledger.domain.model.label
import kotlinx.coroutines.flow.flowOf

@Composable
fun TransactionsScreen(
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: TransactionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCategoryDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = "Add transaction")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Transactions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = state.filters.query,
                onValueChange = viewModel::setQuery,
                label = { Text("Search") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = state.filters.type == null, onClick = { viewModel.setType(null) }, label = { Text("All") })
                FilterChip(selected = state.filters.type == TransactionType.INCOME, onClick = { viewModel.setType(TransactionType.INCOME) }, label = { Text("Income") })
                FilterChip(selected = state.filters.type == TransactionType.EXPENSE, onClick = { viewModel.setType(TransactionType.EXPENSE) }, label = { Text("Expense") })
                FilterChip(selected = state.filters.period == "TODAY", onClick = { viewModel.setPeriod(if (state.filters.period == "TODAY") "ALL" else "TODAY") }, label = { Text("Today") })
                FilterChip(selected = state.filters.period == "THIS_MONTH", onClick = { viewModel.setPeriod(if (state.filters.period == "THIS_MONTH") "ALL" else "THIS_MONTH") }, label = { Text("Month") })
                FilterChip(selected = state.filters.period == "THIS_YEAR", onClick = { viewModel.setPeriod(if (state.filters.period == "THIS_YEAR") "ALL" else "THIS_YEAR") }, label = { Text("Year") })
                TextButton(onClick = viewModel::clearFilters) { Text("Clear") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LabelledDropdown(
                    label = "Category",
                    selected = state.filters.categoryId?.toString() ?: "0",
                    options = listOf("0" to "All categories") + state.categories.map { it.id.toString() to it.name },
                    onSelected = { viewModel.setCategory(it.toLongOrNull()?.takeUnless { id -> id == 0L }) },
                    modifier = Modifier.weight(1f),
                )
                LabelledDropdown(
                    label = "Account",
                    selected = state.filters.accountId?.toString() ?: "0",
                    options = listOf("0" to "All accounts") + state.accounts.map { it.id.toString() to it.name },
                    onSelected = { viewModel.setAccount(it.toLongOrNull()?.takeUnless { id -> id == 0L }) },
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = state.filters.tag,
                onValueChange = viewModel::setTag,
                label = { Text("Tag filter") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showCategoryDialog = true }) {
                    Text("Manage categories")
                }
            }
            if (state.transactions.isEmpty()) {
                EmptyState("No transactions match these filters.")
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.transactions.size, key = { state.transactions[it].id }) { index ->
                        TransactionRow(state.transactions[index], onOpen)
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        CategoryManagerDialog(
            categories = state.categories,
            onDismiss = { showCategoryDialog = false },
            onSave = viewModel::saveCategory,
            onDelete = viewModel::deleteCustomCategory,
            onMove = viewModel::moveCategory,
        )
    }
}

@Composable
private fun TransactionRow(row: TransactionRowUi, onOpen: (Long) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(row.id) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(row.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (row.note.isNotBlank()) {
                    Text(row.note, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (row.receiptPhotoCount > 0) {
                    Text("${row.receiptPhotoCount} receipt photo(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                text = (if (row.type == TransactionType.INCOME) "+" else "-") + MoneyFormatter.format(row.amountMinor, row.currency, locale),
                color = if (row.type == TransactionType.INCOME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun TransactionFormScreen(
    transactionId: Long,
    initialType: TransactionType,
    onDone: () -> Unit,
    viewModel: TransactionViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val existingFlow = remember(transactionId) {
        if (transactionId == 0L) flowOf(null) else viewModel.observeTransaction(transactionId)
    }
    val existing by existingFlow.collectAsStateWithLifecycle(initialValue = null)
    var initialized by rememberSaveable(transactionId) { mutableStateOf(transactionId == 0L) }
    var typeName by rememberSaveable { mutableStateOf(initialType.name) }
    var amount by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf(state.defaultCurrency) }
    var categoryId by rememberSaveable { mutableStateOf("0") }
    var accountId by rememberSaveable { mutableStateOf("0") }
    var dateText by rememberSaveable { mutableStateOf(TimeUtils.formatDateTime(TimeUtils.now())) }
    var note by rememberSaveable { mutableStateOf("") }
    var tags by rememberSaveable { mutableStateOf("") }
    var receiptPhotoUris by rememberSaveable { mutableStateOf("") }
    var recurring by rememberSaveable { mutableStateOf(false) }
    var frequency by rememberSaveable { mutableStateOf(RecurrenceFrequency.MONTHLY.name) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        val existingUris = UriListUtils.fromStored(receiptPhotoUris)
        val newUris = uris.map { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            uri.toString()
        }
        receiptPhotoUris = UriListUtils.toStored(existingUris + newUris)
    }

    LaunchedEffect(state.defaultCurrency) {
        if (currency.isBlank()) currency = state.defaultCurrency
    }

    LaunchedEffect(existing?.id) {
        val transaction = existing
        if (transaction != null && !initialized) {
            typeName = transaction.type
            amount = (transaction.amountMinor / 100.0).toString()
            currency = transaction.currency
            categoryId = transaction.categoryId?.toString() ?: "0"
            accountId = transaction.accountId?.toString() ?: "0"
            dateText = TimeUtils.formatDateTime(transaction.dateTime)
            note = transaction.note
            tags = transaction.tags
            receiptPhotoUris = transaction.receiptPhotoUris
            initialized = true
        }
    }

    val type = runCatching { TransactionType.valueOf(typeName) }.getOrDefault(initialType)
    val categoryType = if (type == TransactionType.INCOME) CategoryType.INCOME.name else CategoryType.EXPENSE.name
    val categoryOptions = listOf("0" to "No category") + state.categories.filter { it.type == categoryType }.map { it.id.toString() to it.name }
    val accountOptions = listOf("0" to "No account") + state.accounts.map { it.id.toString() to it.name }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text(if (transactionId == 0L) "Add transaction" else "Edit transaction", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(selected = type == TransactionType.INCOME, onClick = { typeName = TransactionType.INCOME.name; categoryId = "0" }, label = { Text("Income") })
                FilterChip(selected = type == TransactionType.EXPENSE, onClick = { typeName = TransactionType.EXPENSE.name; categoryId = "0" }, label = { Text("Expense") })
            }
        }
        item {
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LabelledDropdown("Currency", currency, CurrencyConverter.currencyOptions, { currency = it }, Modifier.weight(0.8f))
                LabelledDropdown("Category", categoryId, categoryOptions, { categoryId = it }, Modifier.weight(1.2f))
            }
        }
        item {
            LabelledDropdown("Account / asset", accountId, accountOptions, { accountId = it }, Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it },
                label = { Text("Date and time") },
                singleLine = true,
                supportingText = { Text("yyyy-MM-dd HH:mm") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Tags") },
                supportingText = { Text("Comma separated") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (type == TransactionType.EXPENSE) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Receipt photos")
                        OutlinedButton(onClick = { receiptPicker.launch(arrayOf("image/*")) }) {
                            Text("Attach")
                        }
                    }
                    val receipts = UriListUtils.fromStored(receiptPhotoUris)
                    if (receipts.isEmpty()) {
                        Text("No receipt attached", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        receipts.forEachIndexed { index, _ ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Receipt ${index + 1}", style = MaterialTheme.typography.bodySmall)
                                TextButton(
                                    onClick = {
                                        receiptPhotoUris = UriListUtils.toStored(receipts.filterIndexed { receiptIndex, _ -> receiptIndex != index })
                                    },
                                ) { Text("Remove") }
                            }
                        }
                    }
                }
            }
        }
        if (transactionId == 0L) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Recurring transaction")
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
            }
            if (recurring) {
                item {
                    LabelledDropdown(
                        label = "Frequency",
                        selected = frequency,
                        options = RecurrenceFrequency.entries.map { it.name to it.label() },
                        onSelected = { frequency = it },
                    )
                }
            }
        }
        if (error != null) {
            item { Text(error.orEmpty(), color = MaterialTheme.colorScheme.error) }
        }
        item {
            Button(
                onClick = {
                    val parsedDate = TimeUtils.parseDateTime(dateText)
                    val amountMinor = MoneyFormatter.parseAmountMinor(amount)
                    if (amountMinor <= 0L) {
                        error = "Enter an amount greater than zero"
                        return@Button
                    }
                    if (parsedDate == null) {
                        error = "Use date format yyyy-MM-dd HH:mm"
                        return@Button
                    }
                    viewModel.saveTransaction(
                        id = transactionId,
                        type = type,
                        amountMinor = amountMinor,
                        currency = currency,
                        categoryId = categoryId.toLongOrNull()?.takeUnless { it == 0L },
                        accountId = accountId.toLongOrNull()?.takeUnless { it == 0L },
                        dateTime = parsedDate,
                        note = note,
                        tags = TagUtils.fromCsv(tags),
                        receiptPhotoUris = UriListUtils.fromStored(receiptPhotoUris),
                        recurringFrequency = if (recurring) RecurrenceFrequency.valueOf(frequency) else null,
                        onSaved = onDone,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save")
            }
        }
    }
}

@Composable
fun TransactionDetailScreen(
    transactionId: Long,
    onEdit: () -> Unit,
    onBack: () -> Unit,
    viewModel: TransactionViewModel = hiltViewModel(),
) {
    val transaction by viewModel.observeTransaction(transactionId).collectAsStateWithLifecycle(initialValue = null)
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val row = transaction

    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Transaction detail", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Row {
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
            }
        }
        if (row == null) {
            EmptyState("Transaction not found.")
        } else {
            val type = runCatching { TransactionType.valueOf(row.type) }.getOrDefault(TransactionType.EXPENSE)
            Text(row.categoryNameSnapshot.ifBlank { type.label() }, style = MaterialTheme.typography.titleLarge)
            Text(
                (if (type == TransactionType.INCOME) "+" else "-") + MoneyFormatter.format(row.amountMinor, row.currency, locale),
                style = MaterialTheme.typography.headlineMedium,
                color = if (type == TransactionType.INCOME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Text("Account: ${row.accountNameSnapshot.ifBlank { "None" }}")
            Text("Date: ${TimeUtils.formatDateTime(row.dateTime)}")
            Text("Tags: ${row.tags.ifBlank { "None" }}")
            Text("Recurring: ${if (row.isRecurring) "Yes" else "No"}")
            val receipts = UriListUtils.fromStored(row.receiptPhotoUris)
            Text("Receipt photos: ${receipts.size}")
            receipts.forEachIndexed { index, uri ->
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                ) {
                    Text("Open receipt ${index + 1}")
                }
            }
            if (row.note.isNotBlank()) Text(row.note)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete transaction?") },
            text = { Text("This removes the transaction from local storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransaction(transactionId, onBack)
                        confirmDelete = false
                    },
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CategoryManagerDialog(
    categories: List<com.example.myledger.data.local.entity.CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (Long, String, CategoryType) -> Unit,
    onDelete: (Long) -> Unit,
    onMove: (Long, Int) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(CategoryType.EXPENSE.name) }
    var editingId by rememberSaveable { mutableStateOf(0L) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Categories") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == CategoryType.INCOME.name, onClick = { type = CategoryType.INCOME.name }, label = { Text("Income") })
                    FilterChip(selected = type == CategoryType.EXPENSE.name, onClick = { type = CategoryType.EXPENSE.name }, label = { Text("Expense") })
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("New category") })
                androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories.size, key = { categories[it].id }) { index ->
                        val category = categories[index]
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${category.name} (${category.type.lowercase(java.util.Locale.ROOT)})", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { onMove(category.id, -1) }) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up")
                            }
                            IconButton(onClick = { onMove(category.id, 1) }) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down")
                            }
                            IconButton(
                                onClick = {
                                    editingId = category.id
                                    name = category.name
                                    type = category.type
                                },
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit category")
                            }
                            if (!category.isDefault) {
                                IconButton(onClick = { onDelete(category.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete category")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(editingId, name, CategoryType.valueOf(type))
                        name = ""
                        editingId = 0L
                    }
                },
            ) { Text(if (editingId == 0L) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
