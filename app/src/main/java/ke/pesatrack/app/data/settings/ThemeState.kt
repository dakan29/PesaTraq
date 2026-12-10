package ke.pesatrack.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeStore by preferencesDataStore(name = "appearance")

/**
 * Stores the user's light/dark choice. A null value means "follow the system", which is
 * how the app behaves until the user flips the switch in Settings.
 */
class ThemeState(private val context: Context) {
    val darkMode: Flow<Boolean?> =
        context.themeStore.data.map { preferences -> preferences[DARK_MODE_KEY] }

    suspend fun setDarkMode(enabled: Boolean) {
        context.themeStore.edit { preferences -> preferences[DARK_MODE_KEY] = enabled }
    }

    private companion object {
        val DARK_MODE_KEY = booleanPreferencesKey("dark_mode")
    }
}
