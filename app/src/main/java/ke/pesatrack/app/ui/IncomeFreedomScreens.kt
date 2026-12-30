package ke.pesatrack.app.ui
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalConfiguration

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ke.pesatrack.app.R
import ke.pesatrack.app.ui.theme.spacing
import ke.pesatrack.app.data.alerts.AlertText
import ke.pesatrack.app.data.db.AlertStateEntity
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.DebtEntity
import ke.pesatrack.app.data.db.FreedomProfileEntity
import ke.pesatrack.app.data.db.IncomeDocumentEntity
import ke.pesatrack.app.data.db.IncomeEntryEntity
import ke.pesatrack.app.data.db.PayoutPlanEntity
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.data.income.DocumentType
import ke.pesatrack.app.data.income.ExtractedField
import ke.pesatrack.app.data.income.ParseIssue
import ke.pesatrack.app.data.income.ParsedDocument
import ke.pesatrack.app.data.income.StatementParser
import ke.pesatrack.app.data.planning.IncomeSource
import ke.pesatrack.app.data.planning.PayoutPlanManager
import ke.pesatrack.app.data.planning.PlannerSnapshot
import ke.pesatrack.app.data.sms.matchingCategory
import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.IncomeCategory
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import ke.pesatrack.app.domain.alerts.AlertEngine
import ke.pesatrack.app.domain.alerts.AlertInput
import ke.pesatrack.app.domain.alerts.AlertLevel
import ke.pesatrack.app.domain.alerts.AlertType
import ke.pesatrack.app.domain.alerts.BudgetCategoryInput
import ke.pesatrack.app.domain.alerts.MoneyAlert
import ke.pesatrack.app.domain.freedom.DebtPlan
import ke.pesatrack.app.domain.freedom.FreedomEngine
import ke.pesatrack.app.domain.freedom.FreedomInputs
import ke.pesatrack.app.domain.freedom.MilestoneKind
import ke.pesatrack.app.domain.freedom.PayoffStrategy
import ke.pesatrack.app.domain.freedom.ScenarioKind
import ke.pesatrack.app.domain.freedom.ScenarioProjection

private const val MAX_DOCUMENT_BYTES = 10 * 1024 * 1024
private const val WEEK_MILLIS = 7L * 24 * 60 * 60 * 1000

