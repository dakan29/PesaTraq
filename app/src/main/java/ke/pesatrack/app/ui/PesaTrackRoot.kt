package ke.pesatrack.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ke.pesatrack.app.R
import ke.pesatrack.app.data.backup.EncryptedTransactionBackup
import ke.pesatrack.app.data.backup.BackupSnapshot
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.BudgetEntity
import ke.pesatrack.app.data.db.CategoryEntity
import ke.pesatrack.app.data.db.CategorySpend
import ke.pesatrack.app.data.db.MerchantRuleEntity
import ke.pesatrack.app.data.db.PeriodSummary
import ke.pesatrack.app.data.db.RecurringItemEntity
import ke.pesatrack.app.data.db.SavingsGoalEntity
import ke.pesatrack.app.data.db.GoalContributionEntity
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.domain.MatchType
import ke.pesatrack.app.domain.RuleOrigin
import ke.pesatrack.app.data.sms.SenderAllowlist
import ke.pesatrack.app.data.sms.BudgetNotifications
import ke.pesatrack.app.data.sms.OnboardingState
import ke.pesatrack.app.data.sms.SmsImportCoordinator
import ke.pesatrack.app.data.sms.SmsMessageStore
import ke.pesatrack.app.data.sms.SmsReader
import ke.pesatrack.app.data.sms.ImportState
import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.RecurringDetector
import ke.pesatrack.app.ui.theme.spacing

