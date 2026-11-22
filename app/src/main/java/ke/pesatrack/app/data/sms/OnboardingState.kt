package ke.pesatrack.app.data.sms

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.onboardingStore by preferencesDataStore(name = "onboarding")

class OnboardingState(private val context: Context) {
    suspend fun isComplete(): Boolean =
        context.onboardingStore.data.first()[COMPLETE_KEY] ?: false

    suspend fun complete() {
        context.onboardingStore.edit { preferences -> preferences[COMPLETE_KEY] = true }
    }

    private companion object {
        val COMPLETE_KEY = booleanPreferencesKey("complete")
    }
}
