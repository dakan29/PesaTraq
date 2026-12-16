package ke.pesatrack.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.annotation.DrawableRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import java.math.BigDecimal
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ke.pesatrack.app.R
import ke.pesatrack.app.BuildConfig
import ke.pesatrack.app.data.backup.EncryptedTransactionBackup
import ke.pesatrack.app.data.backup.BackupSnapshot
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.AlertStateEntity
import ke.pesatrack.app.data.db.BudgetEntity
import ke.pesatrack.app.data.db.CategoryEntity
import ke.pesatrack.app.data.db.CategorySpend
import ke.pesatrack.app.data.db.DebtEntity
import ke.pesatrack.app.data.db.FreedomProfileEntity
import ke.pesatrack.app.data.db.IncomeDocumentEntity
import ke.pesatrack.app.data.db.IncomeEntryEntity
import ke.pesatrack.app.data.db.MerchantRuleEntity
import ke.pesatrack.app.data.db.PeriodSummary
import ke.pesatrack.app.data.db.RecurringItemEntity
import ke.pesatrack.app.data.db.SavingsGoalEntity
import ke.pesatrack.app.data.db.GoalContributionEntity
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.data.planning.FinancePlanner
import ke.pesatrack.app.data.planning.IncomeSource
import ke.pesatrack.app.data.planning.PlannerSnapshot
import ke.pesatrack.app.data.alerts.AlertNotifications
import ke.pesatrack.app.domain.MatchType
import ke.pesatrack.app.domain.RuleOrigin
import ke.pesatrack.app.data.settings.ThemeState
import ke.pesatrack.app.data.sms.SenderAllowlist
import ke.pesatrack.app.data.sms.BudgetNotifications
import ke.pesatrack.app.data.sms.OnboardingState
import ke.pesatrack.app.data.sms.SmsImportCoordinator
import ke.pesatrack.app.data.sms.SmsMessageStore
import ke.pesatrack.app.data.sms.SmsReader
import ke.pesatrack.app.data.sms.ImportState
import ke.pesatrack.app.data.update.UpdateChecker
import ke.pesatrack.app.data.update.UpdateCheckResult
import ke.pesatrack.app.data.update.UpdateInfo
import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.CalendarDateRange
import ke.pesatrack.app.domain.CalendarDateRanges
import ke.pesatrack.app.domain.RecurringDetector
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import ke.pesatrack.app.domain.Wallet
import ke.pesatrack.app.domain.WalletBalance
import ke.pesatrack.app.domain.WalletSnapshot
import ke.pesatrack.app.domain.walletOf
import ke.pesatrack.app.ui.theme.spacing
import java.util.UUID

private data class Tab(
    val route: String,
    val label: Int,
    @DrawableRes val iconRes: Int,
    val navLabel: Int = label
)

internal data class HomeData(
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val monthTransactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val summary: PeriodSummary = PeriodSummary(0, 0, 0),
    val categorySpending: List<CategorySpend> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val recurring: List<RecurringItemEntity> = emptyList(),
    val recurringCurrencies: Map<String, String> = emptyMap(),
    val wallet: WalletSnapshot = WalletSnapshot(),
    val planner: PlannerSnapshot? = null,
    val incomeEntries: List<IncomeEntryEntity> = emptyList(),
    val incomeDocuments: List<IncomeDocumentEntity> = emptyList()
) {
    val expensesByCategory = categorySpending.associate { it.categoryId to it.totalCents }
}

private enum class InsightsPeriod {
    CURRENT_MONTH,
    PREVIOUS_MONTH,
    CUSTOM
}

private enum class CalendarDateTarget {
    START,
    END
}

