package ke.pesatrack.app.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.android.EntryPointAccessors
import ke.pesatrack.app.data.sms.SmsImportCoordinator
import ke.pesatrack.app.di.SmsWorkerDependencies

class ImportWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val dependencies = EntryPointAccessors.fromApplication(
            applicationContext,
            SmsWorkerDependencies::class.java
        )
        val afterDate = inputData.getLong(KEY_AFTER_DATE, 0).takeIf { it > 0 }
        return try {
            val summary = SmsImportCoordinator(
                dependencies.smsReader(),
                dependencies.smsMessageStore()
            ).import(afterDate) { processed, total ->
                setProgress(workDataOf(KEY_PROCESSED to processed, KEY_TOTAL to total))
            }
            val latestMessageDate = summary.latestMessageDate
            if (latestMessageDate != null) {
                dependencies.importState().saveLastImportedSmsDate(latestMessageDate)
            }
            try {
                dependencies.widgetUpdater().updateAll()
            } catch (error: Exception) {
                android.util.Log.e("PesaTraQ.ImportWorker", "Could not refresh home-screen widget", error)
            }
            Result.success(
                workDataOf(
                    KEY_PROCESSED to summary.processed,
                    KEY_TOTAL to summary.total,
                    KEY_LATEST_DATE to (summary.latestMessageDate ?: 0L)
                )
            )
        } catch (_: SecurityException) {
            Result.failure(workDataOf(KEY_ERROR to ERROR_SMS_PERMISSION_DENIED))
        }
    }

    companion object {
        const val KEY_AFTER_DATE = "after_date"
        const val KEY_PROCESSED = "processed"
        const val KEY_TOTAL = "total"
        const val KEY_LATEST_DATE = "latest_date"
        const val KEY_ERROR = "error"
        const val ERROR_SMS_PERMISSION_DENIED = "sms_permission_denied"
    }
}