@Composable
private fun IncomeOverviewScreenInternal(
    data: HomeData,
    loading: Boolean,
    database: AppDatabase,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onFreedom: () -> Unit,
    onAlerts: () -> Unit,
    onDocuments: () -> Unit,
    onRefresh: () -> Unit
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    var photoHash by remember { mutableStateOf<String?>(null) }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            photoHash = sha256(bitmapToJpeg(bitmap))
            showAdd = true
        }
    }
    val planner = data.planner
    val ledger = remember(data.incomeEntries) { data.incomeEntries.sortedByDescending { it.timestamp } }
    val incomeTransactions = remember(data.monthTransactions, data.categories) {
        val incomeCategoryIds = data.categories
            .filter { it.kind == CategoryKind.INCOME }
            .mapTo(hashSetOf()) { it.id }
        data.monthTransactions
            .filter {
                it.currency.equals("KES", ignoreCase = true) && it.categoryId in incomeCategoryIds
            }
            .sortedByDescending { it.timestamp }
    }
    val smsIncomeTotal = remember(incomeTransactions) { incomeTransactions.sumOf { it.amountCents } }

    ScreenColumn {
        DetailHeader(stringResource(R.string.income), onBack)
        if (loading || planner == null) {
            CenterProgress()
        } else {
            Card(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(MaterialTheme.spacing.medium),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        stringResource(R.string.income_smart_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        stringResource(R.string.income_planning_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        formatMoney(planner.planningIncomeCents),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(
                            if (planner.incomeSummary.stable) R.string.income_stable
                            else R.string.income_variable
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        stringResource(
                            if (planner.incomeSource == IncomeSource.LEDGER) R.string.income_source_ledger
                            else R.string.income_source_sms
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IncomeAverageCell(stringResource(R.string.income_avg_3), planner.incomeSummary.average3Cents, Modifier.weight(1f))
                        IncomeAverageCell(stringResource(R.string.income_avg_6), planner.incomeSummary.average6Cents, Modifier.weight(1f))
                        IncomeAverageCell(stringResource(R.string.income_avg_12), planner.incomeSummary.average12Cents, Modifier.weight(1f))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { photoHash = null; showAdd = true }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.income_add))
                }
                OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.income_import))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { photoLauncher.launch(null) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.income_take_photo))
                }
                OutlinedButton(onClick = onDocuments, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.income_documents, data.incomeDocuments.size))
                }
            }
            OutlinedButton(onClick = onFreedom, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.freedom_dashboard))
            }
            if (planner.alerts.isNotEmpty()) {
                OutlinedButton(onClick = onAlerts, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.alerts_open, planner.alerts.size))
                }
            }
            Text(
                stringResource(R.string.income_ledger_title),
                style = MaterialTheme.typography.titleLarge
            )
            if (ledger.isEmpty()) {
                Text(
                    stringResource(R.string.income_no_entries),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ledger.forEach { entry ->
                    IncomeEntryRow(
                        entry = entry,
                        onDelete = {
                            scope.launch {
                                try {
                                    database.incomeDao().delete(entry.id)
                                    onRefresh()
                                } catch (error: Exception) {
                                    snackbar.showSnackbar(
                                        resources.getString(R.string.income_save_failed)
                                    )
                                }
                            }
                        }
                    )
                }
            }
            if (incomeTransactions.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    stringResource(R.string.income_sms_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    stringResource(R.string.income_sms_total, formatMoney(smsIncomeTotal)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                incomeTransactions.take(8).forEach { transaction ->
                    val category = data.categories.firstOrNull { it.id == transaction.categoryId }
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    transaction.counterparty,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${category?.localizedName().orEmpty()} · ${formatDate(transaction.timestamp)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                formatMoney(transaction.amountCents),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
    if (showAdd) {
        AddIncomeDialog(
            database = database,
            photoHash = photoHash,
            onDismiss = { showAdd = false; photoHash = null },
            onSaved = {
                showAdd = false
                photoHash = null
                scope.launch { snackbar.showSnackbar(resources.getString(R.string.income_saved)) }
                onRefresh()
            }
        )
    }
}

@Composable
internal fun IncomeOverviewScreen(
    data: HomeData,
    loading: Boolean,
    database: AppDatabase,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onFreedom: () -> Unit,
    onAlerts: () -> Unit,
    onDocuments: () -> Unit,
    onRefresh: () -> Unit
) {
    IncomeOverviewScreenInternal(
        data, loading, database, snackbar, scope, onBack, onImport, onFreedom, onAlerts,
        onDocuments, onRefresh
    )
}

@Composable
private fun IncomeAverageCell(label: String, cents: Long, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatMoney(cents), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun IncomeEntryRow(entry: IncomeEntryEntity, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        incomeCategoryLabel(entry.category),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (entry.recurring) {
                        Text(
                            " · ${stringResource(R.string.income_recurring_badge)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!entry.includedInIncome || !entry.category.countsAsIncome) {
                        Text(
                            " · ${stringResource(R.string.income_excluded_badge)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (entry.description.isNotBlank()) {
                    Text(
                        entry.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    formatDate(entry.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                formatMoney(entry.amountCents, entry.currency),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onDelete) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.remove)
                )
            }
        }
    }
}

@Composable
private fun AddIncomeDialog(
    database: AppDatabase,
    photoHash: String?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var category by remember { mutableStateOf(IncomeCategory.SALARY) }
    var categoryMenu by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var recurring by remember { mutableStateOf(category != IncomeCategory.BONUS) }
    var included by remember { mutableStateOf(true) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var documentType by remember { mutableStateOf(DocumentType.PAYSLIP) }
    var docTypeMenu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val amountCents = amount.toCentsOrNull()
    val valid = amountCents != null && amountCents > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (photoHash != null) R.string.income_manual_photo_title
                    else R.string.income_manual_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (photoHash != null) {
                    Text(
                        stringResource(R.string.income_photo_ocr_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { docTypeMenu = true }) {
                        Text(stringResource(R.string.income_document_type) + ": " + documentTypeLabel(documentType))
                    }
                    DropdownMenu(expanded = docTypeMenu, onDismissRequest = { docTypeMenu = false }) {
                        DocumentType.values().forEach { type ->
                            DropdownMenuItem(
                                text = { Text(documentTypeLabel(type)) },
                                onClick = { documentType = type; docTypeMenu = false }
                            )
                        }
                    }
                }
                TextButton(onClick = { categoryMenu = true }) {
                    Text(incomeCategoryLabel(category))
                }
                DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                    IncomeCategory.values().forEach { option ->
                        DropdownMenuItem(
                            text = { Text(incomeCategoryLabel(option)) },
                            onClick = {
                                category = option
                                included = option.countsAsIncome
                                recurring = option.countsAsIncome && option != IncomeCategory.BONUS
                                categoryMenu = false
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.income_amount_kes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.income_entry_description)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = {
                    val picker = DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            date = LocalDate.of(year, month + 1, dayOfMonth)
                        },
                        date.year,
                        date.monthValue - 1,
                        date.dayOfMonth
                    )
                    picker.show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.income_date) + ": " + formatFreedomDate(date))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.income_recurring), style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.income_include), style = MaterialTheme.typography.bodyMedium)
                        if (!category.countsAsIncome) {
                            Text(
                                stringResource(R.string.income_excluded_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = included && category.countsAsIncome,
                        enabled = category.countsAsIncome,
                        onCheckedChange = { included = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !busy,
                onClick = {
                    val cents = amountCents ?: return@TextButton
                    busy = true
                    scope.launch {
                        try {
                            val now = System.currentTimeMillis()
                            val timestamp = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            withContext(Dispatchers.IO) {
                                database.withTransaction {
                                    var documentId: Long? = null
                                    if (photoHash != null) {
                                        documentId = database.incomeDao().insertDocument(
                                            IncomeDocumentEntity(
                                                type = documentType.name,
                                                fileName = "photo.jpg",
                                                contentHash = photoHash,
                                                ocrConfidence = 0.0,
                                                status = "SAVED",
                                                source = "PHOTO",
                                                entryCount = 1,
                                                createdAt = now
                                            )
                                        )
                                    }
                                    database.incomeDao().insert(
                                        IncomeEntryEntity(
                                            category = category,
                                            amountCents = cents,
                                            currency = "KES",
                                            timestamp = timestamp,
                                            description = description.trim(),
                                            recurring = recurring,
                                            includedInIncome = included && category.countsAsIncome,
                                            source = if (photoHash != null) "PHOTO" else "MANUAL",
                                            documentId = documentId,
                                            createdAt = now
                                        )
                                    )
                                }
                            }
                            onSaved()
                        } catch (error: Exception) {
                            busy = false
                            android.util.Log.e("PesaTraQ", "Could not save income", error)
                        }
                    }
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
internal fun FreedomDashboardScreen(
    data: HomeData,
    database: AppDatabase,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    asTab: Boolean = false,
    onBack: () -> Unit,
    onSetup: () -> Unit,
    onWhatIf: () -> Unit,
    onAlerts: () -> Unit,
    onRefresh: () -> Unit
) {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val planner = data.planner
    var showDebtDialog by remember { mutableStateOf(false) }
    var showPlanDialog by remember { mutableStateOf(false) }
    var plans by remember { mutableStateOf<List<PayoutPlanEntity>>(emptyList()) }
    var planReload by remember { mutableIntStateOf(0) }
    val payoutManager = remember(context) { PayoutPlanManager(context) }
    LaunchedEffect(data, planReload) {
        plans = withContext(Dispatchers.IO) { database.payoutPlanDao().all() }
    }
    ScreenColumn {
        if (asTab) {
            Text(
                stringResource(R.string.freedom_title),
                style = MaterialTheme.typography.headlineMedium
            )
        } else {
            DetailHeader(stringResource(R.string.freedom_title), onBack)
        }
        if (planner == null) {
            CenterProgress()
        } else {
            val projection = planner.projection
            if (!planner.hasPlan) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.freedom_not_set_up), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.freedom_setup_hint), style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onSetup, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.freedom_setup))
                        }
                    }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(MaterialTheme.spacing.medium),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(170.dp)) {
                            val stroke = 14.dp.toPx()
                            val inset = stroke / 2
                            val arcSize = Size(size.width - stroke, size.height - stroke)
                            drawArc(
                                color = Color(0xFF9E9E9E).copy(alpha = 0.25f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color(0xFF2E7D32),
                                startAngle = -90f,
                                sweepAngle = 360f * projection.progressFraction.toFloat(),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${(projection.progressFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(stringResource(R.string.freedom_progress), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(stringResource(R.string.freedom_number), style = MaterialTheme.typography.labelLarge)
                    Text(
                        formatMoney(projection.freedomNumberCents),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val current = projection.scenarios.firstOrNull()
                    Text(
                        current?.freedomDateEpochDay?.let {
                            stringResource(R.string.freedom_projected_date, formatFreedomDate(it))
                        } ?: stringResource(R.string.freedom_never),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(
                            R.string.freedom_monthly_needed,
                            formatMoney(projection.monthlySavingForTargetCents),
                            planner.profile.targetAge
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSetup, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.freedom_edit_plan))
                }
                OutlinedButton(onClick = onWhatIf, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.freedom_what_if))
                }
            }
            OutlinedButton(onClick = onAlerts, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.freedom_alerts, planner.alerts.size))
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FreedomStatRow(stringResource(R.string.freedom_monthly_income), formatMoney(planner.planningIncomeCents))
                    FreedomStatRow(stringResource(R.string.freedom_monthly_expenses), formatMoney(planner.monthlyExpensesCents))
                    FreedomStatRow(
                        stringResource(R.string.freedom_surplus),
                        formatMoney(projection.monthlySurplusCents)
                    )
                    FreedomStatRow(
                        stringResource(R.string.freedom_savings_rate),
                        "${projection.savingsRatePercent.toInt()}%"
                    )
                    FreedomStatRow(
                        stringResource(R.string.freedom_real_return),
                        String.format(locale, "%.1f%%", projection.realReturnPercent)
                    )
                    Text(
                        stringResource(
                            if (planner.incomeSource == IncomeSource.LEDGER) R.string.income_source_ledger
                            else R.string.income_source_sms
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(stringResource(R.string.freedom_scenarios), style = MaterialTheme.typography.titleLarge)
            projection.scenarios.forEach { scenario ->
                ScenarioCard(scenario, projection.freedomNumberCents)
            }
            Text(stringResource(R.string.freedom_milestones), style = MaterialTheme.typography.titleLarge)
            projection.milestones.forEach { milestone ->
                val label = milestoneLabel(milestone.kind)
                val progress = if (milestone.targetCents <= 0) 1f
                else (milestone.currentCents.toFloat() / milestone.targetCents).coerceIn(0f, 1f)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(
                                if (milestone.achieved) stringResource(R.string.freedom_achieved)
                                else milestone.projectedMonths?.let { formatMonthsText(it) }
                                    ?: stringResource(R.string.freedom_never),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (milestone.achieved) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp))
                        Text(
                            "${formatMoney(milestone.currentCents)} / ${formatMoney(milestone.targetCents)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.freedom_debts),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showDebtDialog = true }) {
                    Text(stringResource(R.string.freedom_add_debt))
                }
            }
            Text(
                stringResource(R.string.freedom_mobile_loans_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(
                    if (planner.profile.payoffStrategy == "SNOWBALL") R.string.freedom_snowball
                    else R.string.freedom_avalanche
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (planner.debts.isEmpty()) {
                Text(stringResource(R.string.freedom_no_debts), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                planner.projection.debtPayoff.let { plan ->
                    Text(
                        plan.monthsToDebtFree?.let {
                            stringResource(R.string.freedom_debt_free_in, formatMonthsText(it), formatMoney(plan.totalInterestCents))
                        } ?: stringResource(R.string.freedom_never),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                planner.debts.forEach { debt ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(14.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(debt.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (debt.automatic) {
                                        "${formatMoney(debt.balanceCents)} · ${stringResource(R.string.freedom_debt_automatic)}"
                                    } else {
                                        "${formatMoney(debt.balanceCents)} · ${String.format(locale, "%.1f%%", debt.annualRatePercent)} · ${formatMoney(debt.minimumPaymentCents)}/mo"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!debt.automatic && (debt.lender.isNotBlank() || debt.dueDayOfMonth > 1)) {
                                    Text(
                                        stringResource(
                                            R.string.freedom_debt_details,
                                            debt.lender.ifBlank { "—" },
                                            debt.dueDayOfMonth
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            val debtId = debt.id
                            if (!debt.automatic && debtId != null) {
                                IconButton(onClick = {
                                    scope.launch {
                                        database.freedomDao().deleteDebt(debtId)
                                        onRefresh()
                                    }
                                }) {
                                    Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.remove))
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.payout_plans_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showPlanDialog = true }) {
                    Text(stringResource(R.string.payout_add_plan))
                }
            }
            Text(
                stringResource(R.string.payout_plans_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (plans.isEmpty()) {
                Text(
                    stringResource(R.string.payout_no_plans),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                plans.forEach { plan ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(14.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "${plan.name} · ${formatMoney(plan.amountCents)}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    stringResource(
                                        R.string.payout_plan_line,
                                        payoutDirectionLabel(plan.direction),
                                        plan.counterparty,
                                        formatCalendarDate(
                                            Instant.ofEpochMilli(plan.nextDueAt)
                                                .atZone(ZoneId.systemDefault()).toLocalDate()
                                        )
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (plan.lastMatchedAt != null) {
                                    Text(
                                        stringResource(
                                            R.string.payout_matched_on,
                                            formatCalendarDate(
                                                Instant.ofEpochMilli(plan.lastMatchedAt)
                                                    .atZone(ZoneId.systemDefault()).toLocalDate()
                                            )
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Switch(
                                checked = plan.enabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        database.payoutPlanDao().save(plan.copy(enabled = enabled))
                                        planReload++
                                    }
                                }
                            )
                            IconButton(onClick = {
                                scope.launch {
                                    database.payoutPlanDao().delete(plan.id)
                                    planReload++
                                }
                            }) {
                                Icon(
                                    painterResource(R.drawable.ic_delete),
                                    contentDescription = stringResource(R.string.remove)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (showDebtDialog) {
        AddDebtDialog(
            onDismiss = { showDebtDialog = false },
            onSave = { name, lender, balance, rate, minimum, dueDay ->
                scope.launch {
                    try {
                        database.freedomDao().saveDebt(
                            DebtEntity(
                                name = name,
                                lender = lender,
                                balanceCents = balance,
                                annualRatePercent = rate,
                                minimumPaymentCents = minimum,
                                dueDayOfMonth = dueDay,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        showDebtDialog = false
                        onRefresh()
                    } catch (error: Exception) {
                        snackbar.showSnackbar(error.localizedMessage ?: resources.getString(R.string.load_data_failed))
                    }
                }
            }
        )
    }
    if (showPlanDialog) {
        AddPayoutPlanDialog(
            onDismiss = { showPlanDialog = false },
            onSave = { name, counterparty, amount, direction, dueDay, recurrenceDays ->
                scope.launch {
                    try {
                        val today = LocalDate.now()
                        var due = java.time.YearMonth.from(today).atDay(dueDay.coerceIn(1, 28))
                        if (due.isBefore(today)) due = due.plusMonths(1)
                        val nextDueAt = due.atStartOfDay(ZoneId.systemDefault())
                            .toInstant().toEpochMilli()
                        database.payoutPlanDao().save(
                            PayoutPlanEntity(
                                name = name,
                                counterparty = counterparty,
                                amountCents = amount,
                                direction = direction,
                                recurrenceDays = recurrenceDays,
                                dueDayOfMonth = dueDay,
                                nextDueAt = nextDueAt,
                                enabled = true,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        runCatching { payoutManager.refreshAndNotify(database) }
                        showPlanDialog = false
                        planReload++
                        onRefresh()
                    } catch (error: Exception) {
                        snackbar.showSnackbar(error.localizedMessage ?: resources.getString(R.string.load_data_failed))
                    }
                }
            }
        )
    }
}

private fun payoutDirectionLabel(direction: String): String = when (direction) {
    "PAYOUT" -> "Payout"
    "INCOME" -> "Expected income"
    else -> "Payment"
}

@Composable
private fun AddPayoutPlanDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var counterparty by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf("PAYMENT") }
    var dueDay by remember { mutableStateOf("1") }
    var recurrenceDays by remember { mutableIntStateOf(0) }
    val amountCents = amount.toCentsOrNull()
    val dueDayValue = dueDay.toIntOrNull()
    val valid = name.isNotBlank() && counterparty.isNotBlank() &&
        amountCents != null && amountCents > 0 && dueDayValue != null && dueDayValue in 1..28
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.payout_add_plan)) },
        text = {
            Column(
                Modifier.height(460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    name, { name = it },
                    label = { Text(stringResource(R.string.payout_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    counterparty, { counterparty = it },
                    label = { Text(stringResource(R.string.payout_counterparty_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    amount, { amount = it },
                    label = { Text(stringResource(R.string.payout_amount_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.payout_direction_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("PAYMENT" to R.string.payout_direction_payment,
                        "PAYOUT" to R.string.payout_direction_payout,
                        "INCOME" to R.string.payout_direction_income
                    ).forEach { (value, label) ->
                        if (direction == value) {
                            Button(onClick = { direction = value }) { Text(stringResource(label)) }
                        } else {
                            OutlinedButton(onClick = { direction = value }) { Text(stringResource(label)) }
                        }
                    }
                }
                OutlinedTextField(
                    dueDay, { dueDay = it.filter(Char::isDigit).take(2) },
                    label = { Text(stringResource(R.string.payout_due_day_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.payout_repeat_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 7, 14, 30, 90).forEach { days ->
                        val label = if (days == 0) {
                            stringResource(R.string.payout_repeat_monthly)
                        } else {
                            stringResource(R.string.payout_repeat_days, days)
                        }
                        if (recurrenceDays == days) {
                            Button(onClick = { recurrenceDays = days }) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { recurrenceDays = days }) { Text(label) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        name.trim(),
                        counterparty.trim(),
                        amountCents!!,
                        direction,
                        dueDayValue!!,
                        recurrenceDays
                    )
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun FreedomStatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ScenarioCard(scenario: ScenarioProjection, freedomNumber: Long) {
    val accent = when (scenario.kind) {
        ScenarioKind.CURRENT -> MaterialTheme.colorScheme.primary
        ScenarioKind.RECOMMENDED -> Color(0xFF1E88E5)
        ScenarioKind.AGGRESSIVE -> Color(0xFF8E24AA)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(scenarioLabel(scenario.kind), style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.SemiBold)
            Text(
                scenario.freedomDateEpochDay?.let {
                    stringResource(R.string.freedom_projected_date, formatFreedomDate(it))
                } ?: stringResource(R.string.freedom_never),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                stringResource(
                    R.string.freedom_scenario_saving,
                    formatMoney(scenario.monthlySavingCents),
                    formatMonthsText(scenario.monthsToFreedom)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddDebtDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Double, Long, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var lender by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var minimum by remember { mutableStateOf("") }
    var dueDay by remember { mutableStateOf("1") }
    val balanceCents = balance.toCentsOrNull()
    val ratePercent = rate.replace(',', '.').toDoubleOrNull()
    val minimumCents = minimum.toCentsOrNull()
    val dueDayValue = dueDay.toIntOrNull()
    val valid = name.isNotBlank() && balanceCents != null && balanceCents > 0 &&
        ratePercent != null && ratePercent >= 0 && minimumCents != null && minimumCents > 0 &&
        dueDayValue != null && dueDayValue in 1..28
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.freedom_add_debt)) },
        text = {
            Column(
                Modifier.height(460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.freedom_debt_name)) }, singleLine = true)
                OutlinedTextField(lender, { lender = it }, label = { Text(stringResource(R.string.debt_lender_label)) }, singleLine = true)
                OutlinedTextField(balance, { balance = it }, label = { Text(stringResource(R.string.freedom_debt_balance)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(rate, { rate = it }, label = { Text(stringResource(R.string.freedom_debt_rate)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(minimum, { minimum = it }, label = { Text(stringResource(R.string.freedom_debt_minimum)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(
                    dueDay,
                    { dueDay = it.filter(Char::isDigit).take(2) },
                    label = { Text(stringResource(R.string.debt_due_day_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(name.trim(), lender.trim(), balanceCents!!, ratePercent!!, minimumCents!!, dueDayValue!!)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
internal fun FreedomSetupScreen(
    data: HomeData,
    database: AppDatabase,
    scope: CoroutineScope,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val profile = data.planner?.profile ?: FreedomProfileEntity()
    val planner = data.planner
    var age by remember(profile) { mutableStateOf(profile.age.toString()) }
    var targetAge by remember(profile) { mutableStateOf(profile.targetAge.toString()) }
    var savings by remember(profile) { mutableStateOf(centsToInput(profile.savingsCents)) }
    var investments by remember(profile) { mutableStateOf(centsToInput(profile.investmentsCents)) }
    var targetSpend by remember(profile) {
        mutableStateOf(centsToInput(if (profile.targetMonthlySpendCents > 0) profile.targetMonthlySpendCents else (planner?.freedomSpendCents ?: 0)))
    }
    var returnRate by remember(profile) { mutableStateOf(profile.returnRatePercent.toString()) }
    var inflation by remember(profile) { mutableStateOf(profile.inflationRatePercent.toString()) }
    var withdrawal by remember(profile) { mutableStateOf(profile.withdrawalRatePercent.toString()) }
    var emergencyMonths by remember(profile) { mutableStateOf(profile.emergencyMonths.toString()) }
    var needs by remember(profile) { mutableStateOf(profile.needsPercent.toString()) }
    var wants by remember(profile) { mutableStateOf(profile.wantsPercent.toString()) }
    var savingPct by remember(profile) { mutableStateOf(profile.savingsPercent.toString()) }
    var strategy by remember(profile) { mutableStateOf(profile.payoffStrategy) }
    var alertsEnabled by remember(profile) { mutableStateOf(profile.alertsEnabled) }
    var saving by remember { mutableStateOf(false) }

    val ageValue = age.toIntOrNull()
    val targetAgeValue = targetAge.toIntOrNull()
    val savingsCents = savings.toCentsOrNull()
    val investmentsCents = investments.toCentsOrNull()
    val spendCents = targetSpend.toCentsOrNull()
    val returnValue = returnRate.replace(',', '.').toDoubleOrNull()
    val inflationValue = inflation.replace(',', '.').toDoubleOrNull()
    val withdrawalValue = withdrawal.replace(',', '.').toDoubleOrNull()
    val emergencyValue = emergencyMonths.toIntOrNull()
    val needsValue = needs.toIntOrNull()
    val wantsValue = wants.toIntOrNull()
    val savingValue = savingPct.toIntOrNull()
    val splitTotal = (needsValue ?: 0) + (wantsValue ?: 0) + (savingValue ?: 0)
    val splitValid = needsValue != null && wantsValue != null && savingValue != null &&
        listOf(needsValue, wantsValue, savingValue).all { it >= 0 } && splitTotal == 100
    val valid = ageValue != null && ageValue in 18..100 &&
        targetAgeValue != null && targetAgeValue > ageValue && targetAgeValue <= 100 &&
        savingsCents != null && savingsCents >= 0 &&
        investmentsCents != null && investmentsCents >= 0 &&
        spendCents != null && spendCents >= 0 &&
        returnValue != null && returnValue in 0.0..30.0 &&
        inflationValue != null && inflationValue in 0.0..30.0 &&
        withdrawalValue != null && withdrawalValue in 0.5..15.0 &&
        emergencyValue != null && emergencyValue in 1..24 &&
        splitValid

    ScreenColumn {
        DetailHeader(stringResource(R.string.freedom_setup_title), onBack)
        Text(
            stringResource(R.string.freedom_defaults_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SetupNumberField(age, { age = it }, stringResource(R.string.freedom_age), integer = true)
        SetupNumberField(targetAge, { targetAge = it }, stringResource(R.string.freedom_target_age), integer = true)
        SetupNumberField(savings, { savings = it }, stringResource(R.string.freedom_savings))
        SetupNumberField(investments, { investments = it }, stringResource(R.string.freedom_investments))
        SetupNumberField(targetSpend, { targetSpend = it }, stringResource(R.string.freedom_target_spend))
        SetupNumberField(returnRate, { returnRate = it }, stringResource(R.string.freedom_return))
        SetupNumberField(inflation, { inflation = it }, stringResource(R.string.freedom_inflation))
        SetupNumberField(withdrawal, { withdrawal = it }, stringResource(R.string.freedom_withdrawal))
        SetupNumberField(emergencyMonths, { emergencyMonths = it }, stringResource(R.string.freedom_emergency_months), integer = true)
        Text(stringResource(R.string.freedom_split_title), style = MaterialTheme.typography.titleMedium)
        SetupNumberField(needs, { needs = it }, stringResource(R.string.freedom_needs), integer = true)
        SetupNumberField(wants, { wants = it }, stringResource(R.string.freedom_wants), integer = true)
        SetupNumberField(savingPct, { savingPct = it }, stringResource(R.string.freedom_saving_percent), integer = true)
        if (!splitValid) {
            Text(stringResource(R.string.freedom_split_invalid, splitTotal), color = MaterialTheme.colorScheme.error)
        }
        Text(stringResource(R.string.freedom_strategy), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { strategy = "AVALANCHE" },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    if (strategy == "AVALANCHE") "✓ " + stringResource(R.string.freedom_avalanche)
                    else stringResource(R.string.freedom_avalanche)
                )
            }
            OutlinedButton(
                onClick = { strategy = "SNOWBALL" },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    if (strategy == "SNOWBALL") "✓ " + stringResource(R.string.freedom_snowball)
                    else stringResource(R.string.freedom_snowball)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.freedom_alerts_toggle), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.freedom_alerts_toggle_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = alertsEnabled, onCheckedChange = { alertsEnabled = it })
        }
        Button(
            onClick = {
                if (!valid) return@Button
                saving = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            database.freedomDao().saveProfile(
                                profile.copy(
                                    age = ageValue!!,
                                    targetAge = targetAgeValue!!,
                                    savingsCents = savingsCents!!,
                                    investmentsCents = investmentsCents!!,
                                    targetMonthlySpendCents = spendCents!!,
                                    returnRatePercent = returnValue!!,
                                    inflationRatePercent = inflationValue!!,
                                    withdrawalRatePercent = withdrawalValue!!,
                                    needsPercent = needsValue!!,
                                    wantsPercent = wantsValue!!,
                                    savingsPercent = savingValue!!,
                                    emergencyMonths = emergencyValue!!,
                                    payoffStrategy = strategy,
                                    alertsEnabled = alertsEnabled,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        }
                        snackbar.showSnackbar(resources.getString(R.string.freedom_plan_saved))
                        onSaved()
                    } catch (error: Exception) {
                        saving = false
                        snackbar.showSnackbar(
                            resources.getString(
                                R.string.freedom_plan_failed,
                                error.localizedMessage ?: error.javaClass.simpleName
                            )
                        )
                    }
                }
            },
            enabled = valid && !saving,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.freedom_save_plan)) }
    }
}

@Composable
private fun SetupNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    integer: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal
        ),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun FreedomWhatIfScreen(
    data: HomeData,
    onBack: () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val planner = data.planner
    ScreenColumn {
        DetailHeader(stringResource(R.string.freedom_what_if), onBack)
        if (planner == null) {
            CenterProgress()
        } else {
            val profile = planner.profile
            val baseSpend = planner.freedomSpendCents
            val baseSaving = planner.projection.scenarios.firstOrNull()?.monthlySavingCents ?: 0
            val maxSpend = maxOf(baseSpend * 2, planner.planningIncomeCents * 2, 10_000_000L)
            var spend by remember(baseSpend) { mutableStateOf(baseSpend.toFloat()) }
            var saving by remember(baseSaving) { mutableStateOf(baseSaving.toFloat()) }
            var returnRate by remember(profile.returnRatePercent) {
                mutableStateOf(profile.returnRatePercent.toFloat())
            }
            val inputs = FreedomInputs(
                currentAge = profile.age,
                targetAge = profile.targetAge,
                savingsCents = profile.savingsCents,
                investmentsCents = profile.investmentsCents,
                monthlyIncomeCents = planner.planningIncomeCents,
                monthlyExpensesCents = planner.monthlyExpensesCents,
                monthlyFreedomSpendCents = spend.toLong().coerceAtLeast(0),
                returnRatePercent = returnRate.toDouble(),
                inflationRatePercent = profile.inflationRatePercent,
                withdrawalRatePercent = profile.withdrawalRatePercent,
                emergencyMonths = profile.emergencyMonths,
                payoffStrategy = if (profile.payoffStrategy == "SNOWBALL") PayoffStrategy.SNOWBALL else PayoffStrategy.AVALANCHE,
                debts = planner.debts.map { DebtPlan(it.name, it.balanceCents, it.annualRatePercent, it.minimumPaymentCents) }
            )
            val baseMonths = planner.projection.scenarios.firstOrNull()?.monthsToFreedom
            val projection = remember(spend, saving, returnRate) {
                val withSaving = inputs.copy(
                    monthlyIncomeCents = inputs.monthlyIncomeCents.coerceAtLeast(saving.toLong()),
                    monthlyExpensesCents = (inputs.monthlyIncomeCents - saving.toLong()).coerceAtLeast(0)
                )
                FreedomEngine.project(withSaving, planner.today)
            }
            val months = projection.scenarios.firstOrNull()?.monthsToFreedom
            val difference = if (months != null && baseMonths != null) baseMonths - months else null
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.freedom_number), style = MaterialTheme.typography.labelLarge)
                    Text(formatMoney(projection.freedomNumberCents), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        projection.scenarios.firstOrNull()?.freedomDateEpochDay?.let {
                            stringResource(R.string.freedom_projected_date, formatFreedomDate(it))
                        } ?: stringResource(R.string.freedom_never),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(
                            R.string.freedom_monthly_needed,
                            formatMoney(projection.monthlySavingForTargetCents),
                            profile.targetAge
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        when {
                            difference == null -> ""
                            difference > 0 -> stringResource(R.string.freedom_months_earlier, difference)
                            difference < 0 -> stringResource(R.string.freedom_months_later, -difference)
                            else -> stringResource(R.string.freedom_same)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if ((difference ?: 0) > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(stringResource(R.string.freedom_spend_slider), style = MaterialTheme.typography.titleSmall)
            Text(formatMoney(spend.toLong()), style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = spend,
                onValueChange = { spend = it },
                valueRange = 0f..maxSpend.toFloat()
            )
            Text(stringResource(R.string.freedom_saving_slider), style = MaterialTheme.typography.titleSmall)
            Text(formatMoney(saving.toLong()), style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = saving,
                onValueChange = { saving = it },
                valueRange = 0f..maxOf(planner.planningIncomeCents, 1L).toFloat()
            )
            Text(stringResource(R.string.freedom_return_slider), style = MaterialTheme.typography.titleSmall)
            Text(String.format(locale, "%.1f%%", returnRate), style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = returnRate,
                onValueChange = { returnRate = it },
                valueRange = 0f..20f
            )
        }
    }
}

@Composable
internal fun AlertsScreen(
    data: HomeData,
    database: AppDatabase,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val planner = data.planner
    val scopeForPermission = scope
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && planner != null) {
            scopeForPermission.launch {
                database.freedomDao().saveProfile(planner.profile.copy(alertsEnabled = true))
                onRefresh()
            }
        }
    }
    ScreenColumn {
        DetailHeader(stringResource(R.string.alerts_title), onBack)
        if (planner == null) {
            CenterProgress()
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.alerts_notifications), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.alerts_notifications_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = planner.profile.alertsEnabled,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            scope.launch {
                                database.freedomDao().saveProfile(planner.profile.copy(alertsEnabled = false))
                                onRefresh()
                            }
                        } else if (android.os.Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            scope.launch {
                                database.freedomDao().saveProfile(planner.profile.copy(alertsEnabled = true))
                                onRefresh()
                            }
                        }
                    }
                )
            }
            val income = planner.planningIncomeCents
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.alerts_split_title), style = MaterialTheme.typography.titleSmall)
                    SplitRow(stringResource(R.string.freedom_needs), planner.needsCents, income * planner.profile.needsPercent / 100)
                    SplitRow(stringResource(R.string.freedom_wants), planner.wantsCents, income * planner.profile.wantsPercent / 100)
                    SplitRow(stringResource(R.string.freedom_saving_percent), planner.savingsCents, income * planner.profile.savingsPercent / 100)
                }
            }
            val categoriesById = remember(planner.categories) { planner.categories.associateBy { it.id } }
            if (planner.alerts.isEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.alerts_empty),
                        Modifier.padding(MaterialTheme.spacing.medium)
                    )
                }
            } else {
                planner.alerts.forEach { alert ->
                    AlertCard(
                        alert = alert,
                        categoryName = alert.categoryId?.let { id ->
                            categoriesById[id]?.let { if (isSwahili()) it.nameSw else it.name }
                        },
                        onSnooze = {
                            if (!alert.canSnooze) {
                                scope.launch {
                                    snackbar.showSnackbar(resources.getString(R.string.alerts_snooze_limited))
                                }
                            } else {
                                scope.launch {
                                    try {
                                        val existing = database.alertStateDao().byKey(alert.key)
                                        val count = (existing?.snoozeCount ?: 0) + 1
                                        database.alertStateDao().save(
                                            AlertStateEntity(
                                                alertKey = alert.key,
                                                level = alert.level.name,
                                                snoozedUntil = System.currentTimeMillis() + WEEK_MILLIS,
                                                snoozeCount = count,
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        )
                                        onRefresh()
                                        snackbar.showSnackbar(resources.getString(R.string.alerts_snoozed))
                                    } catch (error: Exception) {
                                        Log.e("PesaTraQ", "Could not snooze alert", error)
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitRow(label: String, spent: Long, limit: Long) {
    val fraction = if (limit <= 0) 0f else (spent.toFloat() / limit).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${formatMoney(spent)} / ${formatMoney(limit)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = if (fraction >= 1f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun AlertCard(
    alert: MoneyAlert,
    categoryName: String?,
    onSnooze: () -> Unit
) {
    val context = LocalContext.current
    val accent = if (alert.level == AlertLevel.RED) MaterialTheme.colorScheme.error else Color(0xFFF9A825)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(10.dp).background(accent, androidx.compose.foundation.shape.CircleShape)
                )
                Text(
                    AlertText.title(context, alert, categoryName),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp).weight(1f)
                )
                Text(
                    formatMoney(alert.overByCents),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                AlertText.message(context, alert),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                AlertText.action(context, alert),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            TextButton(onClick = onSnooze, enabled = alert.canSnooze) {
                Text(stringResource(R.string.alerts_snooze))
            }
        }
    }
}

@Composable
internal fun DocumentHistoryScreen(
    data: HomeData,
    database: AppDatabase,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<IncomeDocumentEntity?>(null) }
    ScreenColumn {
        DetailHeader(stringResource(R.string.documents_title), onBack)
        Text(
            stringResource(R.string.documents_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (data.incomeDocuments.isEmpty()) {
            Text(stringResource(R.string.documents_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            data.incomeDocuments.forEach { document ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(14.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    documentTypeLabel(document.type),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    " · ${stringResource(R.string.documents_entries, document.entryCount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (document.issuer.isNotBlank()) {
                                Text(document.issuer, style = MaterialTheme.typography.bodySmall)
                            }
                            if (document.fileName.isNotBlank()) {
                                Text(
                                    document.fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                formatDate(document.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { pendingDelete = document }) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.documents_delete))
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { document ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.documents_delete)) },
            text = { Text(stringResource(R.string.documents_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                database.withTransaction {
                                    database.incomeDao().deleteByDocument(document.id)
                                    database.incomeDao().deleteDocument(document.id)
                                }
                            }
                            onRefresh()
                            snackbar.showSnackbar(resources.getString(R.string.documents_deleted))
                        } catch (error: Exception) {
                            snackbar.showSnackbar(
                                resources.getString(R.string.documents_delete_failed, error.localizedMessage ?: "")
                            )
                        }
                    }
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
internal fun IncomeImportScreen(
    database: AppDatabase,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    var fileName by remember { mutableStateOf("") }
    var pastedText by remember { mutableStateOf("") }
    var parsed by remember { mutableStateOf<ParsedDocument?>(null) }
    var contentHash by remember { mutableStateOf("") }
    var duplicate by remember { mutableStateOf<IncomeDocumentEntity?>(null) }
    var importAnyway by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var categories by remember { mutableStateOf<List<IncomeCategory>>(emptyList()) }
    var includeExpenses by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun applyParsed(name: String, text: String, hash: String, document: ParsedDocument) {
        fileName = name
        contentHash = hash
        parsed = document
        selected = document.incomeLines.indices.toSet()
        categories = document.incomeLines.map { it.category }
        includeExpenses = document.expenseLines.isNotEmpty()
        importAnyway = false
        error = null
        scope.launch {
            duplicate = withContext(Dispatchers.IO) {
                if (hash.isBlank()) null else database.incomeDao().documentByHash(hash)
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            error = null
            try {
                val loaded = withContext(Dispatchers.IO) { readDocument(context, uri) }
                fileName = loaded.first
                val bytes = loaded.second
                val hash = sha256(bytes)
                val text = bytes.toString(Charsets.UTF_8)
                val document = StatementParser.parse(fileName, text)
                applyParsed(fileName, text, hash, document)
            } catch (failure: Exception) {
                error = resources.getString(
                    R.string.income_import_read_failed,
                    failure.localizedMessage ?: failure.javaClass.simpleName
                )
            } finally {
                busy = false
            }
        }
    }

    ScreenColumn {
        DetailHeader(stringResource(R.string.income_import_title), onBack)
        Text(
            stringResource(R.string.income_import_choose_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = { picker.launch("*/*") },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.income_import_pick_file)) }
        OutlinedTextField(
            value = pastedText,
            onValueChange = { pastedText = it },
            label = { Text(stringResource(R.string.income_import_paste)) },
            placeholder = { Text(stringResource(R.string.income_import_placeholder)) },
            minLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (pastedText.isBlank()) return@Button
                val bytes = pastedText.toByteArray(Charsets.UTF_8)
                val document = StatementParser.parse("pasted-statement.txt", pastedText)
                applyParsed("pasted-statement.txt", pastedText, sha256(bytes), document)
            },
            enabled = pastedText.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.income_import_parse)) }
        if (busy) CenterProgress()
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        parsed?.let { document ->
            HorizontalDivider()
            Text(
                "${stringResource(R.string.income_import_type)}: ${documentTypeLabel(document.type)}",
                style = MaterialTheme.typography.titleMedium
            )
            if (document.issuer.isNotBlank()) {
                Text(stringResource(R.string.income_import_issuer) + ": " + document.issuer)
            }
            val periodText = remember(document.periodStart, document.periodEnd) {
                formatPeriod(document.periodStart, document.periodEnd)
            }
            if (periodText.isNotBlank()) {
                Text(stringResource(R.string.income_import_period) + ": " + periodText)
            }
            document.rejectedReason?.let { issue ->
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.income_import_rejected), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        Text(parseIssueText(issue))
                    }
                }
            }
            document.warnings.filter { it != document.rejectedReason }.forEach { issue ->
                Text(
                    "• " + parseIssueText(issue),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFF9A825)
                )
            }
            if (document.fields.isNotEmpty()) {
                Text(stringResource(R.string.income_import_fields), style = MaterialTheme.typography.titleMedium)
                document.fields.forEach { field ->
                    ExtractedFieldRow(field)
                }
            }
            if (document.incomeLines.isNotEmpty()) {
                Text(stringResource(R.string.income_import_income_lines), style = MaterialTheme.typography.titleMedium)
                document.incomeLines.forEachIndexed { index, line ->
                    val checked = index in selected
                    var menu by remember { mutableStateOf(false) }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { value ->
                                        selected = if (value) selected + index else selected - index
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(formatMoney(line.amountCents), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        line.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        formatDate(line.timestamp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(onClick = { menu = true }) {
                                Text(incomeCategoryLabel(categories.getOrElse(index) { line.category }))
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                IncomeCategory.values().forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(incomeCategoryLabel(option)) },
                                        onClick = {
                                            categories = categories.toMutableList().also { it[index] = option }
                                            menu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (document.expenseLines.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.income_import_include_expenses, document.expenseLines.size),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Switch(checked = includeExpenses, onCheckedChange = { includeExpenses = it })
                }
            }
            if (document.rejectedReason == null && document.incomeLines.isNotEmpty()) {
                duplicate?.let { existing ->
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF9A825).copy(alpha = 0.15f))
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                stringResource(R.string.income_import_duplicate, formatDate(existing.createdAt)),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = importAnyway, onCheckedChange = { importAnyway = it })
                                Text(stringResource(R.string.income_import_import_anyway))
                            }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val doc = parsed ?: return@Button
                    if (doc.rejectedReason != null) return@Button
                    if (selected.isEmpty()) return@Button
                    if (duplicate != null && !importAnyway) return@Button
                    busy = true
                    scope.launch {
                        try {
                            val count = selected.size
                            withContext(Dispatchers.IO) {
                                val rules = database.merchantRuleDao().all()
                                val dbCategories = database.categoryDao().all()
                                val otherExpenseId = dbCategories.firstOrNull {
                                    it.kind == CategoryKind.EXPENSE && it.name == "Other"
                                }?.id ?: dbCategories.firstOrNull { it.kind == CategoryKind.EXPENSE }?.id ?: 1L
                                val now = System.currentTimeMillis()
                                database.withTransaction {
                                    val docId = database.incomeDao().insertDocument(
                                        IncomeDocumentEntity(
                                            type = doc.type.name,
                                            issuer = doc.issuer,
                                            periodStart = doc.periodStart,
                                            periodEnd = doc.periodEnd,
                                            fileName = fileName,
                                            contentHash = contentHash,
                                            ocrConfidence = doc.incomeLines.maxOfOrNull { it.confidence } ?: 0.0,
                                            status = "SAVED",
                                            source = "FILE",
                                            entryCount = count,
                                            createdAt = now
                                        )
                                    )
                                    val entries = selected.sorted().map { index ->
                                        val line = doc.incomeLines[index]
                                        val category = categories.getOrElse(index) { line.category }
                                        IncomeEntryEntity(
                                            category = category,
                                            amountCents = line.amountCents,
                                            currency = "KES",
                                            timestamp = line.timestamp,
                                            description = line.description,
                                            recurring = line.recurring,
                                            includedInIncome = category.countsAsIncome,
                                            source = when (doc.type) {
                                                DocumentType.PAYSLIP -> "PAYSLIP"
                                                DocumentType.PROFIT_LOSS -> "PROFIT_LOSS"
                                                else -> "STATEMENT"
                                            },
                                            documentId = docId,
                                            sourceText = line.sourceText,
                                            confidence = line.confidence,
                                            createdAt = now
                                        )
                                    }
                                    database.incomeDao().insertAll(entries)
                                    if (includeExpenses) {
                                        doc.expenseLines.forEachIndexed { index, expense ->
                                            val categoryId = matchingCategory(expense.description, rules) ?: otherExpenseId
                                            database.transactionDao().insert(
                                                TransactionEntity(
                                                    sender = doc.issuer.ifBlank { "Bank statement" },
                                                    source = TxSource.BANK,
                                                    type = TxType.BANK_DEBIT,
                                                    amountCents = expense.amountCents,
                                                    feeCents = 0,
                                                    balanceCents = null,
                                                    counterparty = expense.description.take(80).ifBlank { "Bank debit" },
                                                    counterpartyKey = expense.description.uppercase(Locale.getDefault()).take(60),
                                                    categoryId = categoryId,
                                                    note = "",
                                                    timestamp = expense.timestamp,
                                                    rawBody = expense.sourceText.take(1000),
                                                    dedupeKey = "stmt:${contentHash.take(16)}:$index:${expense.timestamp}:${expense.amountCents}",
                                                    createdAt = now,
                                                    currency = "KES"
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            snackbar.showSnackbar(resources.getString(R.string.income_import_saved, count))
                            onSaved()
                        } catch (failure: Exception) {
                            busy = false
                            snackbar.showSnackbar(
                                resources.getString(
                                    R.string.income_import_read_failed,
                                    failure.localizedMessage ?: failure.javaClass.simpleName
                                )
                            )
                        }
                    }
                },
                enabled = !busy && parsed?.rejectedReason == null &&
                    selected.isNotEmpty() && (duplicate == null || importAnyway),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.income_import_save)) }
        }
    }
}

@Composable
private fun ExtractedFieldRow(field: ExtractedField) {
    val amber = field.confidence < 0.85
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            fieldLabel(field.key),
            style = MaterialTheme.typography.bodySmall,
            color = if (amber) Color(0xFFF9A825) else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            field.amountCents?.let { formatMoney(it) } ?: field.text.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (amber) Color(0xFFF9A825) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun incomeCategoryLabel(category: IncomeCategory): String = stringResource(
    when (category) {
        IncomeCategory.SALARY -> R.string.income_cat_salary
        IncomeCategory.ALLOWANCE -> R.string.income_cat_allowance
        IncomeCategory.BONUS -> R.string.income_cat_bonus
        IncomeCategory.BUSINESS_REVENUE -> R.string.income_cat_business_revenue
        IncomeCategory.BUSINESS_PROFIT -> R.string.income_cat_business_profit
        IncomeCategory.RENTAL -> R.string.income_cat_rental
        IncomeCategory.INTEREST -> R.string.income_cat_interest
        IncomeCategory.DIVIDEND -> R.string.income_cat_dividend
        IncomeCategory.GIFT -> R.string.income_cat_gift
        IncomeCategory.LOAN_INFLOW -> R.string.income_cat_loan_inflow
        IncomeCategory.OWN_TRANSFER -> R.string.income_cat_own_transfer
        IncomeCategory.OTHER -> R.string.income_cat_other
    }
)

@Composable
private fun documentTypeLabel(type: DocumentType): String = stringResource(docTypeRes(type))

@Composable
private fun documentTypeLabel(type: String): String {
    val docType = runCatching { DocumentType.valueOf(type) }.getOrDefault(DocumentType.OTHER)
    return documentTypeLabel(docType)
}

private fun docTypeRes(type: DocumentType): Int = when (type) {
    DocumentType.PAYSLIP -> R.string.doc_type_payslip
    DocumentType.BANK_STATEMENT -> R.string.doc_type_bank_statement
    DocumentType.PROFIT_LOSS -> R.string.doc_type_profit_loss
    DocumentType.OTHER -> R.string.doc_type_other
}

@Composable
private fun parseIssueText(issue: ParseIssue): String = stringResource(
    when (issue) {
        ParseIssue.NO_CONTENT -> R.string.issue_no_content
        ParseIssue.UNSUPPORTED_FORMAT -> R.string.issue_unsupported_format
        ParseIssue.MISSING_NET_PAY -> R.string.issue_missing_net_pay
        ParseIssue.MISSING_PERIOD -> R.string.issue_missing_period
        ParseIssue.ARITHMETIC_MISMATCH -> R.string.issue_arithmetic_mismatch
        ParseIssue.NEGATIVE_PROFIT -> R.string.issue_negative_profit
        ParseIssue.NO_INCOME_LINES -> R.string.issue_no_income_lines
        ParseIssue.UNKNOWN_LAYOUT -> R.string.issue_unknown_layout
        ParseIssue.MULTIPLE_CURRENCIES -> R.string.issue_multiple_currencies
    }
)

@Composable
private fun fieldLabel(key: String): String = stringResource(
    when (key) {
        "employer" -> R.string.field_employer
        "period" -> R.string.field_period
        "gross" -> R.string.field_gross
        "basic" -> R.string.field_basic
        "allowances" -> R.string.field_allowances
        "paye" -> R.string.field_paye
        "nssf" -> R.string.field_nssf
        "shif" -> R.string.field_shif
        "housing" -> R.string.field_housing
        "sacco" -> R.string.field_sacco
        "loan" -> R.string.field_loan
        "other_deductions" -> R.string.field_other_deductions
        "net" -> R.string.field_net
        "revenue" -> R.string.field_revenue
        "cost_of_sales" -> R.string.field_cost_of_sales
        "gross_profit" -> R.string.field_gross_profit
        "operating_expenses" -> R.string.field_operating_expenses
        "net_profit" -> R.string.field_net_profit
        "owner_drawings" -> R.string.field_owner_drawings
        "account_holder" -> R.string.field_account_holder
        "income_lines" -> R.string.field_income_lines
        "expense_lines" -> R.string.field_expense_lines
        "credit" -> R.string.field_credit
        else -> R.string.field_other
    }
)

@Composable
private fun scenarioLabel(kind: ScenarioKind): String = stringResource(
    when (kind) {
        ScenarioKind.CURRENT -> R.string.freedom_current_path
        ScenarioKind.RECOMMENDED -> R.string.freedom_recommended_path
        ScenarioKind.AGGRESSIVE -> R.string.freedom_aggressive_path
    }
)

@Composable
private fun milestoneLabel(kind: MilestoneKind): String = stringResource(
    when (kind) {
        MilestoneKind.EMERGENCY_FUND -> R.string.freedom_emergency_fund
        MilestoneKind.DEBT_FREE -> R.string.freedom_debt_free
        MilestoneKind.FIRST_MILLION -> R.string.freedom_first_million
        MilestoneKind.QUARTER -> R.string.freedom_quarter
        MilestoneKind.HALF -> R.string.freedom_half
        MilestoneKind.THREE_QUARTERS -> R.string.freedom_three_quarters
        MilestoneKind.FREEDOM -> R.string.freedom_complete
    }
)

@Composable
private fun formatMonthsText(months: Int?): String {
    if (months == null) return stringResource(R.string.freedom_never)
    if (months <= 0) return stringResource(R.string.freedom_achieved)
    val years = months / 12
    val remainder = months % 12
    return when {
        years > 0 && remainder > 0 -> stringResource(R.string.freedom_years_months, years, remainder)
        years > 0 -> stringResource(R.string.freedom_years_only, years)
        else -> stringResource(R.string.freedom_months, remainder)
    }
}

internal fun formatFreedomDate(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay)
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

internal fun formatFreedomDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

private fun formatPeriod(startMillis: Long?, endMillis: Long?): String {
    if (startMillis == null || endMillis == null) return ""
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate()
    val end = Instant.ofEpochMilli(endMillis).atZone(zone).toLocalDate()
    return if (start == end) formatFreedomDate(start)
    else "${formatFreedomDate(start)} – ${formatFreedomDate(end)}"
}

private fun centsToInput(cents: Long): String =
    BigDecimal.valueOf(cents, 2).stripTrailingZeros().toPlainString()

private fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

private fun bitmapToJpeg(bitmap: Bitmap): ByteArray {
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)
    return output.toByteArray()
}

private fun readDocument(context: Context, uri: Uri): Pair<String, ByteArray> {
    val resolver = context.contentResolver
    var displayName = "document.txt"
    var declaredSize: Long? = null
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
        }
    }
    if (declaredSize != null && declaredSize > MAX_DOCUMENT_BYTES) {
        error("File is larger than 10 MB")
    }
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_DOCUMENT_BYTES) error("File is larger than 10 MB")
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: error("Unable to open the selected file")
    return displayName to bytes
}