@Composable
fun PesaTrackRoot(
    database: AppDatabase,
    smsReader: SmsReader,
    smsMessageStore: SmsMessageStore,
    senderAllowlist: SenderAllowlist,
    budgetNotifications: BudgetNotifications,
    alertNotifications: AlertNotifications,
    importState: ImportState,
    themeState: ThemeState,
    darkTheme: Boolean
) {
    val navController = rememberNavController()
    val tabs = listOf(
        Tab("home", R.string.tab_home, R.drawable.ic_home),
        Tab("freedom", R.string.freedom_title, R.drawable.ic_freedom, R.string.tab_freedom),
        Tab("transactions", R.string.tab_transactions, R.drawable.ic_swap_horiz, R.string.tab_activity),
        Tab("budgets", R.string.tab_budgets, R.drawable.ic_wallet),
        Tab("insights", R.string.tab_insights, R.drawable.ic_analytics),
        Tab("settings", R.string.tab_settings, R.drawable.ic_settings)
    )
    val backStack by navController.currentBackStackEntryAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf(HomeData()) }
    var loading by remember { mutableStateOf(true) }
    var importing by remember { mutableStateOf(false) }
    var importProcessed by remember { mutableIntStateOf(0) }
    var importTotal by remember { mutableIntStateOf(0) }
    var refreshToken by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val onboardingState = remember(context) { OnboardingState(context) }
    var onboardingComplete by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(onboardingState) {
        onboardingComplete = onboardingState.isComplete()
    }

    val updateChecker = remember(context) { UpdateChecker(context) }
    var startupUpdate by remember { mutableStateOf<UpdateInfo?>(null) }

    // Check once per launch. Failures stay silent so the app remains usable offline.
    LaunchedEffect(updateChecker) {
        val result = updateChecker.check()
        if (result is UpdateCheckResult.Available && !updateChecker.isDeclined(result.info.versionCode)) {
            startupUpdate = result.info
        }
    }

    LaunchedEffect(refreshToken) {
        loading = true
        try {
            // Room queries and recurring detection are blocking, so keep the main thread
            // free for composition while the dashboard is rebuilt.
            data = withContext(Dispatchers.IO) {
                val (start, end) = currentMonthRange()
                val categories = database.categoryDao().all()
                val candidates = database.transactionDao().recurringCandidates()
                RecurringDetector.detect(candidates, categories).forEach { detected ->
                    val existing = database.recurringItemDao().byCounterpartyKey(detected.counterpartyKey)
                    database.recurringItemDao().save(detected.copy(id = existing?.id ?: 0))
                }
                // Stored items may predate the narrower Subscriptions/Utilities rule, so
                // filter them here as well as during detection.
                val recurringCategoryIds = categories
                    .filter { RecurringDetector.isRecurringCategory(it) }
                    .mapTo(hashSetOf()) { it.id }
                HomeData(
                    recentTransactions = database.transactionDao().recentVisible(5),
                    monthTransactions = database.transactionDao().visibleByRange(start, end),
                    categories = categories,
                    summary = database.transactionDao().summary(start, end),
                    categorySpending = database.transactionDao().expenseTotalsByCategory(start, end),
                    budgets = database.budgetDao().all(),
                    goals = database.savingsGoalDao().all(),
                    recurring = database.recurringItemDao().active()
                        .filter { it.categoryId in recurringCategoryIds },
                    recurringCurrencies = candidates.associate { it.counterpartyKey to it.currency },
                    wallet = WalletBalance.compute(database.transactionDao().walletBalanceRows()),
                    planner = FinancePlanner.load(database),
                    incomeEntries = database.incomeDao().all(),
                    incomeDocuments = database.incomeDao().documents()
                )
            }
        } catch (error: Exception) {
            Log.e("PesaTrack", "Failed to load dashboard data", error)
            snackbar.showSnackbar(context.getString(R.string.load_data_failed))
        } finally {
            loading = false
        }
    }

    fun importMessages() {
        if (importing) return
        scope.launch {
            importing = true
            importProcessed = 0
            importTotal = 0
            try {
                val summary = SmsImportCoordinator(smsReader, smsMessageStore).import(afterDate = null) {
                        processed, total ->
                    withContext(Dispatchers.Main) {
                        importProcessed = processed
                        importTotal = total
                    }
                }
                summary.latestMessageDate?.let { importState.saveLastImportedSmsDate(it) }
                refreshToken++
                try {
                    budgetNotifications.notifyExceededBudgetsThisMonth(database)
                } catch (error: Exception) {
                    Log.e("PesaTrack", "Could not check budget notifications", error)
                }
                try {
                    alertNotifications.notifyActive(database)
                } catch (error: Exception) {
                    Log.e("PesaTrack", "Could not check money alerts", error)
                }
                snackbar.showSnackbar(context.getString(R.string.import_complete, summary.processed, summary.total))
            } catch (error: SecurityException) {
                snackbar.showSnackbar(context.getString(R.string.import_permission_error))
            } catch (error: Exception) {
                Log.e("PesaTrack", "SMS import failed", error)
                snackbar.showSnackbar(context.getString(R.string.import_failed, error.localizedMessage ?: error.javaClass.simpleName))
            } finally {
                importing = false
            }
        }
    }

    val smsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted[Manifest.permission.READ_SMS] == true) importMessages()
        else scope.launch { snackbar.showSnackbar(context.getString(R.string.import_permission_error)) }
    }

    fun requestSmsImport() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) {
            importMessages()
        } else {
            smsPermission.launch(
                arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
            )
        }
    }

    if (onboardingComplete != true) {
        if (onboardingComplete == false) {
            OnboardingScreen(
                onContinue = {
                    scope.launch {
                        onboardingState.complete()
                        onboardingComplete = true
                    }
                }
            )
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                CenterProgress()
            }
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = backStack?.destination.isOnRoute(tab.route),
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                painterResource(tab.iconRes),
                                contentDescription = stringResource(tab.label)
                            )
                        },
                        label = {
                            Text(
                                stringResource(tab.navLabel),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") {
                HomeScreen(
                    data = data,
                    loading = loading,
                    importing = importing,
                    importProcessed = importProcessed,
                    importTotal = importTotal,
                    onImport = ::requestSmsImport,
                    onIncome = { navController.navigate("income") },
                    onWallets = { navController.navigate("wallets") },
                    onTransactions = { navController.navigate("transactions") }
                )
            }
            composable("income") {
                IncomeOverviewScreen(
                    data = data,
                    loading = loading,
                    database = database,
                    snackbar = snackbar,
                    scope = scope,
                    onBack = { navController.popBackStack() },
                    onImport = { navController.navigate("income_import") },
                    onFreedom = { navController.navigate("freedom") },
                    onAlerts = { navController.navigate("alerts") },
                    onDocuments = { navController.navigate("documents") },
                    onRefresh = { refreshToken++ }
                )
            }
            composable("income_import") {
                IncomeImportScreen(
                    database = database,
                    snackbar = snackbar,
                    scope = scope,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        refreshToken++
                        navController.popBackStack()
                    }
                )
            }
            composable("freedom") {
                FreedomDashboardScreen(
                    data = data,
                    database = database,
                    snackbar = snackbar,
                    scope = scope,
                    asTab = true,
                    onBack = { navController.popBackStack() },
                    onSetup = { navController.navigate("freedom_setup") },
                    onWhatIf = { navController.navigate("freedom_whatif") },
                    onAlerts = { navController.navigate("alerts") },
                    onRefresh = { refreshToken++ }
                )
            }
            composable("freedom_setup") {
                FreedomSetupScreen(
                    data = data,
                    database = database,
                    scope = scope,
                    snackbar = snackbar,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        refreshToken++
                        navController.popBackStack()
                    }
                )
            }
            composable("freedom_whatif") {
                FreedomWhatIfScreen(
                    data = data,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("alerts") {
                AlertsScreen(
                    data = data,
                    database = database,
                    snackbar = snackbar,
                    scope = scope,
                    onBack = { navController.popBackStack() },
                    onRefresh = { refreshToken++ }
                )
            }
            composable("documents") {
                DocumentHistoryScreen(
                    data = data,
                    database = database,
                    snackbar = snackbar,
                    scope = scope,
                    onBack = { navController.popBackStack() },
                    onRefresh = { refreshToken++ }
                )
            }
            composable("wallets") {
                WalletsScreen(data, loading, database, refreshToken) { navController.popBackStack() }
            }
            composable("transactions") {
                TransactionsScreen(data, loading, database, refreshToken, snackbar, scope) { refreshToken++ }
            }
            composable("budgets") {
                BudgetsScreen(data, loading, database, snackbar) { refreshToken++ }
            }
            composable("insights") {
                InsightsScreen(data, loading, database, refreshToken)
            }
            composable("settings") {
                SettingsScreen(
                    importing = importing,
                    importProcessed = importProcessed,
                    importTotal = importTotal,
                    darkTheme = darkTheme,
                    onDarkThemeChange = { enabled ->
                        scope.launch { themeState.setDarkMode(enabled) }
                    },
                    senderAllowlist = senderAllowlist,
                    budgetNotifications = budgetNotifications,
                    database = database,
                    onImport = ::requestSmsImport,
                    onRefresh = { refreshToken++ },
                    onCheckUpdates = { navController.navigate("update") }
                )
            }
            composable("update") {
                UpdateScreen(
                    checker = updateChecker,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }

    startupUpdate?.let { info ->
        AlertDialog(
            onDismissRequest = { startupUpdate = null },
            title = {
                Text(stringResource(R.string.update_available_title, info.versionName))
            },
            text = { Text(stringResource(R.string.update_available_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        startupUpdate = null
                        navController.navigate("update")
                    }
                ) { Text(stringResource(R.string.update_view)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        updateChecker.decline(info.versionCode)
                        startupUpdate = null
                    }
                ) { Text(stringResource(R.string.update_later)) }
            }
        )
    }
}

@Composable
private fun HomeScreen(
    data: HomeData,
    loading: Boolean,
    importing: Boolean,
    importProcessed: Int,
    importTotal: Int,
    onImport: () -> Unit,
    onIncome: () -> Unit,
    onWallets: () -> Unit,
    onTransactions: () -> Unit
) {
    ScreenColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_pesatraq_logo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(44.dp),
                tint = Color.Unspecified
            )
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    stringResource(R.string.home_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.month_current),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (loading) {
            CenterProgress()
        } else if (data.summary.transactionCount == 0 && !data.wallet.hasData) {
            Card {
                Column(Modifier.padding(MaterialTheme.spacing.large)) {
                    Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.home_empty_message), Modifier.padding(top = 8.dp))
                    Button(onClick = onImport, Modifier.padding(top = 16.dp)) {
                        Text(stringResource(R.string.import_sms))
                    }
                    OutlinedButton(onClick = onIncome, Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.income_add))
                    }
                }
            }
        } else {
            WalletCard(data.wallet)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryTile(
                    title = stringResource(R.string.income),
                    cents = data.summary.incomeCents,
                    iconRes = R.drawable.ic_arrow_downward,
                    positive = true,
                    onClick = onIncome,
                    modifier = Modifier.weight(1f)
                )
                SummaryTile(
                    title = stringResource(R.string.expenses),
                    cents = data.summary.expenseCents,
                    iconRes = R.drawable.ic_arrow_upward,
                    positive = false,
                    modifier = Modifier.weight(1f)
                )
            }
            NetCard(data.summary)
            OutlinedButton(onClick = onWallets, modifier = Modifier.fillMaxWidth()) {
                Icon(painterResource(R.drawable.ic_wallet), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.wallet_breakdown), Modifier.padding(start = 8.dp))
            }
            val topSpending = data.categorySpending.take(3)
            if (topSpending.isNotEmpty()) {
                Text(stringResource(R.string.top_spending), style = MaterialTheme.typography.titleLarge)
                TopSpendingCard(topSpending, data.summary.expenseCents)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.recent_transactions),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onTransactions) {
                    Text(stringResource(R.string.view_all_transactions))
                }
            }
            data.recentTransactions.forEach { transaction ->
                TransactionRow(transaction, data.categories)
            }
        }
        OutlinedButton(onClick = onImport, Modifier.fillMaxWidth(), enabled = !loading && !importing) {
            if (importing) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.importing), Modifier.padding(start = 8.dp))
            } else {
                Text(stringResource(R.string.import_sms))
            }
        }
        ImportProgress(importing, importProcessed, importTotal)
    }
}

