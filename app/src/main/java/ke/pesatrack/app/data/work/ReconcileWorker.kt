package ke.pesatrack.app.data.work

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.android.EntryPointAccessors
import ke.pesatrack.app.data.sms.SmsImportCoordinator
import ke.pesatrack.app.di.SmsWorkerDependencies

class ReconcileWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (applicationContext.checkSelfPermission(Manifest.permission.READ_SMS) !=
            PackageManager.PERMISSION_GRANTED
        ) return Result.failure(workDataOf(ImportWorker.KEY_ERROR to ImportWorker.ERROR_SMS_PERMISSION_DENIED))

        val dependencies = EntryPointAccessors.fromApplication(
            applicationContext,
            SmsWorkerDependencies::class.java
        )
        return try {
            val afterDate = dependencies.importState().lastImportedSmsDate()
            val summary = SmsImportCoordinator(
                dependencies.smsReader(),
                dependencies.smsMessageStore()
            ).import(afterDate) { processed, total ->
                setProgress(workDataOf(ImportWorker.KEY_PROCESSED to processed, ImportWorker.KEY_TOTAL to total))
            }
            val latestMessageDate = summary.latestMessageDate
            if (latestMessageDate != null) {
                dependencies.importState().saveLastImportedSmsDate(latestMessageDate)
            }
            try {
                dependencies.widgetUpdater().updateAll()
            } catch (error: Exception) {
                android.util.Log.e("PesaTraQ.ReconcileWorker", "Could not refresh home-screen widget", error)
            }
            Result.success(workDataOf(ImportWorker.KEY_PROCESSED to summary.processed))
        } catch (_: SecurityException) {
            Result.failure(workDataOf(ImportWorker.KEY_ERROR to ImportWorker.ERROR_SMS_PERMISSION_DENIED))
        }
    }
}
