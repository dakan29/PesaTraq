package ke.pesatrack.app.data.widget

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetPreferencesStore by preferencesDataStore(name = "widget_preferences")

class WidgetPreferences @Inject constructor(@ApplicationContext private val context: Context) {
    /** Amounts are hidden on the home screen until the user explicitly opts in. */
    val hideAmounts: Flow<Boolean> = context.widgetPreferencesStore.data.map { preferences ->
        preferences[HIDE_AMOUNTS_KEY] ?: true
    }

    suspend fun isHideAmounts(): Boolean = hideAmounts.first()

    suspend fun setHideAmounts(hide: Boolean) {
        context.widgetPreferencesStore.edit { preferences ->
            preferences[HIDE_AMOUNTS_KEY] = hide
        }
    }

    private companion object {
        val HIDE_AMOUNTS_KEY = booleanPreferencesKey("hide_amounts")
    }
}