@Composable
private fun WalletsScreen(
    data: HomeData,
    loading: Boolean,
    database: AppDatabase,
    refreshToken: Int,
    onBack: () -> Unit
) {
    var allTime by remember { mutableStateOf(false) }
    var allTimeTransactions by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var allTimeLoading by remember { mutableStateOf(false) }
    LaunchedEffect(allTime, refreshToken) {
        if (allTime) {
            allTimeLoading = true
            allTimeTransactions = withContext(Dispatchers.IO) {
                database.transactionDao().visibleForWalletBreakdown()
            }
            allTimeLoading = false
        }
    }
    val (monthStart, monthEnd) = remember { currentMonthRange() }
    val categoryKinds = remember(data.categories) { data.categories.associate { it.id to it.kind } }
    val walletTransactions = if (allTime) allTimeTransactions else data.monthTransactions
    val summaries = remember(walletTransactions, categoryKinds, allTime) {
        Wallet.values().mapNotNull { wallet ->
            wallet.totalsFor(
                transactions = walletTransactions,
                categoryKinds = categoryKinds,
                start = if (allTime) null else monthStart,
                end = if (allTime) null else monthEnd
            )
        }
    }
    val totalIncome = remember(summaries) { summaries.sumOf { it.incomeCents } }
    val totalExpense = remember(summaries) { summaries.sumOf { it.expenseCents } }

    ScreenColumn {
        DetailHeader(stringResource(R.string.wallets_title), onBack)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InsightPeriodButton(
                stringResource(R.string.month_current),
                !allTime,
                Modifier.weight(1f)
            ) { allTime = false }
            InsightPeriodButton(
                stringResource(R.string.period_all_time),
                allTime,
                Modifier.weight(1f)
            ) { allTime = true }
        }
        Text(
            stringResource(R.string.wallets_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when {
            loading || (allTime && allTimeLoading) -> CenterProgress()
            summaries.isEmpty() -> Card(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.wallets_empty),
                    Modifier.padding(MaterialTheme.spacing.medium)
                )
            }
            else -> {
                WalletCombinedCard(totalIncome, totalExpense)
                summaries.forEach { totals -> WalletTotalsCard(totals) }
            }
        }
    }
}

private data class WalletTotals(
    val wallet: Wallet,
    val incomeCents: Long,
    val expenseCents: Long,
    val count: Int
)

private fun Wallet.totalsFor(
    transactions: List<TransactionEntity>,
    categoryKinds: Map<Long, CategoryKind>,
    start: Long?,
    end: Long?
): WalletTotals? {
    val rows = transactions.filter { transaction ->
        transaction.currency.equals("KES", ignoreCase = true) &&
            (start == null || transaction.timestamp >= start) &&
            (end == null || transaction.timestamp < end) &&
            walletOf(
                transaction.sender,
                transaction.source,
                transaction.counterparty,
                transaction.rawBody
            ) == this
    }
    val income = rows
        .filter { categoryKinds[it.categoryId] == CategoryKind.INCOME }
        .sumOf { it.amountCents }
    val expense = rows
        .filter { categoryKinds[it.categoryId] == CategoryKind.EXPENSE }
        .sumOf { it.amountCents + it.feeCents }
    return if (income == 0L && expense == 0L) null
    else WalletTotals(this, income, expense, rows.size)
}

