package ke.pesatrack.app.data.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import ke.pesatrack.app.AppActions
import ke.pesatrack.app.MainActivity
import ke.pesatrack.app.R
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.domain.CalendarDateRanges

class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val preferences: WidgetPreferences
) {
    suspend fun updateAll() {
        val manager = AppWidgetManager.getInstance(context)
        val widgetIds = manager.getAppWidgetIds(
            ComponentName(context, PesaWidgetProvider::class.java)
        )
        update(widgetIds)
    }

    suspend fun update(widgetIds: IntArray) {
        if (widgetIds.isEmpty()) return
        val hideAmounts = preferences.isHideAmounts()
        val snapshot = loadSnapshot()
        val views = buildViews(context, snapshot, hideAmounts)
        val manager = AppWidgetManager.getInstance(context)
        widgetIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, views)
        }
    }

    private suspend fun loadSnapshot(): WidgetSnapshot {
        val zone = ZoneId.of("Africa/Nairobi")
        val today = LocalDate.now(zone)
        val range = CalendarDateRanges.month(YearMonth.from(today), zone)
        // summary() already limits income and expenses to KES; foreign card payments stay
        // in their own currency and never enter this shilling total.
        val summary = database.transactionDao().summary(
            range.startInclusiveMillis,
            range.endExclusiveMillis
        )
        // The Insights tab stores its chosen monthly budget in shared preferences. Use
        // that when set; otherwise sum the category budgets created on the Budgets tab.
        val insightsBudget = context.getSharedPreferences(
            INSIGHTS_PREFS,
            Context.MODE_PRIVATE
        ).getLong(KEY_BUDGET_CENTS, 0L).takeIf { it > 0L }
        val categoryBudgets = WidgetCalculator.totalMonthlyBudgetCents(
            database.budgetDao().all()
        )
        val budget = insightsBudget ?: categoryBudgets
        return WidgetCalculator.compute(summary.expenseCents, budget, today)
    }

    companion object {
        internal fun buildViews(
            context: Context,
            snapshot: WidgetSnapshot,
            hideAmounts: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_pesa)
            val spent = spentText(context, snapshot, hideAmounts)
            val safeDaily = safeDailyText(context, snapshot, hideAmounts)
            val title = context.getString(R.string.widget_title)
            views.setTextViewText(R.id.widget_spent, spent)
            views.setTextViewText(R.id.widget_safe_daily, safeDaily)
            views.setContentDescription(
                R.id.widget_root,
                context.getString(
                    R.string.widget_content_description,
                    title,
                    spent,
                    safeDaily
                )
            )

            val launchFlags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                flags = launchFlags
            }
            val importIntent = Intent(context, MainActivity::class.java).apply {
                action = AppActions.IMPORT_SMS
                flags = launchFlags
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(context, REQUEST_OPEN, openIntent, pendingFlags)
            )
            views.setOnClickPendingIntent(
                R.id.widget_import,
                PendingIntent.getActivity(context, REQUEST_IMPORT, importIntent, pendingFlags)
            )
            return views
        }

        internal fun spentText(
            context: Context,
            snapshot: WidgetSnapshot,
            hideAmounts: Boolean
        ): String {
            val budget = snapshot.budgetCents
            return when {
                hideAmounts && budget == null ->
                    context.getString(R.string.widget_spent_no_budget_hidden)
                hideAmounts -> context.getString(R.string.widget_spent_hidden)
                budget == null -> context.getString(
                    R.string.widget_spent_no_budget,
                    formatCents(snapshot.spentCents)
                )
                else -> context.getString(
                    R.string.widget_spent_of_budget,
                    formatCents(snapshot.spentCents),
                    formatCents(budget)
                )
            }
        }

        internal fun safeDailyText(
            context: Context,
            snapshot: WidgetSnapshot,
            hideAmounts: Boolean
        ): String {
            val safeDaily = snapshot.safeDailyCents
            return when {
                safeDaily == null -> context.getString(R.string.widget_safe_daily_no_budget)
                hideAmounts -> context.getString(R.string.widget_safe_daily_hidden)
                else -> context.getString(
                    R.string.widget_safe_daily,
                    formatCents(safeDaily)
                )
            }
        }

        internal fun formatCents(cents: Long): String {
            val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 2
            }
            return "KES ${formatter.format(BigDecimal.valueOf(cents.coerceAtLeast(0L), 2))}"
        }

        private const val INSIGHTS_PREFS = "insights_dashboard"
        private const val KEY_BUDGET_CENTS = "monthly_budget_cents"
        private const val REQUEST_OPEN = 1001
        private const val REQUEST_IMPORT = 1002
    }
}
