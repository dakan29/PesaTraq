package ke.pesatrack.app.data.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import ke.pesatrack.app.R
import ke.pesatrack.app.data.db.AppDatabase
import java.time.LocalDate
import java.time.ZoneId

private val Context.budgetNotificationStore by preferencesDataStore(name = "budget_notifications")

class BudgetNotifications @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun isEnabled(): Boolean =
        context.budgetNotificationStore.data.first()[ENABLED_KEY] ?: false

    suspend fun setEnabled(enabled: Boolean) {
        context.budgetNotificationStore.edit { it[ENABLED_KEY] = enabled }
    }

    suspend fun notifyExceededBudgets(database: AppDatabase, start: Long, end: Long) {
        if (!isEnabled() || !hasNotificationPermission()) return
        val budgets = database.budgetDao().all()
        if (budgets.isEmpty()) return
        val categories = database.categoryDao().all().associateBy { it.id }
        val totals = database.transactionDao().expenseTotalsByCategory(start, end)
            .associate { it.categoryId to it.totalCents }
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.budget_alert_channel),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        budgets.forEach { budget ->
            val exceeded = if (budget.categoryId == null) {
                totals.values.sum() to budget.monthlyLimitCents
            } else {
                (totals[budget.categoryId] ?: 0L) to budget.monthlyLimitCents
            }
            if (exceeded.first <= exceeded.second) return@forEach
            val name = budget.categoryId?.let { categories[it]?.name }
                ?: context.getString(R.string.all_categories)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(context.getString(R.string.budget_exceeded_title, name))
                .setContentText(
                    context.getString(
                        R.string.budget_exceeded_message,
                        formatKes(exceeded.first),
                        formatKes(exceeded.second)
                    )
                )
                .setAutoCancel(true)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(
                    (budget.categoryId ?: ALL_BUDGET_ID).toInt(),
                    notification
                )
            } catch (error: SecurityException) {
                Log.w(TAG, "Notification permission was revoked before the budget alert could be shown", error)
                return
            }
        }
    }

    suspend fun notifyExceededBudgetsThisMonth(database: AppDatabase) {
        val zone = ZoneId.systemDefault()
        val firstDay = LocalDate.now(zone).withDayOfMonth(1)
        notifyExceededBudgets(
            database,
            firstDay.atStartOfDay(zone).toInstant().toEpochMilli(),
            firstDay.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
        )
    }

    private fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

    private fun formatKes(cents: Long): String =
        "KES ${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"

    private companion object {
        val ENABLED_KEY = booleanPreferencesKey("enabled")
        const val CHANNEL_ID = "budget_alerts"
        const val ALL_BUDGET_ID = -1L
        const val TAG = "PesaTraQ.BudgetAlerts"
    }
}