@Composable
private fun WalletCombinedCard(incomeCents: Long, expenseCents: Long) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.wallets_combined),
                style = MaterialTheme.typography.titleMedium
            )
            WalletMoneyRow(
                stringResource(R.string.income),
                incomeCents,
                MaterialTheme.colorScheme.primary
            )
            WalletMoneyRow(
                stringResource(R.string.expenses),
                expenseCents,
                MaterialTheme.colorScheme.error
            )
            HorizontalDivider()
            WalletMoneyRow(
                stringResource(R.string.wallet_period_net),
                incomeCents - expenseCents,
                if (incomeCents - expenseCents < 0) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun WalletTotalsCard(totals: WalletTotals) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                walletLabel(totals.wallet),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.wallet_transaction_count, totals.count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WalletMoneyRow(
                stringResource(R.string.income),
                totals.incomeCents,
                MaterialTheme.colorScheme.primary
            )
            WalletMoneyRow(
                stringResource(R.string.expenses),
                totals.expenseCents,
                MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun WalletMoneyRow(label: String, cents: Long, color: Color) {
    // The label sits above the amount so both stay readable at large font scales.
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            formatMoney(cents),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DetailHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(
                painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.back)
            )
        }
        Text(title, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun walletLabel(wallet: Wallet): String = stringResource(
    when (wallet) {
        Wallet.MPESA -> R.string.wallet_mpesa
        Wallet.AIRTEL_MONEY -> R.string.wallet_airtel_money
        Wallet.PESALINK -> R.string.wallet_pesalink
        Wallet.EQUITEL -> R.string.wallet_equitel
        Wallet.BANK -> R.string.wallet_bank
        Wallet.OTHER -> R.string.wallet_other
    }
)

@Composable
private fun ImportProgress(importing: Boolean, processed: Int, total: Int) {
    if (!importing) return
    val fraction = if (total > 0) (processed.toFloat() / total).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(6.dp)
        )
        Text(
            if (total > 0) {
                stringResource(R.string.import_progress, processed, total)
            } else {
                stringResource(R.string.importing)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun WalletCard(wallet: WalletSnapshot) {
    if (!wallet.hasData) return
    val net = wallet.netPositionCents ?: return
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_wallet), contentDescription = null, Modifier.size(20.dp))
                Text(
                    stringResource(R.string.wallet_title),
                    Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Text(
                formatMoney(net),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(R.string.wallet_net),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
            )
            HorizontalDivider(
                Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                WalletStat(stringResource(R.string.wallet_balance), wallet.mpesaBalanceCents)
                if (wallet.fulizaOwedCents > 0L) {
                    WalletStat(stringResource(R.string.fuliza_owed), wallet.fulizaOwedCents)
                }
            }
        }
    }
}

@Composable
private fun WalletStat(label: String, cents: Long?) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
        )
        Text(
            cents?.let(::formatMoney) ?: "—",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SummaryTile(
    title: String,
    cents: Long,
    @DrawableRes iconRes: Int,
    positive: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val accent = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Card(
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    ) {
        Column(Modifier.padding(MaterialTheme.spacing.medium)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    title,
                    Modifier.padding(start = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                formatMoney(cents),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun NetCard(summary: PeriodSummary) {
    val net = summary.incomeCents - summary.expenseCents
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(MaterialTheme.spacing.medium).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.net_this_month), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.transactions_count, summary.transactionCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                formatMoney(net),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (net < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun TopSpendingCard(spending: List<CategorySpend>, totalCents: Long) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            spending.forEach { item ->
                val color = categoryColor(item.colorHex)
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (isSwahili()) item.categoryNameSw else item.categoryName,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatMoney(item.totalCents),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (totalCents <= 0L) 0f
                            else (item.totalCents.toFloat() / totalCents).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp),
                        color = color,
                        trackColor = color.copy(alpha = 0.16f)
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingScreen(onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineLarge)
        Text(
            stringResource(R.string.onboarding_description),
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            stringResource(R.string.onboarding_privacy),
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyMedium
        )
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Text(stringResource(R.string.get_started))
        }
    }
}

@Composable
internal fun SummaryCard(title: String, cents: Long, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(formatMoney(cents), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TransactionsScreen(
    data: HomeData,
    loading: Boolean,
    database: AppDatabase,
    refreshToken: Int,
    snackbar: SnackbarHostState,
    scope: kotlinx.coroutines.CoroutineScope,
    onChanged: () -> Unit
) {
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }
    var pendingCategoryChange by remember {
        mutableStateOf<Pair<TransactionEntity, CategoryEntity>?>(null)
    }
    var search by remember { mutableStateOf("") }
    var showAddExpense by remember { mutableStateOf(false) }
    var allTransactions by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var transactionsLoading by remember { mutableStateOf(true) }
    val context = LocalContext.current
    LaunchedEffect(refreshToken) {
        transactionsLoading = true
        // The full history is only needed on this tab, so load it on demand and off the
        // main thread instead of holding it for the whole session.
        allTransactions = withContext(Dispatchers.IO) {
            database.transactionDao().visibleForUi()
        }
        transactionsLoading = false
    }
    val visibleTransactions = remember(allTransactions, search) {
        allTransactions.filter {
            search.isBlank() || it.counterparty.contains(search, ignoreCase = true) ||
                it.note.contains(search, ignoreCase = true) ||
                it.reference.orEmpty().contains(search, ignoreCase = true)
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
    ) {
        item {
            Text(stringResource(R.string.tab_transactions), style = MaterialTheme.typography.headlineMedium)
        }
        item {
            Text(stringResource(R.string.all_transactions), style = MaterialTheme.typography.titleMedium)
        }
        item {
            Button(onClick = { showAddExpense = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_expense))
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text(stringResource(R.string.search_transactions)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        when {
            transactionsLoading || loading -> item { CenterProgress() }
            allTransactions.isEmpty() -> item { Text(stringResource(R.string.transactions_empty_title)) }
            visibleTransactions.isEmpty() -> item { Text(stringResource(R.string.no_matching_transactions)) }
            else -> items(visibleTransactions, key = { it.id }) { transaction ->
                TransactionRow(
                    transaction,
                    data.categories,
                    Modifier.clickable { selected = transaction }
                )
            }
        }
    }
    selected?.let { transaction ->
        CategoryPickerDialog(
            transaction = transaction,
            categories = data.categories,
            onDismiss = { selected = null },
            onSelect = { category ->
                pendingCategoryChange = transaction to category
                selected = null
            },
            onHide = {
                scope.launch {
                    try {
                        database.transactionDao().hide(transaction.id)
                        selected = null
                        onChanged()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not hide transaction", error)
                        snackbar.showSnackbar(error.localizedMessage ?: "Could not hide transaction")
                    }
                }
            }
        )
    }
    pendingCategoryChange?.let { (transaction, category) ->
        ApplyCategoryDialog(
            counterparty = transaction.counterparty,
            onDismiss = { pendingCategoryChange = null },
            onApply = { applyToSimilar ->
                scope.launch {
                    try {
                        database.withTransaction {
                            if (applyToSimilar) {
                                val counterpartyKey = transaction.counterpartyKey.trim()
                                    .uppercase()
                                    .replace(Regex("\\s+"), " ")
                                if (counterpartyKey.isNotEmpty()) {
                                    database.merchantRuleDao().save(
                                        MerchantRuleEntity(
                                            pattern = counterpartyKey,
                                            matchType = MatchType.EXACT,
                                            categoryId = category.id,
                                            origin = RuleOrigin.LEARNED,
                                            priority = 100
                                        )
                                    )
                                    database.transactionDao().updateCategoryForCounterparty(
                                        counterpartyKey,
                                        category.id
                                    )
                                }
                            }
                            database.transactionDao().updateCategory(transaction.id, category.id)
                        }
                        pendingCategoryChange = null
                        onChanged()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not update transaction category", error)
                        snackbar.showSnackbar(error.localizedMessage ?: "Could not update category")
                    }
                }
            }
        )
    }
    if (showAddExpense) {
        AddExpenseDialog(
            categories = data.categories,
            onDismiss = { showAddExpense = false },
            onSave = { amountCents, description, categoryId, currency, date ->
                scope.launch {
                    try {
                        val zone = ZoneId.systemDefault()
                        val now = System.currentTimeMillis()
                        val timestamp = if (date == LocalDate.now(zone)) now
                        else date.atStartOfDay(zone).toInstant().toEpochMilli()
                        val category = data.categories.firstOrNull { it.id == categoryId }
                        val categoryName = if (isSwahili()) category?.nameSw else category?.name
                        val name = description.ifBlank {
                            categoryName.orEmpty().ifBlank {
                                context.getString(R.string.manual_expense_default_name)
                            }
                        }
                        database.transactionDao().insert(
                            TransactionEntity(
                                sender = "Manual entry",
                                source = TxSource.OTHER,
                                type = TxType.SENT,
                                amountCents = amountCents,
                                counterparty = name,
                                counterpartyKey = name.trim().uppercase()
                                    .replace(Regex("\\s+"), " "),
                                categoryId = categoryId,
                                note = description,
                                timestamp = timestamp,
                                rawBody = "Manually entered expense",
                                dedupeKey = "manual:${UUID.randomUUID()}",
                                createdAt = now,
                                currency = currency,
                                userEdited = true
                            )
                        )
                        showAddExpense = false
                        onChanged()
                        snackbar.showSnackbar(context.getString(R.string.manual_expense_saved))
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not add manual expense", error)
                        snackbar.showSnackbar(
                            error.localizedMessage ?: context.getString(R.string.manual_expense_failed)
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun ApplyCategoryDialog(
    counterparty: String,
    onDismiss: () -> Unit,
    onApply: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.apply_category_title, counterparty)) },
        text = { Text(stringResource(R.string.apply_category_description)) },
        confirmButton = {
            TextButton(onClick = { onApply(true) }) {
                Text(stringResource(R.string.apply_to_all))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onApply(false) }) {
                    Text(stringResource(R.string.only_this_transaction))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    )
}

@Composable
private fun AddExpenseDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (amountCents: Long, description: String, categoryId: Long, currency: String, date: LocalDate) -> Unit
) {
    val expenseCategories = remember(categories) {
        categories.filter { it.kind == CategoryKind.EXPENSE }
    }
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(expenseCategories.firstOrNull()) }
    var categoryMenu by remember { mutableStateOf(false) }
    var currency by remember { mutableStateOf(manualCurrencyOptions.first()) }
    var currencyMenu by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val amountCents = amount.toCentsOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_expense)) },
        text = {
            Column(
                Modifier.height(420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.expense_amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.expense_description)) },
                    singleLine = true
                )
                Box {
                    OutlinedButton(onClick = { categoryMenu = true }, Modifier.fillMaxWidth()) {
                        Text(
                            selectedCategory?.localizedName()
                                ?: stringResource(R.string.select_category)
                        )
                    }
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        expenseCategories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.localizedName()) },
                                onClick = {
                                    selectedCategory = category
                                    categoryMenu = false
                                }
                            )
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { currencyMenu = true }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.expense_currency, currency))
                    }
                    DropdownMenu(expanded = currencyMenu, onDismissRequest = { currencyMenu = false }) {
                        manualCurrencyOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    currency = option
                                    currencyMenu = false
                                }
                            )
                        }
                    }
                }
                OutlinedButton(onClick = { showDatePicker = true }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.expense_date, formatCalendarDate(date)))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cents = amountCents
                    val category = selectedCategory
                    if (cents != null && cents > 0 && category != null) {
                        onSave(cents, description.trim(), category.id, currency, date)
                    }
                },
                enabled = amountCents != null && amountCents > 0 && selectedCategory != null
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
    if (showDatePicker) {
        CalendarDatePickerDialog(
            initialDate = date,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                date = it
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun CategoryPickerDialog(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSelect: (CategoryEntity) -> Unit,
    onHide: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.change_category)) },
        text = {
            Column(Modifier.height(360.dp).verticalScroll(rememberScrollState())) {
                Text(transaction.counterparty, style = MaterialTheme.typography.titleMedium)
                categories.forEach { category ->
                    TextButton(onClick = { onSelect(category) }, Modifier.fillMaxWidth()) {
                        Text(category.localizedName(), Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onHide) { Text(stringResource(R.string.hide_transaction)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}

@Composable
private fun TransactionRow(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    modifier: Modifier = Modifier
) {
    val categoryEntity = categories.firstOrNull { it.id == transaction.categoryId }
    val category = categoryEntity?.localizedName()
        ?: stringResource(R.string.uncategorized)
    val amountLabel = when (categoryEntity?.kind) {
        CategoryKind.INCOME -> "+${formatMoney(transaction.amountCents, transaction.currency)}"
        CategoryKind.EXPENSE ->
            "-${formatMoney(transaction.amountCents + transaction.feeCents, transaction.currency)}"
        else -> formatMoney(transaction.amountCents + transaction.feeCents, transaction.currency)
    }
    val accent = when (categoryEntity?.kind) {
        CategoryKind.INCOME -> MaterialTheme.colorScheme.primary
        CategoryKind.EXPENSE -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }
    val iconRes = when (categoryEntity?.kind) {
        CategoryKind.INCOME -> R.drawable.ic_arrow_downward
        CategoryKind.EXPENSE -> R.drawable.ic_arrow_upward
        else -> R.drawable.ic_swap_horiz
    }
    Card(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).background(accent.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    transaction.counterparty,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "$category · ${formatDate(transaction.timestamp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                amountLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
    }
}

@Composable
internal fun categoryColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(MaterialTheme.colorScheme.primary)

@Composable
private fun BudgetsScreen(
    data: HomeData,
    loading: Boolean,
    database: AppDatabase,
    snackbar: SnackbarHostState,
    onChanged: () -> Unit
) {
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var selectedGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ScreenColumn {
        Text(stringResource(R.string.tab_budgets), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.month_current), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { showBudgetDialog = true }, Modifier.weight(1f)) {
                Text(stringResource(R.string.add_budget))
            }
            OutlinedButton(onClick = { showGoalDialog = true }, Modifier.weight(1f)) {
                Text(stringResource(R.string.add_goal))
            }
        }
        if (loading) CenterProgress()
        else if (data.budgets.isEmpty()) Text(stringResource(R.string.budgets_empty_title))
        else data.budgets.forEach { budget ->
            val category = data.categories.firstOrNull { it.id == budget.categoryId }
            val spent = budget.categoryId?.let { data.expensesByCategory[it] }
                ?: if (budget.categoryId == null) data.summary.expenseCents else 0L
            val progress = if (budget.monthlyLimitCents <= 0) 0f
                else (spent.toFloat() / budget.monthlyLimitCents).coerceIn(0f, 1f)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(category?.localizedName() ?: stringResource(R.string.all_categories), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.budget_spent, formatMoney(spent), formatMoney(budget.monthlyLimitCents)))
                    LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            }
        }
        Text(stringResource(R.string.savings_goals), style = MaterialTheme.typography.titleLarge)
        if (data.goals.isEmpty()) Text(stringResource(R.string.no_goals))
        data.goals.forEach { goal ->
            val progress = if (goal.targetCents <= 0) 0f
                else (goal.savedCents.toFloat() / goal.targetCents).coerceIn(0f, 1f)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(goal.name, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.goal_progress, formatMoney(goal.savedCents), formatMoney(goal.targetCents)))
                    LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth().padding(top = 8.dp))
                    TextButton(onClick = { selectedGoal = goal }) {
                        Text(stringResource(R.string.add_goal_contribution))
                    }
                }
            }
        }
    }
    if (showBudgetDialog) {
        CreateBudgetDialog(
            categories = data.categories.filter { it.kind == CategoryKind.EXPENSE },
            existingBudgets = data.budgets,
            onDismiss = { showBudgetDialog = false },
            onSave = { category, amount ->
                scope.launch {
                    try {
                        val existing = database.budgetDao().forCategory(category.id)
                        database.budgetDao().save(
                            BudgetEntity(existing?.id ?: 0, category.id, amount)
                        )
                        showBudgetDialog = false
                        onChanged()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not save budget", error)
                        snackbar.showSnackbar(error.localizedMessage ?: "Could not save budget")
                    }
                }
            }
        )
    }
    if (showGoalDialog) {
        CreateGoalDialog(
            onDismiss = { showGoalDialog = false },
            onSave = { name, target ->
                scope.launch {
                    try {
                        database.savingsGoalDao().save(
                            SavingsGoalEntity(
                                name = name,
                                targetCents = target,
                                savedCents = 0,
                                deadline = null,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        showGoalDialog = false
                        onChanged()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not save savings goal", error)
                        snackbar.showSnackbar(error.localizedMessage ?: "Could not save savings goal")
                    }
                }
            }
        )
    }
    selectedGoal?.let { goal ->
        GoalContributionDialog(
            goal = goal,
            onDismiss = { selectedGoal = null },
            onSave = { amount, note ->
                scope.launch {
                    try {
                        database.withTransaction {
                            database.goalContributionDao().insert(
                                GoalContributionEntity(
                                    goalId = goal.id,
                                    amountCents = amount,
                                    timestamp = System.currentTimeMillis(),
                                    note = note
                                )
                            )
                            database.savingsGoalDao().addContribution(goal.id, amount)
                        }
                        selectedGoal = null
                        onChanged()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not save savings contribution", error)
                        snackbar.showSnackbar(error.localizedMessage ?: "Could not save contribution")
                    }
                }
            }
        )
    }
}

@Composable
private fun CreateBudgetDialog(
    categories: List<CategoryEntity>,
    existingBudgets: List<BudgetEntity>,
    onDismiss: () -> Unit,
    onSave: (CategoryEntity, Long) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(categories.firstOrNull()) }
    var categoryMenu by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("") }
    val amountCents = amount.toCentsOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_budget)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { categoryMenu = true }) {
                    Text(selectedCategory?.localizedName() ?: stringResource(R.string.select_category))
                }
                DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                    categories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category.localizedName()) },
                            onClick = {
                                selectedCategory = category
                                categoryMenu = false
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.monthly_limit_kes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                if (selectedCategory != null && existingBudgets.any { it.categoryId == selectedCategory?.id }) {
                    Text(stringResource(R.string.budget_will_update), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selectedCategory?.let { category -> amountCents?.let { onSave(category, it) } } },
                enabled = selectedCategory != null && amountCents != null && amountCents > 0
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun CreateGoalDialog(onDismiss: () -> Unit, onSave: (String, Long) -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    val target = amount.toCentsOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_goal)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.goal_name)) }, singleLine = true)
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text(stringResource(R.string.goal_target_kes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { target?.let { onSave(name.trim(), it) } }, enabled = name.isNotBlank() && target != null && target > 0) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun GoalContributionDialog(
    goal: SavingsGoalEntity,
    onDismiss: () -> Unit,
    onSave: (Long, String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amountCents = amount.toCentsOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_goal_contribution)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(goal.name)
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text(stringResource(R.string.contribution_amount_kes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    note,
                    { note = it },
                    label = { Text(stringResource(R.string.note_optional)) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { amountCents?.let { onSave(it, note.trim()) } },
                enabled = amountCents != null && amountCents > 0
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun InsightsScreen(
    data: HomeData,
    loading: Boolean,
    database: AppDatabase,
    refreshToken: Int
) {
    val zone = ZoneId.systemDefault()
    val currentMonth = YearMonth.now(zone)
    var period by remember { mutableStateOf(InsightsPeriod.CURRENT_MONTH) }
    var customStart by remember { mutableStateOf(currentMonth.atDay(1)) }
    var customEnd by remember { mutableStateOf(LocalDate.now(zone)) }
    var datePickerTarget by remember { mutableStateOf<CalendarDateTarget?>(null) }
    var periodSummary by remember { mutableStateOf(data.summary) }
    var periodCategorySpending by remember { mutableStateOf(data.categorySpending) }
    var periodLoading by remember { mutableStateOf(false) }
    var periodLoadFailed by remember { mutableStateOf(false) }
    var invalidDateRange by remember { mutableStateOf(false) }
    var periodRange by remember { mutableStateOf<CalendarDateRange?>(null) }
    var periodTransactions by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var selectedCurrency by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(loading, period, customStart, customEnd, refreshToken) {
        if (loading) return@LaunchedEffect
        val range = when (period) {
            InsightsPeriod.CURRENT_MONTH -> CalendarDateRanges.month(currentMonth, zone)
            InsightsPeriod.PREVIOUS_MONTH -> CalendarDateRanges.month(currentMonth.minusMonths(1), zone)
            InsightsPeriod.CUSTOM -> {
                if (customStart.isAfter(customEnd)) {
                    invalidDateRange = true
                    periodLoadFailed = false
                    periodRange = null
                    return@LaunchedEffect
                }
                CalendarDateRanges.inclusiveDates(customStart, customEnd, zone)
            }
        }
        invalidDateRange = false
        periodRange = range
        periodLoading = true
        periodLoadFailed = false
        try {
            periodSummary = database.transactionDao().summary(
                range.startInclusiveMillis,
                range.endExclusiveMillis
            )
            periodCategorySpending = database.transactionDao().expenseTotalsByCategory(
                range.startInclusiveMillis,
                range.endExclusiveMillis
            )
            periodTransactions = withContext(Dispatchers.IO) {
                database.transactionDao().visibleByRange(
                    range.startInclusiveMillis,
                    range.endExclusiveMillis
                )
            }
        } catch (error: Exception) {
            Log.e("PesaTrack", "Could not load insights for selected dates", error)
            periodLoadFailed = true
        } finally {
            periodLoading = false
        }
    }

    val foreignCurrencyTotals = remember(periodTransactions) {
        periodTransactions
            .filter { !it.currency.equals("KES", ignoreCase = true) }
            .groupBy { it.currency.uppercase() }
            .mapValues { (_, list) -> list.sumOf { it.amountCents + it.feeCents } }
            .toSortedMap()
    }
    val selectedRangeLabel = when (period) {
        InsightsPeriod.CURRENT_MONTH -> stringResource(R.string.month_current)
        InsightsPeriod.PREVIOUS_MONTH -> stringResource(R.string.month_previous)
        InsightsPeriod.CUSTOM ->
            "${formatCalendarDate(customStart)} – ${formatCalendarDate(customEnd)}"
    }

    ScreenColumn {
        Text(stringResource(R.string.tab_insights), style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            InsightPeriodButton(
                stringResource(R.string.month_current),
                period == InsightsPeriod.CURRENT_MONTH,
                Modifier.weight(1f)
            ) { period = InsightsPeriod.CURRENT_MONTH }
            InsightPeriodButton(
                stringResource(R.string.month_previous),
                period == InsightsPeriod.PREVIOUS_MONTH,
                Modifier.weight(1f)
            ) { period = InsightsPeriod.PREVIOUS_MONTH }
            InsightPeriodButton(
                stringResource(R.string.custom_dates),
                period == InsightsPeriod.CUSTOM,
                Modifier.weight(1f)
            ) { period = InsightsPeriod.CUSTOM }
        }
        if (period == InsightsPeriod.CUSTOM) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { datePickerTarget = CalendarDateTarget.START },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.start_date, formatCalendarDate(customStart)))
                }
                OutlinedButton(
                    onClick = { datePickerTarget = CalendarDateTarget.END },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.end_date, formatCalendarDate(customEnd)))
                }
            }
        }
        if (invalidDateRange) {
            Text(stringResource(R.string.invalid_date_range), color = MaterialTheme.colorScheme.error)
        }
        if (loading || periodLoading) CenterProgress()
        else if (periodLoadFailed) Text(stringResource(R.string.load_data_failed))
        else if (invalidDateRange) Unit
        else if (periodSummary.transactionCount == 0) Text(stringResource(R.string.insights_empty_title))
        else {
            SummaryCard(
                stringResource(R.string.net_selected_period),
                periodSummary.incomeCents - periodSummary.expenseCents
            )
            Text(stringResource(R.string.spending_by_category), style = MaterialTheme.typography.titleLarge)
            periodCategorySpending.forEach { category ->
                val share = if (periodSummary.expenseCents <= 0L) 0f
                    else (category.totalCents.toFloat() / periodSummary.expenseCents).coerceIn(0f, 1f)
                Column(
                    Modifier.fillMaxWidth()
                        .clickable { selectedCategoryId = category.categoryId }
                        .padding(vertical = 4.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (isSwahili()) category.categoryNameSw else category.categoryName)
                        Text(formatMoney(category.totalCents))
                    }
                    LinearProgressIndicator(progress = { share }, Modifier.fillMaxWidth().padding(vertical = 6.dp))
                }
            }
            Text(
                stringResource(R.string.insight_summary, periodSummary.transactionCount),
                style = MaterialTheme.typography.bodyMedium
            )
            if (foreignCurrencyTotals.isNotEmpty()) {
                Text(
                    stringResource(R.string.foreign_currency_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(MaterialTheme.spacing.medium),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            stringResource(R.string.foreign_currency_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        foreignCurrencyTotals.forEach { (currency, total) ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { selectedCurrency = currency }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    currency,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    formatMoney(total, currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
        if (!loading) {
            Text(stringResource(R.string.recurring_payments), style = MaterialTheme.typography.titleLarge)
            if (data.recurring.isEmpty()) {
                Text(stringResource(R.string.no_recurring_payments))
            } else {
                data.recurring.forEach { item ->
                    // Show the expense in the currency it was actually charged in, even
                    // though category totals stay in shillings. This keeps a ZAR card
                    // subscription labelled ZAR in Insights as it is in Activity.
                    val currency = data.recurringCurrencies[item.counterpartyKey] ?: "KES"
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(item.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(
                                    R.string.recurring_average,
                                    formatMoney(item.averageAmountCents, currency)
                                )
                            )
                            Text(stringResource(R.string.recurring_expected, formatDate(item.nextExpected)))
                        }
                    }
                }
            }
        }
    }

    selectedCategoryId?.let { categoryId ->
        val category = periodCategorySpending.firstOrNull { it.categoryId == categoryId }
        ExpenseDetailDialog(
            title = category?.let { if (isSwahili()) it.categoryNameSw else it.categoryName }
                ?: stringResource(R.string.spending_by_category),
            rangeLabel = selectedRangeLabel,
            transactions = periodTransactions.filter { it.categoryId == categoryId },
            categories = data.categories,
            onDismiss = { selectedCategoryId = null }
        )
    }
    selectedCurrency?.let { currency ->
        ExpenseDetailDialog(
            title = stringResource(R.string.currency_detail_title, currency),
            rangeLabel = selectedRangeLabel,
            transactions = periodTransactions.filter {
                it.currency.equals(currency, ignoreCase = true)
            },
            categories = data.categories,
            onDismiss = { selectedCurrency = null }
        )
    }

    datePickerTarget?.let { target ->
        CalendarDatePickerDialog(
            initialDate = if (target == CalendarDateTarget.START) customStart else customEnd,
            onDismiss = { datePickerTarget = null },
            onDateSelected = { selectedDate ->
                if (target == CalendarDateTarget.START) customStart = selectedDate
                else customEnd = selectedDate
                datePickerTarget = null
            }
        )
    }
}

@Composable
private fun InsightPeriodButton(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    if (selected) {
        Button(onClick, modifier) { Text(label) }
    } else {
        OutlinedButton(onClick, modifier) { Text(label) }
    }
}

@Composable
private fun ExpenseDetailDialog(
    title: String,
    rangeLabel: String,
    transactions: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit
) {
    val ordered = remember(transactions) {
        transactions.sortedByDescending { it.timestamp }
    }
    val totals = remember(ordered) {
        ordered.groupBy { it.currency.uppercase() }
            .mapValues { (_, list) -> list.sumOf { it.amountCents + it.feeCents } }
            .toSortedMap()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title)
                Text(
                    rangeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (totals.isNotEmpty()) {
                    Text(
                        totals.entries.joinToString(" · ") { (currency, total) ->
                            formatMoney(total, currency)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (ordered.isEmpty()) {
                    Text(stringResource(R.string.detail_empty))
                } else {
                    LazyColumn(
                        Modifier.height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ordered, key = { it.id }) { transaction ->
                            TransactionRow(transaction, categories)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                },
                enabled = state.selectedDateMillis != null
            ) { Text(stringResource(R.string.select_date)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    ) {
        DatePicker(state = state)
    }
}

@Composable
private fun SettingsScreen(
    importing: Boolean,
    importProcessed: Int,
    importTotal: Int,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    senderAllowlist: SenderAllowlist,
    budgetNotifications: BudgetNotifications,
    database: AppDatabase,
    onImport: () -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit
) {
    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var backupConfirmation by remember { mutableStateOf("") }
    var restorePassword by remember { mutableStateOf("") }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var backupUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var notificationsEnabled by remember { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        scope.launch {
            notificationsEnabled = granted
            budgetNotifications.setEnabled(granted)
        }
    }
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        backupUri = uri
        if (uri == null) backupPassword = ""
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        restoreUri = uri
        if (uri != null) showRestoreDialog = true
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val exported = withContext(Dispatchers.IO) {
                        val transactions = database.transactionDao().visibleForUi()
                        val categories = database.categoryDao().all().associateBy { it.id }
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                            writer.appendLine(
                                listOf(
                                    "date", "sender", "type", "amount", "currency", "fee",
                                    "counterparty", "category", "reference", "note"
                                ).joinToString(",")
                            )
                            transactions.forEach { transaction ->
                                writer.appendLine(
                                    listOf(
                                        Date(transaction.timestamp).toInstant().toString(),
                                        transaction.sender,
                                        transaction.type.name,
                                        transaction.amountCents.toKesString(),
                                        transaction.currency,
                                        transaction.feeCents.toKesString(),
                                        transaction.counterparty,
                                        categories[transaction.categoryId]?.let {
                                            if (isSwahili()) it.nameSw else it.name
                                        }.orEmpty(),
                                        transaction.reference.orEmpty(),
                                        transaction.note
                                    ).joinToString(",") { csvField(it) }
                                )
                            }
                        } ?: error("Unable to open the selected export destination")
                        transactions.size
                    }
                    android.widget.Toast.makeText(
                        context,
                        context.getString(R.string.export_complete, exported),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                } catch (error: Exception) {
                    Log.e("PesaTrack", "Transaction CSV export failed", error)
                    android.widget.Toast.makeText(
                        context,
                        context.getString(R.string.export_failed, error.localizedMessage ?: error.javaClass.simpleName),
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }
    LaunchedEffect(budgetNotifications) {
        notificationsEnabled = budgetNotifications.isEnabled()
    }
    LaunchedEffect(backupUri) {
        val uri = backupUri ?: return@LaunchedEffect
        val passphrase = backupPassword.toCharArray()
        backupPassword = ""
        try {
            val backedUp = withContext(Dispatchers.IO) {
                val transactions = database.transactionDao().forBackup()
                val goals = database.savingsGoalDao().all()
                val goalContributions = goals.flatMap { database.goalContributionDao().forGoal(it.id) }
                val snapshot = BackupSnapshot(
                    transactions = transactions,
                    budgets = database.budgetDao().all(),
                    goals = goals,
                    goalContributions = goalContributions,
                    recurring = database.recurringItemDao().active(),
                    senderNames = senderAllowlist.senders().sorted(),
                    budgetAlertsEnabled = budgetNotifications.isEnabled(),
                    incomeEntries = database.incomeDao().all(),
                    incomeDocuments = database.incomeDao().documents(),
                    freedomProfile = database.freedomDao().profile(),
                    debts = database.freedomDao().debts(),
                    alertStates = database.alertStateDao().all()
                )
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    EncryptedTransactionBackup.write(snapshot, passphrase, output)
                } ?: error("Unable to open the selected backup destination")
                transactions.size
            }
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.backup_complete, backedUp),
                android.widget.Toast.LENGTH_LONG
            ).show()
        } catch (error: Exception) {
            passphrase.fill('\u0000')
            Log.e("PesaTrack", "Encrypted transaction backup failed", error)
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.backup_failed, error.localizedMessage ?: error.javaClass.simpleName),
                android.widget.Toast.LENGTH_LONG
            ).show()
        } finally {
            backupUri = null
        }
    }
    ScreenColumn {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.privacy_description))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.dark_mode), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.dark_mode_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = darkTheme,
                onCheckedChange = onDarkThemeChange
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.budget_alerts), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.budget_alerts_description), style = MaterialTheme.typography.bodySmall)
            }
            Switch(
                checked = notificationsEnabled,
                onCheckedChange = { enabled ->
                    if (!enabled) {
                        scope.launch {
                            budgetNotifications.setEnabled(false)
                            notificationsEnabled = false
                        }
                    } else if (android.os.Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        scope.launch {
                            budgetNotifications.setEnabled(true)
                            notificationsEnabled = true
                        }
                    }
                }
            )
        }
        Button(
            onClick = onImport,
            enabled = !importing,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (importing) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.importing), Modifier.padding(start = 8.dp))
            } else {
                Text(stringResource(R.string.import_sms))
            }
        }
        ImportProgress(importing, importProcessed, importTotal)
        HorizontalDivider()
        Text(stringResource(R.string.local_storage_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.local_storage_description))
        OutlinedButton(
            onClick = { exportLauncher.launch("pesatraq-transactions.csv") },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.export_csv)) }
        Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.backup_description))
        OutlinedButton(onClick = { showBackupDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.create_encrypted_backup))
        }
        OutlinedButton(
            onClick = { restoreLauncher.launch("*/*") },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.restore_backup)) }
        HorizontalDivider()
        Text(stringResource(R.string.feedback_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.feedback_description))
        OutlinedButton(
            onClick = { showFeedbackDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.feedback_open)) }
        HorizontalDivider()
        Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.update_check_description))
        OutlinedButton(
            onClick = onCheckUpdates,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.update_check)) }
    }
    if (showBackupDialog) {
        PasswordDialog(
            title = stringResource(R.string.create_encrypted_backup),
            confirmLabel = stringResource(R.string.continue_label),
            password = backupPassword,
            onPasswordChange = { backupPassword = it },
            confirmation = backupConfirmation,
            onConfirmationChange = { backupConfirmation = it },
            showConfirmation = true,
            onDismiss = {
                showBackupDialog = false
                backupPassword = ""
                backupConfirmation = ""
            },
            onConfirm = {
                showBackupDialog = false
                backupConfirmation = ""
                backupLauncher.launch("pesatraq-transactions.pqt")
            }
        )
    }
    if (showRestoreDialog) {
        PasswordDialog(
            title = stringResource(R.string.restore_backup),
            confirmLabel = stringResource(R.string.restore_backup),
            password = restorePassword,
            onPasswordChange = { restorePassword = it },
            onDismiss = {
                showRestoreDialog = false
                restorePassword = ""
                restoreUri = null
            },
            onConfirm = {
                val uri = restoreUri
                val passphrase = restorePassword.toCharArray()
                restorePassword = ""
                showRestoreDialog = false
                scope.launch {
                    try {
                        val snapshot = withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri ?: error("No backup selected"))?.use {
                                EncryptedTransactionBackup.readSnapshot(it, passphrase)
                            } ?: error("Unable to open the selected backup")
                        }
                        val inserted = database.withTransaction {
                            val transactionCount = snapshot.transactions.chunked(500).sumOf { batch ->
                                database.transactionDao().insertAll(batch).count { it >= 0 }
                            }
                            snapshot.budgets.forEach { database.budgetDao().save(it) }
                            snapshot.goals.forEach { database.savingsGoalDao().save(it) }
                            snapshot.goalContributions.forEach { database.goalContributionDao().insert(it) }
                            snapshot.recurring.forEach { database.recurringItemDao().save(it) }
                            snapshot.incomeDocuments.forEach { database.incomeDao().restoreDocument(it) }
                            snapshot.incomeEntries.chunked(500).forEach { batch ->
                                database.incomeDao().restoreAll(batch)
                            }
                            snapshot.freedomProfile?.let { database.freedomDao().saveProfile(it) }
                            snapshot.debts.forEach { database.freedomDao().saveDebt(it) }
                            snapshot.alertStates.forEach { database.alertStateDao().save(it) }
                            transactionCount
                        }
                        if (snapshot.senderNames.isNotEmpty()) {
                            senderAllowlist.replace(snapshot.senderNames.toSet())
                        }
                        budgetNotifications.setEnabled(snapshot.budgetAlertsEnabled)
                        onRefresh()
                        android.widget.Toast.makeText(
                            context,
                            context.getString(R.string.restore_complete, inserted),
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    } catch (error: Exception) {
                        passphrase.fill('\u0000')
                        Log.e("PesaTrack", "Encrypted transaction backup restore failed", error)
                        android.widget.Toast.makeText(
                            context,
                            context.getString(R.string.backup_failed, error.localizedMessage ?: error.javaClass.simpleName),
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    } finally {
                        restoreUri = null
                    }
                }
            }
        )
    }
    if (showFeedbackDialog) {
        FeedbackDialog(
            darkTheme = darkTheme,
            senderAllowlist = senderAllowlist,
            onDismiss = { showFeedbackDialog = false }
        )
    }
}