private data class Tab(
    val route: String,
    val label: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private data class HomeData(
    val transactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val summary: PeriodSummary = PeriodSummary(0, 0, 0),
    val categorySpending: List<CategorySpend> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val recurring: List<RecurringItemEntity> = emptyList()
) {
    val expensesByCategory = categorySpending.associate { it.categoryId to it.totalCents }
}

@Composable
fun PesaTrackRoot(
    database: AppDatabase,
    smsReader: SmsReader,
    smsMessageStore: SmsMessageStore,
    senderAllowlist: SenderAllowlist,
    budgetNotifications: BudgetNotifications,
    importState: ImportState
) {
    val navController = rememberNavController()
    val tabs = listOf(
        Tab("home", R.string.tab_home, Icons.Default.Home),
        Tab("transactions", R.string.tab_transactions, Icons.Default.SwapHoriz),
        Tab("budgets", R.string.tab_budgets, Icons.Default.AccountBalanceWallet),
        Tab("insights", R.string.tab_insights, Icons.Default.Analytics),
        Tab("settings", R.string.tab_settings, Icons.Default.Settings)
    )
    val backStack by navController.currentBackStackEntryAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf(HomeData()) }
    var loading by remember { mutableStateOf(true) }
    var importing by remember { mutableStateOf(false) }
    var refreshToken by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val onboardingState = remember(context) { OnboardingState(context) }
    var onboardingComplete by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(onboardingState) {
        onboardingComplete = onboardingState.isComplete()
    }

    LaunchedEffect(refreshToken) {
        loading = true
        try {
            val (start, end) = currentMonthRange()
            val transactions = database.transactionDao().allVisible()
            val categories = database.categoryDao().all()
            RecurringDetector.detect(transactions, categories).forEach { detected ->
                val existing = database.recurringItemDao().byCounterpartyKey(detected.counterpartyKey)
                database.recurringItemDao().save(detected.copy(id = existing?.id ?: 0))
            }
            data = HomeData(
                transactions = transactions,
                categories = categories,
                summary = database.transactionDao().summary(start, end),
                categorySpending = database.transactionDao().expenseTotalsByCategory(start, end),
                budgets = database.budgetDao().all(),
                goals = database.savingsGoalDao().all(),
                recurring = database.recurringItemDao().active()
            )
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
            try {
                val summary = SmsImportCoordinator(smsReader, smsMessageStore).import(
                    afterDate = importState.lastImportedSmsDate()
                )
                summary.latestMessageDate?.let { importState.saveLastImportedSmsDate(it) }
                refreshToken++
                try {
                    budgetNotifications.notifyExceededBudgetsThisMonth(database)
                } catch (error: Exception) {
                    Log.e("PesaTrack", "Could not check budget notifications", error)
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
                        icon = { Icon(tab.icon, contentDescription = stringResource(tab.label)) },
                        label = { Text(stringResource(tab.label)) }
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
                HomeScreen(data, loading, ::requestSmsImport) {
                    navController.navigate("transactions")
                }
            }
            composable("transactions") {
                TransactionsScreen(data, loading, database, snackbar, scope) { refreshToken++ }
            }
            composable("budgets") {
                BudgetsScreen(data, loading, database, snackbar) { refreshToken++ }
            }
            composable("insights") {
                InsightsScreen(data, loading)
            }
            composable("settings") {
                SettingsScreen(
                    importing = importing,
                    senderAllowlist = senderAllowlist,
                    budgetNotifications = budgetNotifications,
                    database = database,
                    onImport = ::requestSmsImport,
                    onRefresh = { refreshToken++ }
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(data: HomeData, loading: Boolean, onImport: () -> Unit, onTransactions: () -> Unit) {
    ScreenColumn {
        Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.month_current), style = MaterialTheme.typography.titleMedium)
        if (loading) {
            CenterProgress()
        } else if (data.summary.transactionCount == 0) {
            Card {
                Column(Modifier.padding(MaterialTheme.spacing.large)) {
                    Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.home_empty_message), Modifier.padding(top = 8.dp))
                    Button(onClick = onImport, Modifier.padding(top = 16.dp)) {
                        Text(stringResource(R.string.import_sms))
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard(stringResource(R.string.income), data.summary.incomeCents, Modifier.weight(1f))
                SummaryCard(stringResource(R.string.expenses), data.summary.expenseCents, Modifier.weight(1f))
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.net_this_month), style = MaterialTheme.typography.titleMedium)
                    Text(
                        formatMoney(data.summary.incomeCents - data.summary.expenseCents),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(stringResource(R.string.transactions_count, data.summary.transactionCount))
                }
            }
            Text(stringResource(R.string.recent_transactions), style = MaterialTheme.typography.titleLarge)
            data.transactions.take(5).forEach { transaction ->
                TransactionRow(transaction, data.categories)
            }
            OutlinedButton(onClick = onTransactions, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.view_all_transactions))
            }
        }
        OutlinedButton(onClick = onImport, Modifier.fillMaxWidth(), enabled = !loading) {
            Text(stringResource(R.string.import_sms))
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
private fun SummaryCard(title: String, cents: Long, modifier: Modifier = Modifier) {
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
    snackbar: SnackbarHostState,
    scope: kotlinx.coroutines.CoroutineScope,
    onChanged: () -> Unit
) {
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }
    var search by remember { mutableStateOf("") }
    val visibleTransactions = data.transactions.filter {
        search.isBlank() || it.counterparty.contains(search, ignoreCase = true) ||
            it.note.contains(search, ignoreCase = true) ||
            it.reference.orEmpty().contains(search, ignoreCase = true)
    }
    ScreenColumn {
        Text(stringResource(R.string.tab_transactions), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.month_current), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text(stringResource(R.string.search_transactions)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        if (loading) CenterProgress()
        else if (data.transactions.isEmpty()) Text(stringResource(R.string.transactions_empty_title))
        else if (visibleTransactions.isEmpty()) Text(stringResource(R.string.no_matching_transactions))
        else visibleTransactions.forEach { transaction ->
            TransactionRow(transaction, data.categories, Modifier.clickable { selected = transaction })
        }
    }
    selected?.let { transaction ->
        CategoryPickerDialog(
            transaction = transaction,
            categories = data.categories,
            onDismiss = { selected = null },
            onSelect = { category ->
                scope.launch {
                    try {
                        database.transactionDao().updateCategory(transaction.id, category.id)
                        val learnedPattern = transaction.counterparty.trim()
                            .uppercase()
                            .replace(Regex("[^A-Z0-9]+"), " ")
                            .trim()
                        if (learnedPattern.isNotEmpty()) {
                            database.merchantRuleDao().save(
                                MerchantRuleEntity(
                                    pattern = learnedPattern,
                                    matchType = MatchType.EXACT,
                                    categoryId = category.id,
                                    origin = RuleOrigin.LEARNED,
                                    priority = 100
                                )
                            )
                        }
                        selected = null
                        onChanged()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not update transaction category", error)
                        snackbar.showSnackbar(error.localizedMessage ?: "Could not update category")
                    }
                }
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
                categories.filter { it.kind != CategoryKind.TRANSFER }.forEach { category ->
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
        CategoryKind.INCOME -> "+${formatMoney(transaction.amountCents)}"
        CategoryKind.EXPENSE -> "-${formatMoney(transaction.amountCents + transaction.feeCents)}"
        else -> formatMoney(transaction.amountCents + transaction.feeCents)
    }
    Card(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(transaction.counterparty, style = MaterialTheme.typography.titleMedium)
                Text("$category · ${formatDate(transaction.timestamp)}", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                amountLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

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
private fun InsightsScreen(data: HomeData, loading: Boolean) {
    ScreenColumn {
        Text(stringResource(R.string.tab_insights), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.month_current), style = MaterialTheme.typography.titleMedium)
        if (loading) CenterProgress()
        else if (data.summary.transactionCount == 0) Text(stringResource(R.string.insights_empty_title))
        else {
            SummaryCard(stringResource(R.string.net_this_month), data.summary.incomeCents - data.summary.expenseCents)
            Text(stringResource(R.string.spending_by_category), style = MaterialTheme.typography.titleLarge)
            data.categorySpending.forEach { category ->
                val share = if (data.summary.expenseCents <= 0L) 0f
                    else (category.totalCents.toFloat() / data.summary.expenseCents).coerceIn(0f, 1f)
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (isSwahili()) category.categoryNameSw else category.categoryName)
                        Text(formatMoney(category.totalCents))
                    }
                    LinearProgressIndicator(progress = { share }, Modifier.fillMaxWidth().padding(vertical = 6.dp))
                }
            }
            Text(
                stringResource(R.string.insight_summary, data.summary.transactionCount),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(stringResource(R.string.recurring_payments), style = MaterialTheme.typography.titleLarge)
            if (data.recurring.isEmpty()) {
                Text(stringResource(R.string.no_recurring_payments))
            } else {
                data.recurring.forEach { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(item.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.recurring_average, formatMoney(item.averageAmountCents)))
                            Text(stringResource(R.string.recurring_expected, formatDate(item.nextExpected)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    importing: Boolean,
    senderAllowlist: SenderAllowlist,
    budgetNotifications: BudgetNotifications,
    database: AppDatabase,
    onImport: () -> Unit,
    onRefresh: () -> Unit
) {
    var senders by remember { mutableStateOf(emptyList<String>()) }
    var newSender by remember { mutableStateOf("") }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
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
                    val transactions = database.transactionDao().allVisible()
                    val categories = database.categoryDao().all().associateBy { it.id }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                            writer.appendLine(
                                listOf(
                                    "date", "sender", "type", "amount_kes", "fee_kes",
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
                    }
                    android.widget.Toast.makeText(
                        context,
                        context.getString(R.string.export_complete, transactions.size),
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
    LaunchedEffect(senderAllowlist) { senders = senderAllowlist.senders().sorted() }
    LaunchedEffect(budgetNotifications) {
        notificationsEnabled = budgetNotifications.isEnabled()
    }
    LaunchedEffect(backupUri) {
        val uri = backupUri ?: return@LaunchedEffect
        val passphrase = backupPassword.toCharArray()
        backupPassword = ""
        try {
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
                budgetAlertsEnabled = budgetNotifications.isEnabled()
            )
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    EncryptedTransactionBackup.write(snapshot, passphrase, output)
                } ?: error("Unable to open the selected backup destination")
            }
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.backup_complete, transactions.size),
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
        Button(onClick = onImport, enabled = !importing, modifier = Modifier.fillMaxWidth()) {
            if (importing) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.importing), Modifier.padding(start = 8.dp))
            } else {
                Text(stringResource(R.string.import_sms))
            }
        }
        Text(stringResource(R.string.allowed_senders), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.sender_list_help), style = MaterialTheme.typography.bodySmall)
        senders.forEach { sender ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(sender, Modifier.weight(1f))
                TextButton(onClick = {
                    scope.launch {
                        try {
                            senderAllowlist.remove(sender)
                            senders = senderAllowlist.senders().sorted()
                            onRefresh()
                        } catch (error: IllegalArgumentException) {
                            Log.w("PesaTrack", "Refused to remove the final financial SMS sender", error)
                            android.widget.Toast.makeText(context, error.message, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text(stringResource(R.string.remove)) }
            }
        }
        OutlinedTextField(
            value = newSender,
            onValueChange = { newSender = it },
            label = { Text(stringResource(R.string.sender_name)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedButton(
            onClick = {
                scope.launch {
                    try {
                        senderAllowlist.add(newSender)
                        senders = senderAllowlist.senders().sorted()
                        newSender = ""
                    } catch (error: IllegalArgumentException) {
                        Log.w("PesaTrack", "Invalid sender entered", error)
                        android.widget.Toast.makeText(context, error.message, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
            enabled = newSender.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.add_sender)) }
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
private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        content = content
    )
}

@Composable
private fun CenterProgress() {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
    }
}

@Composable
private fun CategoryEntity.localizedName(): String =
    if (isSwahili()) nameSw else name

private fun isSwahili(): Boolean = Locale.getDefault().language == "sw"

private fun NavDestination?.isOnRoute(route: String): Boolean =
    this?.hierarchy?.any { it.route == route } == true

private fun currentMonthRange(): Pair<Long, Long> {
    val zone = ZoneId.systemDefault()
    val first = LocalDate.now(zone).withDayOfMonth(1)
    return first.atStartOfDay(zone).toInstant().toEpochMilli() to
        first.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
}

private fun formatMoney(cents: Long): String {
    val amount = BigDecimal.valueOf(cents, 2)
    return NumberFormat.getCurrencyInstance(Locale("en", "KE")).format(amount)
}

private fun formatDate(timestamp: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(timestamp))

private fun String.toCentsOrNull(): Long? =
    runCatching { BigDecimal(trim()).movePointRight(2).longValueExact() }.getOrNull()

private fun Long.toKesString(): String = BigDecimal.valueOf(this, 2).toPlainString()

private fun csvField(value: String): String =
    "\"${value.replace("\"", "\"\"")}\""

