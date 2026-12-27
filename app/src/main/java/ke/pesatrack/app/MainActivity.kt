package ke.pesatrack.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import ke.pesatrack.app.data.alerts.AlertNotifications
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.security.AppLockState
import ke.pesatrack.app.data.settings.ThemeState
import ke.pesatrack.app.data.share.SharedImportCoordinator
import ke.pesatrack.app.data.sms.BudgetNotifications
import ke.pesatrack.app.data.sms.ImportState
import ke.pesatrack.app.data.sms.SenderAllowlist
import ke.pesatrack.app.data.sms.SmsMessageStore
import ke.pesatrack.app.data.sms.SmsReader
import ke.pesatrack.app.data.widget.WidgetPreferences
import ke.pesatrack.app.data.widget.WidgetUpdater
import ke.pesatrack.app.ui.AppLockGate
import ke.pesatrack.app.ui.PesaTrackRoot
import ke.pesatrack.app.ui.theme.PesaTrackTheme

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var database: AppDatabase
    @Inject lateinit var smsReader: SmsReader
    @Inject lateinit var smsMessageStore: SmsMessageStore
    @Inject lateinit var senderAllowlist: SenderAllowlist
    @Inject lateinit var budgetNotifications: BudgetNotifications
    @Inject lateinit var alertNotifications: AlertNotifications
    @Inject lateinit var importState: ImportState
    @Inject lateinit var sharedImportCoordinator: SharedImportCoordinator
    @Inject lateinit var appLockState: AppLockState
    @Inject lateinit var widgetPreferences: WidgetPreferences
    @Inject lateinit var widgetUpdater: WidgetUpdater

    private var nextLaunchId = 0L
    private val launchRequestState = mutableStateOf<AppLaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Financial data stays out of the recents thumbnail and off-screen captures.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        if (savedInstanceState != null) {
            // A recreated activity must not replay an already-consumed share or shortcut
            // intent; only restore a request that had not been handled before the save.
            if (savedInstanceState.containsKey(KEY_LAUNCH_KIND)) {
                restoreLaunchRequest(savedInstanceState)
            }
        } else {
            captureLaunch(intent)
        }
        setContent {
            val themeState = remember { ThemeState(applicationContext) }
            val darkOverride by themeState.darkMode.collectAsState(initial = null)
            val darkTheme = darkOverride ?: isSystemInDarkTheme()
            PesaTrackTheme(darkTheme = darkTheme) {
                AppLockGate(appLockState = appLockState) {
                    val launchRequest = launchRequestState.value
                    PesaTrackRoot(
                        database,
                        smsReader,
                        smsMessageStore,
                        senderAllowlist,
                        budgetNotifications,
                        alertNotifications,
                        importState,
                        themeState = themeState,
                        darkTheme = darkTheme,
                        appLockState = appLockState,
                        widgetPreferences = widgetPreferences,
                        widgetUpdater = widgetUpdater,
                        sharedImportCoordinator = sharedImportCoordinator,
                        launchRequest = launchRequest,
                        onLaunchConsumed = { id ->
                            if (launchRequestState.value?.id == id) {
                                launchRequestState.value = null
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureLaunch(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        launchRequestState.value?.let { request ->
            outState.putLong(KEY_LAUNCH_ID, request.id)
            outState.putString(KEY_LAUNCH_KIND, request.kind.name)
            outState.putString(KEY_LAUNCH_TEXT, request.sharedText)
        }
    }

    private fun restoreLaunchRequest(state: Bundle) {
        val kind = runCatching {
            AppLaunchKind.valueOf(state.getString(KEY_LAUNCH_KIND).orEmpty())
        }.getOrNull() ?: return
        val id = state.getLong(KEY_LAUNCH_ID, 0L)
        nextLaunchId = maxOf(nextLaunchId, id)
        launchRequestState.value = AppLaunchRequest(
            id = id,
            kind = kind,
            sharedText = state.getString(KEY_LAUNCH_TEXT)
        )
    }

    private fun captureLaunch(intent: Intent?) {
        val sharedText = if (intent?.action == AppActions.SEND) {
            intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        } else {
            null
        }
        val spec = AppLaunchParser.parse(intent?.action, intent?.type, sharedText) ?: return
        launchRequestState.value = AppLaunchRequest(
            id = ++nextLaunchId,
            kind = spec.kind,
            sharedText = spec.sharedText
        )
    }

    private companion object {
        const val KEY_LAUNCH_ID = "launch_request_id"
        const val KEY_LAUNCH_KIND = "launch_request_kind"
        const val KEY_LAUNCH_TEXT = "launch_request_text"
    }
}
