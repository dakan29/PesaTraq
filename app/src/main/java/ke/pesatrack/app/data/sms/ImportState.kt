package ke.pesatrack.app.data.sms

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first

private val Context.importStateStore by preferencesDataStore(name = "import_state")

class ImportState @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun lastImportedSmsDate(): Long? =
        context.importStateStore.data.first()[LAST_IMPORTED_DATE]

    suspend fun saveLastImportedSmsDate(timestamp: Long) {
        context.importStateStore.edit { preferences ->
            val current = preferences[LAST_IMPORTED_DATE] ?: Long.MIN_VALUE
            preferences[LAST_IMPORTED_DATE] = maxOf(current, timestamp)
        }
    }

    private companion object {
        val LAST_IMPORTED_DATE = longPreferencesKey("last_imported_sms_date")
    }
}
