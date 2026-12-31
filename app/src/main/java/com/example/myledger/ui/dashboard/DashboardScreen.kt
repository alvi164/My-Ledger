package com.example.myledger.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myledger.core.design.BarChart
import com.example.myledger.core.design.ChartItem
import com.example.myledger.core.design.EmptyState
import com.example.myledger.core.design.MetricCard
import com.example.myledger.core.design.SectionHeader
import com.example.myledger.core.design.TrendLineChart
import com.example.myledger.core.util.MoneyFormatter
import com.example.myledger.domain.model.TransactionType

@Composable
fun DashboardScreen(
    onAddTransaction: (TransactionType) -> Unit,
    onOpenTransactions: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        Color(0xFFB44747),
        Color(0xFF6D5ACF),
        Color(0xFF00838F),
    )

    LazyColumn(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("My Ledger", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Private offline finance tracker", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AssistChip(onClick = onOpenTransactions, label = { Text("Ledger") })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onAddTransaction(TransactionType.INCOME) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Income")
                }
                OutlinedButton(onClick = { onAddTransaction(TransactionType.EXPENSE) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Expense")
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Today income", MoneyFormatter.format(state.todayIncomeMinor, state.currency, locale), Modifier.weight(1f))
                    MetricCard("Today spending", MoneyFormatter.format(state.todayExpenseMinor, state.currency, locale), Modifier.weight(1f), alert = state.todayExpenseMinor > state.todayIncomeMinor && state.todayIncomeMinor > 0)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Month income", MoneyFormatter.format(state.monthIncomeMinor, state.currency, locale), Modifier.weight(1f))
                    MetricCard("Month spending", MoneyFormatter.format(state.monthExpenseMinor, state.currency, locale), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Balance", MoneyFormatter.format(state.currentBalanceMinor, state.currency, locale), Modifier.weight(1f))
                    MetricCard("Savings rate", "${state.savingsRate.toInt()}%", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Assets", MoneyFormatter.format(state.totalAssetsMinor, state.currency, locale), Modifier.weight(1f))
                    MetricCard("Liabilities", MoneyFormatter.format(state.totalLiabilitiesMinor, state.currency, locale), Modifier.weight(1f))
                }
                MetricCard("Net worth", MoneyFormatter.format(state.netWorthMinor, state.currency, locale), Modifier.fillMaxWidth())
            }
        }
        item {
            SectionHeader("Charts preview")
            Spacer(Modifier.height(8.dp))
            TrendLineChart(values = state.dailySpendingTrend)
            Spacer(Modifier.height(10.dp))
            BarChart(
                items = state.categorySpending.mapIndexed { index, item ->
                    ChartItem(item.first, item.second, palette[index % palette.size])
                },
            )
        }
        item {
            SectionHeader(
                title = "Recent transactions",
                action = {
                    IconButton(onClick = onOpenTransactions) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open transactions")
                    }
                },
            )
        }
        if (state.recentTransactions.isEmpty()) {
            item { EmptyState("Add your first income or expense to start tracking.") }
        } else {
            items(state.recentTransactions, key = { it.id }) { transaction ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(transaction.title, style = MaterialTheme.typography.titleMedium)
                            Text(transaction.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = (if (transaction.type == TransactionType.INCOME) "+" else "-") + MoneyFormatter.format(transaction.amountMinor, transaction.currency, locale),
                            color = if (transaction.type == TransactionType.INCOME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
