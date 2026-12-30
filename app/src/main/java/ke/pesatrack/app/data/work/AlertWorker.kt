package ke.pesatrack.app.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors
import ke.pesatrack.app.data.alerts.AlertNotifications
import ke.pesatrack.app.di.SmsWorkerDependencies

/**
 * Recomputes budget and income alerts once a day and posts on-device notifications.
 * It needs no network and works even when SMS access was never granted.
 */
class AlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        val dependencies = EntryPointAccessors.fromApplication(
            applicationContext,
            SmsWorkerDependencies::class.java
        )
        dependencies.alertNotifications().notifyActive(dependencies.database())
        runCatching {
            ke.pesatrack.app.data.planning.PayoutPlanManager(applicationContext)
                .refreshAndNotify(dependencies.database())
        }
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}
