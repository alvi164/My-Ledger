package com.example.myledger.ui.reports

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myledger.core.design.BarChart
import com.example.myledger.core.design.ChartItem
import com.example.myledger.core.design.DonutChart
import com.example.myledger.core.design.MetricCard
import com.example.myledger.core.design.SectionHeader
import com.example.myledger.core.design.TrendLineChart
import com.example.myledger.core.util.MoneyFormatter
import com.example.myledger.core.util.TimeUtils
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel = hiltViewModel(),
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
    var customStart by rememberSaveable { mutableStateOf(LocalDate.now().withDayOfMonth(1).toString()) }
    var customEnd by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var customError by rememberSaveable { mutableStateOf<String?>(null) }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("Reports", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReportRange.entries.forEach { range ->
                    FilterChip(
                        selected = state.range == range,
                        onClick = { viewModel.setRange(range) },
                        label = { Text(range.name.lowercase(java.util.Locale.ROOT).replace("_", " ")) },
                    )
                }
            }
        }
        if (state.range == ReportRange.CUSTOM) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            customStart,
                            { customStart = it },
                            label = { Text("Start date") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            customEnd,
                            { customEnd = it },
                            label = { Text("End date") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            singleLine = true,
                        )
                    }
                    Button(
                        onClick = {
                            val zone = ZoneId.systemDefault()
                            val start = runCatching { LocalDate.parse(customStart).atStartOfDay(zone).toInstant().toEpochMilli() }.getOrNull()
                            val end = runCatching { LocalDate.parse(customEnd).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() }.getOrNull()
                            if (start == null || end == null || end <= start) {
                                customError = "Use dates like 2026-07-09"
                            } else {
                                customError = null
                                viewModel.setCustomRange(start, end)
                            }
                        },
                    ) { Text("Apply custom range") }
                    if (customError != null) Text(customError.orEmpty(), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard("Income", MoneyFormatter.format(state.incomeMinor, state.currency, locale), Modifier.weight(1f))
                MetricCard("Spending", MoneyFormatter.format(state.expenseMinor, state.currency, locale), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard("Savings rate", "${state.savingsRate.toInt()}%", Modifier.weight(1f))
                MetricCard("Net worth", MoneyFormatter.format(state.netWorthMinor, state.currency, locale), Modifier.weight(1f))
            }
        }
        item {
            SectionHeader("Income vs expense")
            Spacer(Modifier.height(8.dp))
            BarChart(
                items = state.incomeExpenseBars.mapIndexed { index, item ->
                    ChartItem(item.first, item.second, palette[index % palette.size])
                },
            )
        }
        item {
            SectionHeader("Spending by category")
            Spacer(Modifier.height(8.dp))
            DonutChart(
                items = state.spendingByCategory.mapIndexed { index, item ->
                    ChartItem(item.first, item.second, palette[index % palette.size])
                },
            )
        }
        item {
            SectionHeader("Income by category")
            Spacer(Modifier.height(8.dp))
            BarChart(
                items = state.incomeByCategory.mapIndexed { index, item ->
                    ChartItem(item.first, item.second, palette[index % palette.size])
                },
            )
        }
        item {
            SectionHeader("Daily spending trend")
            Spacer(Modifier.height(8.dp))
            TrendLineChart(values = state.dailySpendingTrend)
        }
        item {
            SectionHeader("Asset allocation")
            Spacer(Modifier.height(8.dp))
            DonutChart(
                items = state.assetAllocation.mapIndexed { index, item ->
                    ChartItem(item.first, item.second, palette[index % palette.size])
                },
            )
        }
        item {
            SectionHeader("Monthly savings rate")
            Spacer(Modifier.height(8.dp))
            BarChart(
                items = state.monthlySavingsRate.mapIndexed { index, item ->
                    ChartItem(item.first, item.second, palette[index % palette.size])
                },
            )
        }
    }
}
