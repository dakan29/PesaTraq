package ke.pesatrack.app.data.alerts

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
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import ke.pesatrack.app.R
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.planning.FinancePlanner

class AlertNotifications @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun notifyActive(database: AppDatabase) {
        val snapshot = FinancePlanner.load(database)
        if (!snapshot.profile.alertsEnabled || snapshot.alerts.isEmpty()) return
        if (!hasNotificationPermission()) return
        val hour = java.time.LocalTime.now().hour
        val quiet = if (snapshot.profile.quietStartHour <= snapshot.profile.quietEndHour) {
            hour in snapshot.profile.quietStartHour until snapshot.profile.quietEndHour
        } else {
            hour >= snapshot.profile.quietStartHour || hour < snapshot.profile.quietEndHour
        }
        if (quiet) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.alert_notification_channel),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        snapshot.alerts.take(4).forEach { alert ->
            val title = AlertText.title(context, alert)
            val body = AlertText.message(context, alert) + " " + AlertText.action(context, alert)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(alert.key.hashCode(), notification)
            } catch (error: SecurityException) {
                Log.w(TAG, "Notification permission was revoked before the alert could be shown", error)
                return
            }
        }
    }

    private fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val CHANNEL_ID = "money_alerts"
        const val TAG = "PesaTraQ.AlertNotifications"
    }
}
