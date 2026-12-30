package ke.pesatrack.app.data.planning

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
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import ke.pesatrack.app.R
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.PayoutPlanEntity
import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.TxType

/**
 * Matches scheduled payout, payment and expected-income plans against imported transactions,
 * advances the next due date and raises a local reminder when a plan or debt is due soon.
 */
class PayoutPlanManager(private val context: Context) {
    suspend fun refreshAndNotify(database: AppDatabase) {
        val plans = database.payoutPlanDao().all()
        val categories = database.categoryDao().all().associateBy { it.id }
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        plans.filter { it.enabled }.forEach { plan ->
            val since = plan.lastMatchedAt ?: (now - LOOKBACK_MILLIS)
            val candidates = database.transactionDao().visibleByRange(since + 1, now + DAY_MILLIS)
            val match = candidates.firstOrNull { txn ->
                txn.id != plan.lastMatchedTransactionId && matches(plan, txn, categories[txn.categoryId]?.kind)
            }
            if (match != null) {
                val updated = plan.copy(
                    lastMatchedTransactionId = match.id,
                    lastMatchedAt = match.timestamp,
                    nextDueAt = advanceDue(plan, maxOf(plan.nextDueAt, match.timestamp), zone)
                )
                database.payoutPlanDao().save(updated)
                if (plan.direction == "PAYOUT") {
                    // A matched debt payment reduces the linked debt automatically.
                    val debt = database.freedomDao().debts().firstOrNull { debt ->
                        debt.lender.isNotBlank() &&
                            plan.counterparty.contains(debt.lender, ignoreCase = true)
                    }
                    if (debt != null) {
                        database.freedomDao().saveDebt(
                            debt.copy(
                                balanceCents = (debt.balanceCents - plan.amountCents).coerceAtLeast(0L),
                                lastPaymentAt = match.timestamp
                            )
                        )
                    }
                }
            }
        }
        notifyDue(database, now, zone)
    }

    private fun matches(plan: PayoutPlanEntity, txn: ke.pesatrack.app.data.db.TransactionEntity, kind: CategoryKind?): Boolean {
        if (txn.amountCents != plan.amountCents) return false
        val wantedIncome = plan.direction == "INCOME" || kind == CategoryKind.INCOME
        val isIncome = kind == CategoryKind.INCOME || txn.type in setOf(TxType.RECEIVED, TxType.BANK_CREDIT, TxType.DEPOSIT)
        if (wantedIncome != isIncome) return false
        val needle = plan.counterparty.trim()
        if (needle.isEmpty()) return true
        return txn.counterparty.contains(needle, ignoreCase = true) ||
            txn.rawBody.contains(needle, ignoreCase = true)
    }

    private fun advanceDue(plan: PayoutPlanEntity, from: Long, zone: ZoneId): Long {
        val date = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
        val next = if (plan.recurrenceDays > 0) {
            date.plusDays(plan.recurrenceDays.toLong())
        } else {
            val day = plan.dueDayOfMonth.coerceIn(1, 28)
            val thisMonth = YearMonth.from(date).atDay(day)
            if (thisMonth.isAfter(date)) thisMonth else YearMonth.from(date).plusMonths(1).atDay(day)
        }
        return next.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private suspend fun notifyDue(database: AppDatabase, now: Long, zone: ZoneId) {
        if (hasNotificationPermission().not()) return
        val horizon = now + REMINDER_WINDOW_MILLIS
        val plans = database.payoutPlanDao().active().filter { it.nextDueAt <= horizon }
        val debts = database.freedomDao().debts().filter { debt ->
            val due = dueThisMonth(debt.dueDayOfMonth, zone)
            due <= horizon && (debt.lastPaymentAt ?: 0L) < due - REMINDER_WINDOW_MILLIS
        }
        if (plans.isEmpty() && debts.isEmpty()) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.payout_notification_channel),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        plans.forEach { plan ->
            val body = context.getString(
                R.string.payout_due_message,
                plan.name,
                formatKes(plan.amountCents),
                plan.counterparty,
                LocalDate.ofInstant(Instant.ofEpochMilli(plan.nextDueAt), zone).toString()
            )
            post(manager, plan.id.toInt(), context.getString(R.string.payout_due_title), body)
        }
        debts.forEach { debt ->
            val body = context.getString(
                R.string.debt_due_message,
                debt.name,
                formatKes(debt.balanceCents),
                debt.dueDayOfMonth
            )
            post(manager, DEBT_NOTIFICATION_OFFSET + debt.id.toInt(), context.getString(R.string.debt_due_title), body)
        }
    }

    private fun dueThisMonth(dayOfMonth: Int, zone: ZoneId): Long {
        val today = LocalDate.now(zone)
        val day = dayOfMonth.coerceIn(1, 28)
        var due = YearMonth.from(today).atDay(day).atStartOfDay(zone).toInstant().toEpochMilli()
        if (due < today.minusDays(3).atStartOfDay(zone).toInstant().toEpochMilli()) {
            due = YearMonth.from(today).plusMonths(1).atDay(day).atStartOfDay(zone).toInstant().toEpochMilli()
        }
        return due
    }

    private fun post(manager: NotificationManager, id: Int, title: String, body: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (error: SecurityException) {
            Log.w(TAG, "Notification permission missing for payout reminder", error)
        }
    }

    private fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

    private fun formatKes(cents: Long): String =
        "KES ${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"

    private companion object {
        const val CHANNEL_ID = "payout_reminders"
        const val TAG = "PesaTraQ.PayoutPlans"
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
        const val REMINDER_WINDOW_MILLIS = 3L * DAY_MILLIS
        const val LOOKBACK_MILLIS = 45L * DAY_MILLIS
        const val DEBT_NOTIFICATION_OFFSET = 500_000
    }
}
