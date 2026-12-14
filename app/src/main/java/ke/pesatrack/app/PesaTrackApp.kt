package ke.pesatrack.app

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import ke.pesatrack.app.data.work.AlertWorker
import ke.pesatrack.app.data.work.ReconcileWorker

@HiltAndroidApp
class PesaTrackApp : Application() {
    override fun onCreate() {
        super.onCreate()
        System.loadLibrary("sqlcipher")
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .build()
        val reconcile = PeriodicWorkRequestBuilder<ReconcileWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        val alertCheck = PeriodicWorkRequestBuilder<AlertWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).apply {
            enqueueUniquePeriodicWork(
                RECONCILE_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                reconcile
            )
            enqueueUniquePeriodicWork(
                ALERT_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                alertCheck
            )
        }
    }

    private companion object {
        const val RECONCILE_WORK = "sms_reconcile"
        const val ALERT_WORK = "money_alerts"
    }
}
