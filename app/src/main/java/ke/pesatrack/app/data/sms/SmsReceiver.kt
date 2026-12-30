package ke.pesatrack.app.data.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ke.pesatrack.app.data.work.IncomingSmsWorker
import ke.pesatrack.app.di.SmsWorkerDependencies

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return
        val sender = messages.first().displayOriginatingAddress ?: return
        val normalizedSender = normalizeSender(sender) ?: return
        if (messages.any { normalizeSender(it.displayOriginatingAddress) != normalizedSender }) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dependencies = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    SmsWorkerDependencies::class.java
                )
                if (!dependencies.senderAllowlist().isAllowed(sender)) return@launch
                val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
                val subscriptionId = intent.getIntExtra(SUBSCRIPTION_EXTRA, -1).takeIf { it >= 0 }
                val metadata = SimMetadataResolver.resolve(context, subscriptionId)
                val request = OneTimeWorkRequestBuilder<IncomingSmsWorker>()
                    .setInputData(
                        Data.Builder()
                            .putString(IncomingSmsWorker.KEY_SENDER, sender)
                            .putString(IncomingSmsWorker.KEY_BODY, body)
                            .putLong(IncomingSmsWorker.KEY_TIMESTAMP, messages.first().timestampMillis)
                            .putInt(IncomingSmsWorker.KEY_SUBSCRIPTION_ID, subscriptionId ?: -1)
                            .putInt(IncomingSmsWorker.KEY_SLOT_INDEX, metadata.slotIndex ?: -1)
                            .putString(IncomingSmsWorker.KEY_SIM_LABEL, metadata.label)
                            .build()
                    )
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .build()
                WorkManager.getInstance(context).enqueue(request)
            } catch (exception: SecurityException) {
                Log.e(TAG, "SMS access was denied while handling an incoming message", exception)
            } catch (exception: IllegalStateException) {
                Log.e(TAG, "Unable to enqueue incoming SMS processing", exception)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "PesaTraQ.SmsReceiver"
        const val SUBSCRIPTION_EXTRA = "subscription"
    }
}
