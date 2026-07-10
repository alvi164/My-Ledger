package com.example.myledger.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.myledger.domain.model.TransactionType
import com.example.myledger.ui.assets.AssetsScreen
import com.example.myledger.ui.budgets.BudgetsScreen
import com.example.myledger.ui.dashboard.DashboardScreen
import com.example.myledger.ui.reports.ReportsScreen
import com.example.myledger.ui.settings.SettingsScreen
import com.example.myledger.ui.transactions.TransactionDetailScreen
import com.example.myledger.ui.transactions.TransactionFormScreen
import com.example.myledger.ui.transactions.TransactionsScreen
import kotlinx.coroutines.launch

private sealed class Destination(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    data object Dashboard : Destination("dashboard", "Dashboard", Icons.Default.Dashboard)
    data object Transactions : Destination("transactions", "Transactions", Icons.AutoMirrored.Filled.ReceiptLong)
    data object Assets : Destination("assets", "Assets", Icons.Default.AccountBalance)
    data object Budgets : Destination("budgets", "Budgets", Icons.Default.Savings)
    data object Reports : Destination("reports", "Reports", Icons.Default.Assessment)
    data object Settings : Destination("settings", "Settings", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyLedgerRoot(
    navController: NavHostController = rememberNavController(),
    mainViewModel: MainViewModel = hiltViewModel(),
) {
    LaunchedEffect(mainViewModel) {
        // Touching the ViewModel starts seeding and recurring reconciliation.
    }
    val destinations = listOf(
        Destination.Dashboard,
        Destination.Transactions,
        Destination.Assets,
        Destination.Budgets,
        Destination.Reports,
        Destination.Settings,
    )
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()
    val currentDestination = destinations.firstOrNull { currentRoute.startsWith(it.route) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTo(destination: Destination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(16.dp))
                Text("My Ledger", modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp))
                destinations.forEach { destination ->
                    NavigationDrawerItem(
                        selected = currentRoute.startsWith(destination.route),
                        onClick = {
                            navigateTo(destination)
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = { Text(destination.label) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(currentDestination?.label ?: "My Ledger") },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Open navigation")
                        }
                    },
                )
            },
        ) { padding ->
            LedgerNavHost(navController = navController, padding = padding)
        }
    }
}

@Composable
private fun LedgerNavHost(
    navController: NavHostController,
    padding: PaddingValues,
) {
    NavHost(
        navController = navController,
        startDestination = Destination.Dashboard.route,
        modifier = Modifier.padding(padding),
    ) {
        composable(Destination.Dashboard.route) {
            DashboardScreen(
                onAddTransaction = { type -> navController.navigate("transaction/add?type=${type.name}") },
                onOpenTransactions = { navController.navigate(Destination.Transactions.route) },
            )
        }
        composable(Destination.Transactions.route) {
            TransactionsScreen(
                onAdd = { navController.navigate("transaction/add?type=${TransactionType.EXPENSE.name}") },
                onOpen = { id -> navController.navigate("transaction/detail/$id") },
            )
        }
        composable(
            route = "transaction/add?type={type}",
            arguments = listOf(navArgument("type") { defaultValue = TransactionType.EXPENSE.name }),
        ) { entry ->
            val type = runCatching { TransactionType.valueOf(entry.arguments?.getString("type").orEmpty()) }
                .getOrDefault(TransactionType.EXPENSE)
            TransactionFormScreen(
                transactionId = 0,
                initialType = type,
                onDone = { navController.popBackStack() },
            )
        }
        composable(
            route = "transaction/edit/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            TransactionFormScreen(
                transactionId = entry.arguments?.getLong("id") ?: 0L,
                initialType = TransactionType.EXPENSE,
                onDone = { navController.popBackStack() },
            )
        }
        composable(
            route = "transaction/detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            TransactionDetailScreen(
                transactionId = id,
                onEdit = { navController.navigate("transaction/edit/$id") },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Destination.Assets.route) { AssetsScreen() }
        composable(Destination.Budgets.route) { BudgetsScreen() }
        composable(Destination.Reports.route) { ReportsScreen() }
        composable(Destination.Settings.route) { SettingsScreen() }
    }
}
