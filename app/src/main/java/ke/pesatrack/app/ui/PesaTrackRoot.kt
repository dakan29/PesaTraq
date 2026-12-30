package ke.pesatrack.app.ui
import androidx.compose.ui.platform.LocalResources

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import kotlinx.coroutines.delay
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import ke.pesatrack.app.AppLaunchKind
import ke.pesatrack.app.AppLaunchRequest
import ke.pesatrack.app.BuildConfig
import ke.pesatrack.app.data.backup.BackupRepository
import ke.pesatrack.app.data.backup.EncryptedTransactionBackup
import ke.pesatrack.app.data.backup.UpdateRecoveryResult
import ke.pesatrack.app.data.backup.UpdateSafetyManager
import ke.pesatrack.app.data.db.AiInsightEntity
import ke.pesatrack.app.data.db.BudgetItemEntity
import ke.pesatrack.app.data.db.DbKeyProvider
import ke.pesatrack.app.data.db.InsightKeywordRuleEntity
import ke.pesatrack.app.data.db.PayoutPlanEntity
import ke.pesatrack.app.data.planning.PayoutPlanManager
import ke.pesatrack.app.data.settings.AppSettingsState
import ke.pesatrack.app.data.settings.LaunchPage
import ke.pesatrack.app.data.sms.SimLabelStore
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
import ke.pesatrack.app.data.security.AppLockAuthenticator
import ke.pesatrack.app.data.security.AppLockState
import ke.pesatrack.app.data.settings.ThemeState
import ke.pesatrack.app.data.share.SharedImportCoordinator
import ke.pesatrack.app.data.share.SharedImportSaveResult
import ke.pesatrack.app.data.share.SharedTransactionDraft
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
import ke.pesatrack.app.data.widget.WidgetPreferences
import ke.pesatrack.app.data.widget.WidgetUpdater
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
    darkTheme: Boolean,
    appLockState: AppLockState,
    widgetPreferences: WidgetPreferences,
    widgetUpdater: WidgetUpdater,
    sharedImportCoordinator: SharedImportCoordinator,
    launchRequest: AppLaunchRequest?,
    onLaunchConsumed: (Long) -> Unit
) {
    val resources = LocalResources.current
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
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onboardingState = remember(context) { OnboardingState(context) }
    val appSettingsState = remember(context) { AppSettingsState(context) }
    val updateSafetyManager = remember(context) { UpdateSafetyManager(context, DbKeyProvider(context)) }
    val payoutPlanManager = remember(context) { PayoutPlanManager(context) }
    val defaultLaunchPage by appSettingsState.defaultLaunchPage.collectAsState(initial = null)
    val hideBalancesByDefault by appSettingsState.hideBalancesByDefault.collectAsState(initial = true)
    var balancesRevealed by remember { mutableStateOf(false) }
    var onboardingComplete by remember { mutableStateOf<Boolean?>(null) }
    var pendingAddExpense by remember { mutableStateOf(false) }
    var shareImportState by remember { mutableStateOf<SharedImportUiState?>(null) }
    var shareSaving by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, widgetUpdater, onboardingComplete) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                balancesRevealed = false
                scope.launch(Dispatchers.IO) {
                    try {
                        widgetUpdater.updateAll()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not refresh home-screen widget", error)
                    }
                    if (onboardingComplete == true) {
                        // Keep an encrypted copy of the latest local data while the app is
                        // closed for a Google Play update. The next launch verifies or
                        // restores it, then deletes the copy.
                        updateSafetyManager.saveBeforeUpdate(database, senderAllowlist, budgetNotifications)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) {
            updateSafetyManager.verifyAndRecover(database, senderAllowlist, budgetNotifications)
        }
        when (result) {
            UpdateRecoveryResult.RESTORED -> {
                refreshToken++
                snackbar.showSnackbar(resources.getString(R.string.update_recovery_restored))
            }
            UpdateRecoveryResult.FAILED -> {
                Log.w("PesaTrack", "Update safety snapshot could not be verified")
            }
            else -> Unit
        }
        withContext(Dispatchers.IO) {
            runCatching { payoutPlanManager.refreshAndNotify(database) }
        }
    }

    fun revealBalances() {
        if (!AppLockAuthenticator.canAuthenticate(context)) {
            balancesRevealed = true
            return
        }
        val activity = context.findFragmentActivityForReveal()
        if (activity == null) {
            balancesRevealed = true
            return
        }
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(resources.getString(R.string.balance_reveal_title))
            .setSubtitle(resources.getString(R.string.balance_reveal_subtitle))
            .setAllowedAuthenticators(AppLockAuthenticator.allowedAuthenticators())
            .setConfirmationRequired(false)
            .build()
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    balancesRevealed = true
                }
            }
        ).authenticate(promptInfo)
    }

    LaunchedEffect(onboardingState) {
        onboardingComplete = onboardingState.isComplete()
    }

    val updateChecker = remember(context) { if (BuildConfig.PLAY_BUILD) null else UpdateChecker(context) }
    var startupUpdate by remember { mutableStateOf<UpdateInfo?>(null) }

    // Check once per launch. Failures stay silent so the app remains usable offline.
    // Play builds skip the GitHub APK check entirely; Google Play handles updates.
    LaunchedEffect(updateChecker) {
        val checker = updateChecker ?: return@LaunchedEffect
        val result = checker.check()
        if (result is UpdateCheckResult.Available && !checker.isDeclined(result.info.versionCode)) {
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
            try {
                withContext(Dispatchers.IO) { widgetUpdater.updateAll() }
            } catch (error: Exception) {
                Log.e("PesaTrack", "Could not refresh home-screen widget", error)
            }
        } catch (error: Exception) {
            Log.e("PesaTrack", "Failed to load dashboard data", error)
            snackbar.showSnackbar(resources.getString(R.string.load_data_failed))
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
                    payoutPlanManager.refreshAndNotify(database)
                } catch (error: Exception) {
                    Log.e("PesaTrack", "Could not check money alerts", error)
                }
                snackbar.showSnackbar(resources.getString(R.string.import_complete, summary.processed, summary.total))
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            } catch (error: SecurityException) {
                snackbar.showSnackbar(resources.getString(R.string.import_permission_error))
            } catch (error: Exception) {
                Log.e("PesaTrack", "SMS import failed", error)
                snackbar.showSnackbar(resources.getString(R.string.import_failed, error.localizedMessage ?: error.javaClass.simpleName))
            } finally {
                importing = false
            }
        }
    }

    val smsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted[Manifest.permission.READ_SMS] == true) importMessages()
        else scope.launch { snackbar.showSnackbar(resources.getString(R.string.import_permission_error)) }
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

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun saveSharedDraft(draft: SharedTransactionDraft) {
        if (shareSaving) return
        shareSaving = true
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) { sharedImportCoordinator.save(draft) }
            } catch (error: Exception) {
                Log.e("PesaTrack", "Could not save shared transaction", error)
                SharedImportSaveResult.Failed(error.localizedMessage)
            }
            shareSaving = false
            when (result) {
                is SharedImportSaveResult.Saved -> {
                    shareImportState = null
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    refreshToken++
                    snackbar.showSnackbar(resources.getString(R.string.shared_import_saved))
                }
                SharedImportSaveResult.Duplicate -> {
                    shareImportState = null
                    snackbar.showSnackbar(resources.getString(R.string.shared_import_duplicate))
                }
                is SharedImportSaveResult.Failed -> {
                    Log.e("PesaTrack", "Shared transaction save failed: ${result.message}")
                    snackbar.showSnackbar(resources.getString(R.string.shared_import_save_failed))
                }
            }
        }
    }

    LaunchedEffect(launchRequest, onboardingComplete) {
        val request = launchRequest ?: return@LaunchedEffect
        if (onboardingComplete != true) return@LaunchedEffect
        when (request.kind) {
            AppLaunchKind.IMPORT_SMS -> {
                requestSmsImport()
                onLaunchConsumed(request.id)
            }
            AppLaunchKind.ADD_EXPENSE -> {
                pendingAddExpense = true
                navigateToTab("transactions")
                onLaunchConsumed(request.id)
            }
            AppLaunchKind.OPEN_INSIGHTS -> {
                navigateToTab("insights")
                onLaunchConsumed(request.id)
            }
            AppLaunchKind.OPEN_FREEDOM -> {
                navigateToTab("freedom")
                onLaunchConsumed(request.id)
            }
            AppLaunchKind.SHARE_TEXT -> {
                val sharedText = request.sharedText.orEmpty()
                val aiPrefs = ke.pesatrack.app.data.settings.AiInsightsPreferences(context)
                if (aiPrefs.awaitingReply() && sharedText.isNotBlank()) {
                    val prompt = aiPrefs.consumeAwaitingReply().orEmpty()
                    withContext(Dispatchers.IO) {
                        database.aiInsightDao().save(
                            AiInsightEntity(
                                prompt = prompt,
                                response = sharedText.trim(),
                                createdAt = System.currentTimeMillis()
                            )
                        )
                    }
                    navigateToTab("insights")
                    refreshToken++
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    snackbar.showSnackbar(resources.getString(R.string.insights_ai_reply_saved))
                } else {
                    shareImportState = SharedImportUiState.Loading
                    val preview = withContext(Dispatchers.IO) {
                        sharedImportCoordinator.preview(sharedText)
                    }
                    shareImportState = preview.toUiState()
                }
                onLaunchConsumed(request.id)
            }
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
    if (defaultLaunchPage == null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            CenterProgress()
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
            startDestination = defaultLaunchPage?.route ?: "home",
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
                    onTransactions = { navController.navigate("transactions") },
                    onCategory = { categoryId ->
                        navController.navigate("transactions?categoryId=$categoryId")
                    },
                    balancesHidden = hideBalancesByDefault && !balancesRevealed,
                    onRevealBalances = ::revealBalances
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
                WalletsScreen(
                    data = data,
                    loading = loading,
                    database = database,
                    refreshToken = refreshToken,
                    balancesHidden = hideBalancesByDefault && !balancesRevealed,
                    onRevealBalances = ::revealBalances
                ) { navController.popBackStack() }
            }
            composable(
                route = "transactions?categoryId={categoryId}",
                arguments = listOf(
                    navArgument("categoryId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                TransactionsScreen(
                    data = data,
                    loading = loading,
                    database = database,
                    refreshToken = refreshToken,
                    snackbar = snackbar,
                    scope = scope,
                    initialCategoryId = entry.arguments?.getLong("categoryId")?.takeIf { it >= 0L },
                    openAddExpense = pendingAddExpense,
                    onOpenAddExpenseHandled = { pendingAddExpense = false }
                ) { refreshToken++ }
            }
            composable("budgets") {
                BudgetsScreen(data, loading, database, snackbar) { refreshToken++ }
            }
            composable("insights") {
                InsightsDashboardScreen(
                    data = data,
                    loading = loading,
                    database = database,
                    refreshToken = refreshToken,
                    onOpenTransactions = { navController.navigate("transactions") },
                    onRefresh = { refreshToken++ }
                )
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
                    onCheckUpdates = if (BuildConfig.PLAY_BUILD) null else ({ navController.navigate("update") }),
                    appLockState = appLockState,
                    widgetPreferences = widgetPreferences,
                    widgetUpdater = widgetUpdater
                )
            }
            updateChecker?.let { checker ->
                composable("update") {
                    UpdateScreen(
                        checker = checker,
                        onBack = { navController.popBackStack() },
                        onBeforeInstall = {
                            withContext(Dispatchers.IO) {
                                updateSafetyManager.saveBeforeUpdate(
                                    database,
                                    senderAllowlist,
                                    budgetNotifications
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    shareImportState?.let { state ->
        SharedImportDialog(
            state = state,
            saving = shareSaving,
            onDismiss = { if (!shareSaving) shareImportState = null },
            onSave = {
                val confirm = state as? SharedImportUiState.Confirm
                if (confirm != null) saveSharedDraft(confirm.draft)
            }
        )
    }

    if (!BuildConfig.PLAY_BUILD) startupUpdate?.let { info ->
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
                        updateChecker?.decline(info.versionCode)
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
    onTransactions: () -> Unit,
    onCategory: (Long) -> Unit,
    balancesHidden: Boolean,
    onRevealBalances: () -> Unit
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
            WalletCard(
                wallet = data.wallet,
                hidden = balancesHidden,
                onReveal = onRevealBalances
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryTile(
                    title = stringResource(R.string.income),
                    cents = data.summary.incomeCents,
                    iconRes = R.drawable.ic_arrow_downward,
                    positive = true,
                    onClick = onIncome,
                    modifier = Modifier.weight(1f),
                    hidden = balancesHidden
                )
                SummaryTile(
                    title = stringResource(R.string.expenses),
                    cents = data.summary.expenseCents,
                    iconRes = R.drawable.ic_arrow_upward,
                    positive = false,
                    modifier = Modifier.weight(1f),
                    hidden = balancesHidden,
                    onClick = onRevealBalances
                )
            }
            NetCard(data.summary, balancesHidden)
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
                val categoryName = data.categories
                    .firstOrNull { it.id == transaction.categoryId }
                    ?.localizedName()
                    ?: stringResource(R.string.uncategorized)
                TransactionRow(
                    transaction,
                    data.categories,
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(
                            R.string.transactions_open_category,
                            categoryName
                        )
                    ) { onCategory(transaction.categoryId) }
                )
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
    balancesHidden: Boolean,
    onRevealBalances: () -> Unit,
    onBack: () -> Unit
) {
    var allTime by remember { mutableStateOf(false) }
    var allTimeTransactions by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var allTimeLoading by remember { mutableStateOf(false) }
    var selectedWallet by remember { mutableStateOf<Wallet?>(null) }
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
    val start = if (allTime) null else monthStart
    val end = if (allTime) null else monthEnd
    val summaries = remember(walletTransactions, categoryKinds, allTime) {
        Wallet.values().mapNotNull { wallet ->
            wallet.totalsFor(
                transactions = walletTransactions,
                categoryKinds = categoryKinds,
                start = start,
                end = end
            )
        }
    }
    val totalIncome = remember(summaries) { summaries.sumOf { it.incomeCents } }
    val totalExpense = remember(summaries) { summaries.sumOf { it.expenseCents } }
    val selected = selectedWallet
    BackHandler(enabled = selected != null) { selectedWallet = null }

    if (selected != null) {
        val rows = remember(walletTransactions, categoryKinds, selected, allTime) {
            walletRowsFor(selected, walletTransactions, start, end)
        }
        val incomeRows = remember(rows, categoryKinds) {
            rows.filter { categoryKinds[it.categoryId] == CategoryKind.INCOME }
        }
        val expenseRows = remember(rows, categoryKinds) {
            rows.filter { categoryKinds[it.categoryId] == CategoryKind.EXPENSE }
        }
        WalletDetailScreen(
            wallet = selected,
            totals = summaries.firstOrNull { it.wallet == selected },
            incomeRows = incomeRows,
            expenseRows = expenseRows,
            categories = data.categories,
            loading = loading || (allTime && allTimeLoading),
            allTime = allTime,
            balancesHidden = balancesHidden,
            onRevealBalances = onRevealBalances,
            onPeriodChange = { allTime = it },
            onBack = { selectedWallet = null }
        )
        return
    }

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
            balancesHidden -> Card(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(MaterialTheme.spacing.medium),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(R.string.balance_hidden_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(R.string.balance_hidden_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onRevealBalances) {
                        Text(stringResource(R.string.balance_reveal))
                    }
                }
            }
            else -> {
                WalletCombinedCard(totalIncome, totalExpense)
                summaries.forEach { totals ->
                    WalletTotalsCard(totals) { selectedWallet = totals.wallet }
                }
            }
        }
    }
}

@Composable
private fun WalletDetailScreen(
    wallet: Wallet,
    totals: WalletTotals?,
    incomeRows: List<TransactionEntity>,
    expenseRows: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    loading: Boolean,
    allTime: Boolean,
    balancesHidden: Boolean,
    onRevealBalances: () -> Unit,
    onPeriodChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val incomeCents = totals?.incomeCents ?: 0L
    val expenseCents = totals?.expenseCents ?: 0L
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
    ) {
        item {
            DetailHeader(walletLabel(wallet), onBack)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InsightPeriodButton(
                    stringResource(R.string.month_current),
                    !allTime,
                    Modifier.weight(1f)
                ) { onPeriodChange(false) }
                InsightPeriodButton(
                    stringResource(R.string.period_all_time),
                    allTime,
                    Modifier.weight(1f)
                ) { onPeriodChange(true) }
            }
        }
        if (loading) {
            item { CenterProgress() }
        } else {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(MaterialTheme.spacing.medium),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            stringResource(R.string.wallet_transaction_count, totals?.count ?: 0),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (balancesHidden) {
                            Text(
                                stringResource(R.string.balance_hidden_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onRevealBalances) {
                                Text(stringResource(R.string.balance_reveal))
                            }
                        } else {
                            WalletSummaryRows(incomeCents, expenseCents)
                        }
                    }
                }
            }
            if (incomeRows.isEmpty() && expenseRows.isEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.wallets_empty),
                            Modifier.padding(MaterialTheme.spacing.medium)
                        )
                    }
                }
            }
            if (incomeRows.isNotEmpty()) {
                item {
                    WalletSectionHeader(
                        label = stringResource(R.string.income),
                        cents = incomeCents,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(incomeRows, key = { it.id }) { transaction ->
                    TransactionRow(transaction, categories)
                }
            }
            if (expenseRows.isNotEmpty()) {
                item {
                    WalletSectionHeader(
                        label = stringResource(R.string.expenses),
                        cents = expenseCents,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                items(expenseRows, key = { it.id }) { transaction ->
                    TransactionRow(transaction, categories)
                }
            }
        }
    }
}

@Composable
private fun WalletSectionHeader(label: String, cents: Long, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            formatMoney(cents),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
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
    val rows = walletRowsFor(this, transactions, start, end)
    val income = rows
        .filter { categoryKinds[it.categoryId] == CategoryKind.INCOME }
        .sumOf { it.amountCents }
    val expense = rows
        .filter { categoryKinds[it.categoryId] == CategoryKind.EXPENSE }
        .sumOf { it.amountCents + it.feeCents }
    return if (income == 0L && expense == 0L) null
    else WalletTotals(this, income, expense, rows.size)
}

private fun walletRowsFor(
    wallet: Wallet,
    transactions: List<TransactionEntity>,
    start: Long?,
    end: Long?
): List<TransactionEntity> = transactions.filter { transaction ->
    transaction.currency.equals("KES", ignoreCase = true) &&
        (start == null || transaction.timestamp >= start) &&
        (end == null || transaction.timestamp < end) &&
        walletOf(
            transaction.sender,
            transaction.source,
            transaction.counterparty,
            transaction.rawBody
        ) == wallet
}

@Composable
private fun WalletSummaryRows(incomeCents: Long, expenseCents: Long) {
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
            WalletSummaryRows(incomeCents, expenseCents)
        }
    }
}

