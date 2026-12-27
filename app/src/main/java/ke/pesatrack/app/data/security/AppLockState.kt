package ke.pesatrack.app.data.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appLockStore by preferencesDataStore(name = "app_lock")

/**
 * App lock is on by default for this local-only financial ledger. Devices without a
 * secure screen lock bypass the gate instead of locking the user out of their data.
 */
class AppLockState @Inject constructor(@ApplicationContext private val context: Context) {
    val enabled: Flow<Boolean> = context.appLockStore.data.map { preferences ->
        preferences[ENABLED_KEY] ?: true
    }

    suspend fun isEnabled(): Boolean = enabled.first()

    suspend fun setEnabled(enabled: Boolean) {
        context.appLockStore.edit { preferences -> preferences[ENABLED_KEY] = enabled }
    }

    private companion object {
        val ENABLED_KEY = booleanPreferencesKey("app_lock_enabled")
    }
}

object AppLockAuthenticator {
    /**
     * Class 2 (weak) biometrics plus the device PIN, pattern or password is the one
     * combination AndroidX BiometricPrompt supports on every API level from 26 up. Using
     * a strong biometric with device credential is rejected on Android 9 and 10.
     */
    fun allowedAuthenticators(): Int =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun canAuthenticate(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(allowedAuthenticators()) ==
            BiometricManager.BIOMETRIC_SUCCESS
}