private const val FEEDBACK_EMAIL = "dakan29@yahoo.com"
private const val FEEDBACK_SUBJECT = "PesaTraQ wish list"

@Composable
private fun FeedbackDialog(
    darkTheme: Boolean,
    senderAllowlist: SenderAllowlist,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isBugReport by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var contextText by remember { mutableStateOf("") }
    val senderCount by produceState(0) { value = senderAllowlist.senders().size }
    val messageValid = message.trim().length >= 5
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.feedback_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.feedback_intro))
                Column {
                    FeedbackTypeOption(
                        label = stringResource(R.string.feedback_type_feature),
                        selected = !isBugReport,
                        onSelect = { isBugReport = false }
                    )
                    FeedbackTypeOption(
                        label = stringResource(R.string.feedback_type_bug),
                        selected = isBugReport,
                        onSelect = { isBugReport = true }
                    )
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = {
                        Text(stringResource(
                            if (isBugReport) R.string.feedback_bug_label
                            else R.string.feedback_feature_label
                        ))
                    },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contextText,
                    onValueChange = { contextText = it },
                    label = {
                        Text(stringResource(
                            if (isBugReport) R.string.feedback_bug_steps
                            else R.string.feedback_feature_steps
                        ))
                    },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.feedback_diagnostics_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = messageValid,
                onClick = {
                    val body = buildFeedbackEmailBody(
                        context = context,
                        isBugReport = isBugReport,
                        message = message,
                        contextText = contextText,
                        darkTheme = darkTheme,
                        senderCount = senderCount
                    )
                    if (sendFeedbackEmail(context, body)) {
                        onDismiss()
                    } else {
                        android.widget.Toast.makeText(
                            context,
                            context.getString(R.string.feedback_no_email_app),
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            ) { Text(stringResource(R.string.feedback_send)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun FeedbackTypeOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(label, modifier = Modifier.padding(start = 4.dp))
    }
}

private fun buildFeedbackEmailBody(
    context: Context,
    isBugReport: Boolean,
    message: String,
    contextText: String,
    darkTheme: Boolean,
    senderCount: Int
): String {
    val configuration = context.resources.configuration
    val language = configuration.locales.get(0)?.toLanguageTag() ?: Locale.getDefault().toLanguageTag()
    val smsPermissionGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_SMS
    ) == PackageManager.PERMISSION_GRANTED
    return buildString {
        appendLine(if (isBugReport) "Type: Bug report" else "Type: Feature request")
        appendLine()
        appendLine(if (isBugReport) "What went wrong:" else "Feature request:")
        appendLine(message.trim())
        if (contextText.isNotBlank()) {
            appendLine()
            appendLine(if (isBugReport) "Steps or context:" else "How I would use it:")
            appendLine(contextText.trim())
        }
        appendLine()
        appendLine("--- App and device details (added automatically) ---")
        appendLine("App: PesaTraQ ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Language: $language")
        appendLine("Theme: ${if (darkTheme) "Dark" else "Light"}")
        appendLine("Font scale: ${String.format(Locale.US, "%.2f", configuration.fontScale)}")
        appendLine("SMS permission: ${if (smsPermissionGranted) "granted" else "not granted"}")
        appendLine("Financial SMS senders: $senderCount")
        appendLine("Package: ${context.packageName}")
    }
}

private fun sendFeedbackEmail(context: Context, body: String): Boolean {
    // Most email clients ignore EXTRA_SUBJECT/EXTRA_TEXT for ACTION_SENDTO, so the
    // subject and body have to travel inside the mailto URI itself.
    val mailToUri = "mailto:$FEEDBACK_EMAIL" +
        "?subject=${Uri.encode(FEEDBACK_SUBJECT)}" +
        "&body=${Uri.encode(body)}"
    val mailTo = Intent(Intent.ACTION_SENDTO, Uri.parse(mailToUri)).apply {
        putExtra(Intent.EXTRA_SUBJECT, FEEDBACK_SUBJECT)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    return try {
        context.startActivity(mailTo)
        true
    } catch (_: ActivityNotFoundException) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, FEEDBACK_SUBJECT)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(Intent.createChooser(fallback, FEEDBACK_SUBJECT))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}

@Composable
private fun PasswordDialog(
    title: String,
    confirmLabel: String,
    password: String,
    onPasswordChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmation: String = "",
    onConfirmationChange: (String) -> Unit = {},
    showConfirmation: Boolean = false
) {
    val passwordValid = password.length >= 8 &&
        (!showConfirmation || password == confirmation)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.backup_password_help))
                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = { Text(stringResource(R.string.backup_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                if (showConfirmation) {
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = onConfirmationChange,
                        label = { Text(stringResource(R.string.confirm_password)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
                if (showConfirmation && confirmation.isNotEmpty() && password != confirmation) {
                    Text(stringResource(R.string.passwords_do_not_match), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = passwordValid) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
internal fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        content = content
    )
}

@Composable
internal fun CenterProgress() {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
    }
}

@Composable
internal fun CategoryEntity.localizedName(): String =
    if (isSwahili()) nameSw else name

internal fun isSwahili(): Boolean = Locale.getDefault().language == "sw"

private fun NavDestination?.isOnRoute(route: String): Boolean =
    this?.hierarchy?.any { it.route == route } == true

private fun currentMonthRange(): Pair<Long, Long> {
    val zone = ZoneId.systemDefault()
    val range = CalendarDateRanges.month(YearMonth.now(zone), zone)
    return range.startInclusiveMillis to range.endExclusiveMillis
}

internal fun formatCalendarDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

private val keCurrencyFormat = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat =
        NumberFormat.getCurrencyInstance(Locale("en", "KE"))
}

private val manualCurrencyOptions = listOf("KES", "USD", "ZAR", "EUR", "GBP")

internal fun formatMoney(cents: Long, currency: String = "KES"): String {
    val amount = BigDecimal.valueOf(cents, 2)
    if (currency.isBlank() || currency.equals("KES", ignoreCase = true)) {
        return keCurrencyFormat.get()!!.format(amount)
    }
    return foreignCurrencyFormat(currency).format(amount)
}

private fun foreignCurrencyFormat(currency: String): NumberFormat =
    NumberFormat.getCurrencyInstance(Locale.US).apply {
        runCatching { this.currency = java.util.Currency.getInstance(currency.uppercase()) }
    }

internal fun formatDate(timestamp: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(timestamp))

internal fun String.toCentsOrNull(): Long? =
    runCatching { BigDecimal(trim()).movePointRight(2).longValueExact() }.getOrNull()

private fun Long.toKesString(): String = BigDecimal.valueOf(this, 2).toPlainString()

private fun csvField(value: String): String =
    "\"${value.replace("\"", "\"\"")}\""

