package com.example.myledger.ui.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myledger.core.design.BudgetProgressBar
import com.example.myledger.core.design.EmptyState
import com.example.myledger.core.design.LabelledDropdown
import com.example.myledger.core.util.MoneyFormatter
import java.time.format.TextStyle

@Composable
fun BudgetsScreen(
    viewModel: BudgetsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var editingBudget by androidx.compose.runtime.remember { mutableStateOf<BudgetUi?>(null) }

    LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Budgets", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::previousMonth) { Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month") }
                Text(
                    "${state.month.month.getDisplayName(TextStyle.FULL, locale)} ${state.month.year}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = viewModel::nextMonth) { Icon(Icons.Default.ChevronRight, contentDescription = "Next month") }
            }
        }
        item {
            Button(onClick = { editingBudget = BudgetUi(0, state.expenseCategories.firstOrNull()?.id ?: 0L, "", 0, com.example.myledger.domain.calculation.FinanceCalculator.budgetProgress(0, 0, 80), 80) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Add monthly budget")
            }
        }
        if (state.budgets.isEmpty()) {
            item { EmptyState("Set category budgets to see monthly progress and warnings.") }
        } else {
            items(state.budgets.size, key = { state.budgets[it].id }) { index ->
                val budget = state.budgets[index]
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(budget.categoryName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${MoneyFormatter.format(budget.progress.usedMinor, state.defaultCurrency, locale)} used of ${MoneyFormatter.format(budget.amountMinor, state.defaultCurrency, locale)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row {
                                IconButton(onClick = { editingBudget = budget }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit budget")
                                }
                                IconButton(onClick = { viewModel.deleteBudget(budget.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete budget")
                                }
                            }
                        }
                        BudgetProgressBar(
                            progress = (budget.progress.usedPercent / 100.0).toFloat(),
                            overBudget = budget.progress.isOverBudget,
                        )
                        Text(
                            text = if (budget.progress.isOverBudget) {
                                "Over by ${MoneyFormatter.format(-budget.progress.remainingMinor, state.defaultCurrency, locale)}"
                            } else {
                                "${MoneyFormatter.format(budget.progress.remainingMinor, state.defaultCurrency, locale)} remaining"
                            },
                            color = if (budget.progress.isOverBudget || budget.progress.isNearLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    editingBudget?.let { budget ->
        BudgetDialog(
            existing = budget.takeIf { it.id != 0L },
            categories = state.expenseCategories.map { it.id.toString() to it.name },
            onDismiss = { editingBudget = null },
            onSave = { categoryId, amount, threshold ->
                viewModel.saveBudget(budget.id, categoryId, amount, threshold)
                editingBudget = null
            },
        )
    }
}

@Composable
private fun BudgetDialog(
    existing: BudgetUi?,
    categories: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Int) -> Unit,
) {
    var categoryId by rememberSaveable(existing?.id, categories) { mutableStateOf(existing?.categoryId?.toString() ?: categories.firstOrNull()?.first ?: "0") }
    var amount by rememberSaveable(existing?.id) { mutableStateOf(existing?.amountMinor?.let { (it / 100.0).toString() }.orEmpty()) }
    var threshold by rememberSaveable(existing?.id) { mutableStateOf(existing?.thresholdPercent?.toString() ?: "80") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Monthly budget" else "Edit budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (categories.isEmpty()) {
                    Text("Add an expense category first.")
                } else {
                    LabelledDropdown("Category", categoryId, categories, { categoryId = it })
                    OutlinedTextField(amount, { amount = it }, label = { Text("Budget amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(threshold, { threshold = it.filter(Char::isDigit).take(3) }, label = { Text("Alert threshold %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val category = categoryId.toLongOrNull() ?: return@TextButton
                    onSave(category, MoneyFormatter.parseAmountMinor(amount), threshold.toIntOrNull() ?: 80)
                },
                enabled = categories.isNotEmpty(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
