package ke.pesatrack.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsStore by preferencesDataStore(name = "app_settings")

/** Main destinations the user can choose as the app's default launch page. */
enum class LaunchPage(val route: String, val labelRes: Int) {
    HOME("home", ke.pesatrack.app.R.string.tab_home),
    FREEDOM("freedom", ke.pesatrack.app.R.string.freedom_title),
    TRANSACTIONS("transactions", ke.pesatrack.app.R.string.tab_transactions),
    BUDGETS("budgets", ke.pesatrack.app.R.string.tab_budgets),
    WALLETS("wallets", ke.pesatrack.app.R.string.wallets_title),
    INSIGHTS("insights", ke.pesatrack.app.R.string.tab_insights);

    companion object {
        fun fromRoute(route: String?): LaunchPage =
            entries.firstOrNull { it.route == route } ?: HOME
    }
}

class AppSettingsState(private val context: Context) {
    val defaultLaunchPage: Flow<LaunchPage> = context.appSettingsStore.data.map { preferences ->
        LaunchPage.fromRoute(preferences[DEFAULT_LAUNCH_KEY])
    }

    val hideBalancesByDefault: Flow<Boolean> = context.appSettingsStore.data.map { preferences ->
        preferences[HIDE_BALANCES_KEY] ?: true
    }

    suspend fun setDefaultLaunchPage(page: LaunchPage) {
        context.appSettingsStore.edit { preferences ->
            preferences[DEFAULT_LAUNCH_KEY] = page.route
        }
    }

    suspend fun setHideBalancesByDefault(enabled: Boolean) {
        context.appSettingsStore.edit { preferences ->
            preferences[HIDE_BALANCES_KEY] = enabled
        }
    }

    private companion object {
        val DEFAULT_LAUNCH_KEY = stringPreferencesKey("default_launch_page")
        val HIDE_BALANCES_KEY = booleanPreferencesKey("hide_balances_by_default")
    }
}
