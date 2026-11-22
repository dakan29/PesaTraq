package ke.pesatrack.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.sms.SenderAllowlist
import ke.pesatrack.app.data.sms.BudgetNotifications
import ke.pesatrack.app.data.sms.SmsMessageStore
import ke.pesatrack.app.data.sms.SmsReader
import ke.pesatrack.app.data.sms.ImportState
import ke.pesatrack.app.ui.PesaTrackRoot
import ke.pesatrack.app.ui.theme.PesaTrackTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var database: AppDatabase
    @Inject lateinit var smsReader: SmsReader
    @Inject lateinit var smsMessageStore: SmsMessageStore
    @Inject lateinit var senderAllowlist: SenderAllowlist
    @Inject lateinit var budgetNotifications: BudgetNotifications
    @Inject lateinit var importState: ImportState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PesaTrackTheme {
                PesaTrackRoot(database, smsReader, smsMessageStore, senderAllowlist, budgetNotifications, importState)
            }
        }
    }
}
