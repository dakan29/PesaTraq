package ke.pesatrack.app.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.android.EntryPointAccessors
import ke.pesatrack.app.data.sms.FinancialSms
import ke.pesatrack.app.di.SmsWorkerDependencies

class IncomingSmsWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val sender = inputData.getString(KEY_SENDER)
            ?: return Result.failure(workDataOf(KEY_ERROR to "missing_sender"))
        val body = inputData.getString(KEY_BODY)
            ?: return Result.failure(workDataOf(KEY_ERROR to "missing_body"))
        val timestamp = inputData.getLong(KEY_TIMESTAMP, 0)
        if (timestamp <= 0) return Result.failure(workDataOf(KEY_ERROR to "invalid_timestamp"))

        val dependencies = EntryPointAccessors.fromApplication(
            applicationContext,
            SmsWorkerDependencies::class.java
        )
        if (!dependencies.senderAllowlist().isAllowed(sender)) {
            return Result.success(workDataOf(KEY_IGNORED to true))
        }
        return try {
            dependencies.smsMessageStore().process(
                FinancialSms(
                    id = null,
                    sender = sender,
                    body = body,
                    timestamp = timestamp,
                    simSubscriptionId = inputData.getInt(KEY_SUBSCRIPTION_ID, -1).takeIf { it >= 0 },
                    simSlotIndex = inputData.getInt(KEY_SLOT_INDEX, -1).takeIf { it >= 0 },
                    simLabel = inputData.getString(KEY_SIM_LABEL)
                )
            )
            try {
                dependencies.budgetNotifications().notifyExceededBudgetsThisMonth(dependencies.database())
            } catch (error: Exception) {
                android.util.Log.e("PesaTraQ.IncomingSmsWorker", "Could not check budget notifications", error)
            }
            try {
                dependencies.widgetUpdater().updateAll()
            } catch (error: Exception) {
                android.util.Log.e("PesaTraQ.IncomingSmsWorker", "Could not refresh home-screen widget", error)
            }
            Result.success()
        } catch (_: SecurityException) {
            Result.failure(workDataOf(KEY_ERROR to "sms_permission_denied"))
        } catch (error: Exception) {
            android.util.Log.e("PesaTraQ.IncomingSmsWorker", "Could not process incoming financial SMS", error)
            Result.retry()
        }
    }

    companion object {
        const val KEY_SENDER = "sender"
        const val KEY_BODY = "body"
        const val KEY_TIMESTAMP = "timestamp"
        const val KEY_SUBSCRIPTION_ID = "subscription_id"
        const val KEY_SLOT_INDEX = "slot_index"
        const val KEY_SIM_LABEL = "sim_label"
        const val KEY_IGNORED = "ignored"
        const val KEY_ERROR = "error"
    }
}
