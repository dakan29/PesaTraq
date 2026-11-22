package ke.pesatrack.app

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import ke.pesatrack.app.data.work.ReconcileWorker

@HiltAndroidApp
class PesaTrackApp : Application() {
    override fun onCreate() {
        super.onCreate()
        System.loadLibrary("sqlcipher")
        val reconcile = PeriodicWorkRequestBuilder<ReconcileWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            RECONCILE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            reconcile
        )
    }

    private companion object {
        const val RECONCILE_WORK = "sms_reconcile"
    }
}