@Composable
private fun WalletTotalsCard(totals: WalletTotals, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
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
            Text(
                stringResource(R.string.wallets_tap_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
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
private fun WalletCard(
    wallet: WalletSnapshot,
    hidden: Boolean = false,
    onReveal: (() -> Unit)? = null
) {
    if (!wallet.hasData) return
    val net = wallet.netPositionCents ?: return
    val masks = hidden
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
                    Modifier.padding(start = 8.dp).weight(1f),
                    style = MaterialTheme.typography.titleSmall
                )
                if (masks && onReveal != null) {
                    TextButton(onClick = onReveal) {
                        Text(
                            stringResource(R.string.balance_reveal),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
            Text(
                if (masks) "••••" else formatMoney(net),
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
                WalletStat(
                    stringResource(R.string.wallet_balance),
                    if (masks) null else wallet.mpesaBalanceCents,
                    masked = masks
                )
                if (wallet.airtelBalanceCents != null) {
                    WalletStat(
                        stringResource(R.string.wallet_airtel_balance),
                        if (masks) null else wallet.airtelBalanceCents,
                        masked = masks
                    )
                }
                if (wallet.fulizaOwedCents > 0L) {
                    WalletStat(
                        stringResource(R.string.fuliza_owed),
                        if (masks) null else wallet.fulizaOwedCents,
                        masked = masks
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletStat(label: String, cents: Long?, masked: Boolean = false) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
        )
        Text(
            if (masked) "••••" else cents?.let(::formatMoney) ?: "—",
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
    onClick: (() -> Unit)? = null,
    hidden: Boolean = false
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
                if (hidden) "••••" else formatMoney(cents),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun NetCard(summary: PeriodSummary, hidden: Boolean = false) {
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
                if (hidden) "••••" else formatMoney(net),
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
    val context = LocalContext.current
    val smsPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> onContinue() }
    Column(
        Modifier.fillMaxSize().padding(28.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineLarge)
        Text(
            stringResource(R.string.onboarding_description),
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyLarge
        )
        Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.onboarding_privacy_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    stringResource(R.string.onboarding_privacy),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    stringResource(R.string.onboarding_security_plain),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Button(
            onClick = {
                if (ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_SMS
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    onContinue()
                } else {
                    smsPermission.launch(
                        arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        ) {
            Text(stringResource(R.string.onboarding_allow_sms))
        }
        TextButton(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.onboarding_skip_sms))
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
    initialCategoryId: Long? = null,
    openAddExpense: Boolean = false,
    onOpenAddExpenseHandled: () -> Unit = {},
    onChanged: () -> Unit
) {
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }
    var pendingCategoryChange by remember {
        mutableStateOf<Pair<TransactionEntity, CategoryEntity>?>(null)
    }
    var search by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<TransactionEntity>?>(null) }
    var searchLoading by remember { mutableStateOf(false) }
    var selectedSim by remember { mutableStateOf<String?>(null) }
    var selectedCategoryId by remember(initialCategoryId) { mutableStateOf(initialCategoryId) }
    var showAddExpense by remember { mutableStateOf(false) }
    LaunchedEffect(openAddExpense) {
        if (openAddExpense) {
            showAddExpense = true
            onOpenAddExpenseHandled()
        }
    }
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
    LaunchedEffect(search, refreshToken) {
        val query = search.trim()
        if (query.isBlank()) {
            searchResults = null
            searchLoading = false
        } else {
            searchLoading = true
            delay(250)
            searchResults = withContext(Dispatchers.IO) {
                database.transactionDao().searchVisible(query)
            }
            searchLoading = false
        }
    }
    val simLabels = remember(allTransactions) {
        allTransactions.mapNotNull { it.simLabel?.takeIf(String::isNotBlank) }.distinct().sorted()
    }
    val visibleTransactions = remember(allTransactions, searchResults, search, selectedCategoryId, selectedSim) {
        val query = search.trim()
        val source = if (query.isBlank()) allTransactions else searchResults.orEmpty()
        source.filter { transaction ->
            (selectedCategoryId == null || transaction.categoryId == selectedCategoryId) &&
                (selectedSim == null || transaction.simLabel == selectedSim)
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
        if (simLabels.isNotEmpty()) {
            item(key = "sim_filter") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedSim == null,
                        onClick = { selectedSim = null },
                        label = { Text(stringResource(R.string.sim_all)) }
                    )
                    simLabels.forEach { label ->
                        FilterChip(
                            selected = selectedSim == label,
                            onClick = { selectedSim = if (selectedSim == label) null else label },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
        val categoryFilterId = selectedCategoryId
        if (categoryFilterId != null) {
            item(key = "category_filter") {
                val categoryName = data.categories
                    .firstOrNull { it.id == categoryFilterId }
                    ?.localizedName()
                    ?: stringResource(R.string.uncategorized)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        stringResource(R.string.transactions_category_filter, categoryName),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { selectedCategoryId = null }) {
                        Text(stringResource(R.string.all_categories))
                    }
                }
            }
        }
        when {
            transactionsLoading || loading || (search.isNotBlank() && searchLoading && searchResults == null) ->
                item { CenterProgress() }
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
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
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
                                resources.getString(R.string.manual_expense_default_name)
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
                        snackbar.showSnackbar(resources.getString(R.string.manual_expense_saved))
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not add manual expense", error)
                        snackbar.showSnackbar(
                            error.localizedMessage ?: resources.getString(R.string.manual_expense_failed)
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
            Column(Modifier.height(420.dp).verticalScroll(rememberScrollState())) {
                Text(transaction.counterparty, style = MaterialTheme.typography.titleMedium)
                Text(
                    formatMoney(transaction.amountCents + transaction.feeCents, transaction.currency),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.transaction_time, formatDate(transaction.timestamp)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.transaction_sender, transaction.sender),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                transaction.simLabel?.takeIf(String::isNotBlank)?.let { label ->
                    Text(
                        stringResource(R.string.transaction_sim, label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                transaction.reference?.takeIf(String::isNotBlank)?.let { ref ->
                    Text(
                        stringResource(R.string.transaction_reference, ref),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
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
                val simSuffix = transaction.simLabel?.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty()
                Text(
                    "$category · ${formatDate(transaction.timestamp)}$simSuffix",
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

private data class BudgetItemDraft(val name: String, val amount: String)

@Composable
private fun BudgetsScreen(
    data: HomeData,
    loading: Boolean,
    database: AppDatabase,
    snackbar: SnackbarHostState,
    onChanged: () -> Unit
) {
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var selectedGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var budgetItems by remember { mutableStateOf<Map<Long, List<BudgetItemEntity>>>(emptyMap()) }
    var budgetSpent by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(data.budgets, data.categories, data.summary, reloadKey) {
        val loadedItems = withContext(Dispatchers.IO) {
            database.budgetItemDao().all().groupBy { it.budgetId }
        }
        val zone = ZoneId.systemDefault()
        val nowMonth = YearMonth.now(zone)
        val loadedSpent = withContext(Dispatchers.IO) {
            data.budgets.associate { budget ->
                val months = budget.periodMonths.coerceAtLeast(1)
                val start = CalendarDateRanges.month(
                    nowMonth.minusMonths((months - 1).toLong()),
                    zone
                ).startInclusiveMillis
                val end = CalendarDateRanges.month(nowMonth, zone).endExclusiveMillis
                val spent = if (budget.categoryId == null) {
                    database.transactionDao().summary(start, end).expenseCents
                } else {
                    database.transactionDao().expenseTotalsByCategory(start, end)
                        .firstOrNull { it.categoryId == budget.categoryId }?.totalCents ?: 0L
                }
                budget.id to spent
            }
        }
        budgetItems = loadedItems
        budgetSpent = loadedSpent
    }
    ScreenColumn {
        Text(stringResource(R.string.tab_budgets), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.month_current), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                editingBudget = null
                showBudgetDialog = true
            }, Modifier.weight(1f)) {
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
            val spent = budgetSpent[budget.id] ?: 0L
            val progress = if (budget.monthlyLimitCents <= 0) 0f
                else (spent.toFloat() / budget.monthlyLimitCents).coerceIn(0f, 1f)
            val items = budgetItems[budget.id].orEmpty()
            val accent = if (spent > budget.monthlyLimitCents && budget.monthlyLimitCents > 0) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                category?.localizedName() ?: stringResource(R.string.all_categories),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                stringResource(
                                    if (budget.periodMonths <= 1) R.string.budget_period_month
                                    else R.string.budget_period_months,
                                    budget.periodMonths
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            editingBudget = budget
                            showBudgetDialog = true
                        }) { Text(stringResource(R.string.edit_label)) }
                    }
                    Text(
                        stringResource(R.string.budget_spent, formatMoney(spent), formatMoney(budget.monthlyLimitCents)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        color = accent
                    )
                    items.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("• ${item.name}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                formatMoney(item.amountCents),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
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
        val editing = editingBudget
        CreateBudgetDialog(
            categories = data.categories.filter { it.kind == CategoryKind.EXPENSE },
            existingBudget = editing,
            existingItems = editing?.let { budgetItems[it.id].orEmpty() }.orEmpty(),
            existingBudgets = data.budgets,
            onDismiss = {
                showBudgetDialog = false
                editingBudget = null
            },
            onSave = { category, periodMonths, itemPairs ->
                scope.launch {
                    try {
                        val existingId = editing?.id
                            ?: category?.id?.let { database.budgetDao().forCategory(it)?.id }
                            ?: 0L
                        database.withTransaction {
                            val budgetId = database.budgetDao().save(
                                BudgetEntity(
                                    id = existingId,
                                    categoryId = category?.id,
                                    monthlyLimitCents = itemPairs.sumOf { it.second },
                                    periodMonths = periodMonths
                                )
                            )
                            database.budgetItemDao().deleteForBudget(budgetId)
                            itemPairs.forEach { (name, amount) ->
                                database.budgetItemDao().save(
                                    BudgetItemEntity(
                                        budgetId = budgetId,
                                        name = name,
                                        amountCents = amount
                                    )
                                )
                            }
                        }
                        showBudgetDialog = false
                        editingBudget = null
                        reloadKey++
                        onChanged()
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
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
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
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
    existingBudget: BudgetEntity?,
    existingItems: List<BudgetItemEntity>,
    existingBudgets: List<BudgetEntity>,
    onDismiss: () -> Unit,
    onSave: (CategoryEntity?, Int, List<Pair<String, Long>>) -> Unit
) {
    var selectedCategoryId by remember(existingBudget) {
        mutableStateOf(existingBudget?.categoryId)
    }
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }
    var categoryMenu by remember { mutableStateOf(false) }
    var periodMonths by remember(existingBudget) {
        mutableIntStateOf((existingBudget?.periodMonths ?: 1).coerceAtLeast(1))
    }
    var items by remember(existingBudget, existingItems) {
        mutableStateOf(
            if (existingItems.isEmpty()) listOf(BudgetItemDraft("", ""))
            else existingItems.map { BudgetItemDraft(it.name, (it.amountCents / 100.0).let { value ->
                if (it.amountCents % 100L == 0L) (it.amountCents / 100L).toString() else value.toString()
            }) }
        )
    }
    val itemsValid = items.isNotEmpty() && items.all {
        it.name.isNotBlank() && (it.amount.toCentsOrNull() ?: 0L) > 0L
    }
    val totalCents = items.sumOf { it.amount.toCentsOrNull() ?: 0L }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(
                if (existingBudget == null) R.string.add_budget else R.string.edit_budget
            ))
        },
        text = {
            Column(
                Modifier.height(460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    OutlinedButton(onClick = { categoryMenu = true }, Modifier.fillMaxWidth()) {
                        Text(selectedCategory?.localizedName() ?: stringResource(R.string.all_categories))
                    }
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.all_categories)) },
                            onClick = {
                                selectedCategoryId = null
                                categoryMenu = false
                            }
                        )
                        categories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.localizedName()) },
                                onClick = {
                                    selectedCategoryId = category.id
                                    categoryMenu = false
                                }
                            )
                        }
                    }
                }
                if (existingBudget == null && selectedCategoryId != null &&
                    existingBudgets.any { it.categoryId == selectedCategoryId }
                ) {
                    Text(stringResource(R.string.budget_will_update), style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.budget_period_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 3, 6, 12).forEach { months ->
                        FilterChip(
                            selected = periodMonths == months,
                            onClick = { periodMonths = months },
                            label = {
                                Text(
                                    stringResource(
                                        if (months == 1) R.string.budget_period_month
                                        else R.string.budget_period_months,
                                        months
                                    )
                                )
                            }
                        )
                    }
                }
                Text(stringResource(R.string.budget_items_label), style = MaterialTheme.typography.labelLarge)
                items.forEachIndexed { index, draft ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draft.name,
                            onValueChange = { value ->
                                items = items.toMutableList().also {
                                    it[index] = draft.copy(name = value)
                                }
                            },
                            label = { Text(stringResource(R.string.budget_item_name)) },
                            modifier = Modifier.weight(1.4f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = draft.amount,
                            onValueChange = { value ->
                                items = items.toMutableList().also {
                                    it[index] = draft.copy(amount = value)
                                }
                            },
                            label = { Text(stringResource(R.string.budget_item_amount)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        if (items.size > 1) {
                            IconButton(onClick = {
                                items = items.toMutableList().also { it.removeAt(index) }
                            }) {
                                Icon(
                                    painterResource(R.drawable.ic_delete),
                                    contentDescription = stringResource(R.string.remove)
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { items = items + BudgetItemDraft("", "") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.budget_add_item)) }
                Text(
                    stringResource(R.string.budget_total_derived, formatMoney(totalCents)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (itemsValid) {
                        onSave(
                            selectedCategory,
                            periodMonths,
                            items.map { it.name.trim() to (it.amount.toCentsOrNull() ?: 0L) }
                        )
                    }
                },
                enabled = itemsValid && totalCents > 0L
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
    onCheckUpdates: (() -> Unit)?,
    appLockState: AppLockState,
    widgetPreferences: WidgetPreferences,
    widgetUpdater: WidgetUpdater
) {
    val resources = LocalResources.current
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
    val appSettingsState = remember(context) { AppSettingsState(context) }
    val simLabelStore = remember(context) { SimLabelStore(context) }
    val savedLaunchPage by appSettingsState.defaultLaunchPage.collectAsState(initial = LaunchPage.HOME)
    val hideBalances by appSettingsState.hideBalancesByDefault.collectAsState(initial = true)
    var launchMenuOpen by remember { mutableStateOf(false) }
    var simLabels by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var editingSimSlot by remember { mutableStateOf<Int?>(null) }
    var simReload by remember { mutableIntStateOf(0) }
    var customCategories by remember { mutableStateOf<List<CategoryEntity>>(emptyList()) }
    var categoryReload by remember { mutableIntStateOf(0) }
    var showAddCategory by remember { mutableStateOf(false) }
    LaunchedEffect(simReload) {
        simLabels = simLabelStore.labels()
    }
    LaunchedEffect(categoryReload) {
        customCategories = withContext(Dispatchers.IO) {
            database.categoryDao().all().filter { !it.isDefault }
        }
    }
    val appLockEnabled by appLockState.enabled.collectAsState(initial = true)
    val hideWidgetAmounts by widgetPreferences.hideAmounts.collectAsState(initial = true)
    val canUseAppLock = AppLockAuthenticator.canAuthenticate(context)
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
                        resources.getString(R.string.export_complete, exported),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                } catch (error: Exception) {
                    Log.e("PesaTrack", "Transaction CSV export failed", error)
                    android.widget.Toast.makeText(
                        context,
                        resources.getString(R.string.export_failed, error.localizedMessage ?: error.javaClass.simpleName),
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
                val snapshot = BackupRepository.load(
                    database,
                    senderAllowlist,
                    budgetNotifications
                )
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    EncryptedTransactionBackup.write(snapshot, passphrase, output)
                } ?: error("Unable to open the selected backup destination")
                snapshot.transactions.size
            }
            android.widget.Toast.makeText(
                context,
                resources.getString(R.string.backup_complete, backedUp),
                android.widget.Toast.LENGTH_LONG
            ).show()
        } catch (error: Exception) {
            passphrase.fill('\u0000')
            Log.e("PesaTrack", "Encrypted transaction backup failed", error)
            android.widget.Toast.makeText(
                context,
                resources.getString(R.string.backup_failed, error.localizedMessage ?: error.javaClass.simpleName),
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
        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(MaterialTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    stringResource(R.string.security_simple_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.security_simple_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_default_page_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_default_page_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                OutlinedButton(onClick = { launchMenuOpen = true }) {
                    Text(stringResource(savedLaunchPage.labelRes))
                }
                DropdownMenu(expanded = launchMenuOpen, onDismissRequest = { launchMenuOpen = false }) {
                    LaunchPage.entries.forEach { page ->
                        DropdownMenuItem(
                            text = { Text(stringResource(page.labelRes)) },
                            onClick = {
                                launchMenuOpen = false
                                scope.launch { appSettingsState.setDefaultLaunchPage(page) }
                            }
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_hide_balances_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_hide_balances_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = hideBalances,
                onCheckedChange = { hidden ->
                    scope.launch { appSettingsState.setHideBalancesByDefault(hidden) }
                }
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_app_lock_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_app_lock_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!canUseAppLock) {
                    Text(
                        stringResource(R.string.settings_app_lock_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Switch(
                checked = appLockEnabled && canUseAppLock,
                enabled = canUseAppLock,
                onCheckedChange = { enabled ->
                    scope.launch { appLockState.setEnabled(enabled) }
                }
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_widget_privacy_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_widget_privacy_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = hideWidgetAmounts,
                onCheckedChange = { hide ->
                    scope.launch {
                        widgetPreferences.setHideAmounts(hide)
                        try {
                            withContext(Dispatchers.IO) { widgetUpdater.updateAll() }
                        } catch (error: Exception) {
                            Log.e("PesaTrack", "Could not refresh home-screen widget", error)
                        }
                    }
                }
            )
        }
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
        Text(stringResource(R.string.sim_names_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.sim_names_description))
        listOf(0, 1).forEach { slot ->
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    stringResource(R.string.sim_slot_default, slot + 1) +
                        (simLabels[slot]?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { editingSimSlot = slot }) {
                    Text(stringResource(R.string.edit_label))
                }
            }
        }
        HorizontalDivider()
        Text(stringResource(R.string.custom_categories_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.custom_categories_description))
        if (customCategories.isNotEmpty()) {
            customCategories.forEach { category ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(category.localizedName(), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(
                            if (category.kind == CategoryKind.INCOME) R.string.category_kind_income
                            else R.string.category_kind_expense
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        OutlinedButton(
            onClick = { showAddCategory = true },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.add_custom_category)) }
        HorizontalDivider()
        Text(stringResource(R.string.feedback_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.feedback_description))
        OutlinedButton(
            onClick = { showFeedbackDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.feedback_open)) }
        if (onCheckUpdates != null) {
            HorizontalDivider()
            Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.update_check_description))
            OutlinedButton(
                onClick = onCheckUpdates,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.update_check)) }
        }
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
                        val inserted = BackupRepository.restore(
                            database = database,
                            snapshot = snapshot,
                            senderAllowlist = senderAllowlist,
                            budgetNotifications = budgetNotifications
                        )
                        onRefresh()
                        android.widget.Toast.makeText(
                            context,
                            resources.getString(R.string.restore_complete, inserted),
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    } catch (error: Exception) {
                        passphrase.fill('\u0000')
                        Log.e("PesaTrack", "Encrypted transaction backup restore failed", error)
                        android.widget.Toast.makeText(
                            context,
                            resources.getString(R.string.backup_failed, error.localizedMessage ?: error.javaClass.simpleName),
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    } finally {
                        restoreUri = null
                    }
                }
            }
        )
    }
    editingSimSlot?.let { slot ->
        SimNameDialog(
            slot = slot,
            current = simLabels[slot].orEmpty(),
            onDismiss = { editingSimSlot = null },
            onSave = { label ->
                val trimmed = label.trim()
                val fallback = resources.getString(R.string.sim_slot_default, slot + 1)
                val finalLabel = trimmed.ifEmpty { fallback }
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            simLabelStore.setLabel(slot, trimmed)
                            database.transactionDao().updateSimLabelBySlot(slot, finalLabel)
                        }
                        editingSimSlot = null
                        simReload++
                        onRefresh()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not save SIM name", error)
                        Toast.makeText(context, error.localizedMessage, Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
    if (showAddCategory) {
        AddCategoryDialog(
            onDismiss = { showAddCategory = false },
            onSave = { name, kind, colorHex ->
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            database.categoryDao().save(
                                CategoryEntity(
                                    name = name,
                                    nameSw = name,
                                    icon = "category",
                                    colorHex = colorHex,
                                    kind = kind,
                                    isDefault = false,
                                    sortOrder = 100 + customCategories.size
                                )
                            )
                        }
                        showAddCategory = false
                        categoryReload++
                        onRefresh()
                    } catch (error: Exception) {
                        Log.e("PesaTrack", "Could not save custom category", error)
                        Toast.makeText(context, error.localizedMessage, Toast.LENGTH_LONG).show()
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

@Composable
private fun SimNameDialog(
    slot: Int,
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sim_rename_title, slot + 1)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.sim_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onSave: (String, CategoryKind, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(CategoryKind.EXPENSE) }
    val colors = listOf("#EF6C00", "#2E7D32", "#1565C0", "#6A1B9A", "#C62828", "#00838F")
    var colorHex by remember { mutableStateOf(colors.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_custom_category)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.category_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == CategoryKind.EXPENSE,
                        onClick = { kind = CategoryKind.EXPENSE },
                        label = { Text(stringResource(R.string.category_kind_expense)) }
                    )
                    FilterChip(
                        selected = kind == CategoryKind.INCOME,
                        onClick = { kind = CategoryKind.INCOME },
                        label = { Text(stringResource(R.string.category_kind_income)) }
                    )
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    colors.forEach { hex ->
                        FilterChip(
                            selected = colorHex == hex,
                            onClick = { colorHex = hex },
                            label = { Text(hex) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), kind, colorHex) },
                enabled = name.isNotBlank()
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

private const val FEEDBACK_EMAIL = "dakan29@yahoo.com"
private const val FEEDBACK_SUBJECT = "PesaTraQ wish list"

@Composable
private fun FeedbackDialog(
    darkTheme: Boolean,
    senderAllowlist: SenderAllowlist,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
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
                            resources.getString(R.string.feedback_no_email_app),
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
    this?.hierarchy?.any { it.route?.substringBefore("?") == route } == true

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



private tailrec fun Context.findFragmentActivityForReveal(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is android.content.ContextWrapper -> baseContext.findFragmentActivityForReveal()
    else -> null
}
