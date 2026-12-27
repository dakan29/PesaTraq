package ke.pesatrack.app.data.security

import android.app.Application
import android.content.Context
import androidx.biometric.BiometricManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class AppLockStateTest {
    @Test
    fun appLockDefaultsOnAndPersistsToggle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val state = AppLockState(context)

        assertTrue(state.isEnabled())

        state.setEnabled(false)
        assertFalse(state.isEnabled())

        state.setEnabled(true)
        assertTrue(state.isEnabled())
    }

    @Test
    fun allowsWeakBiometricsWithDeviceCredentialFallbackOnEveryApi() {
        val expected = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        assertEquals(expected, AppLockAuthenticator.allowedAuthenticators())
    }
}
